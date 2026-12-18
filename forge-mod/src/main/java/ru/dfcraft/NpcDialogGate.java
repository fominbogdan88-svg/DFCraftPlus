package ru.dfcraft;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Mod.EventBusSubscriber(modid = DFcraft.ID)
public final class NpcDialogGate {
    private record Key(UUID player, String npc) { }

    private static final class Task {
        int ticks; final Component text; final boolean quest; boolean cancelled;
        Task(int ticks, Component text, boolean quest) { this.ticks = ticks; this.text = text; this.quest = quest; }
    }

    private static final Set<Key> ENDED = ConcurrentHashMap.newKeySet();
    private static final Map<Key, List<Task>> TASKS = new ConcurrentHashMap<>();
    private static final Map<Key, String> LAST_TEXT = new ConcurrentHashMap<>();
    private static final Map<Key, Long> LAST_TICK = new ConcurrentHashMap<>();
    private static long serverTicks;

    private NpcDialogGate() { }

    /** Игрок сам начал диалог (ПКМ по NPC, команда, кнопка в телефоне). */
    public static void begin(ServerPlayer p, String npc) {
        Key k = new Key(p.getUUID(), npc);
        ENDED.remove(k);
        cancelTasks(k);
        LAST_TEXT.remove(k);
    }

    /** Блок реплик закончился — NPC молчит до нового begin(). */
    public static void finish(ServerPlayer p, String npc) {
        Key k = new Key(p.getUUID(), npc);
        ENDED.add(k);
        cancelTasks(k);
    }

    public static boolean isEnded(ServerPlayer p, String npc) { return ENDED.contains(new Key(p.getUUID(), npc)); }

    /** Куда NPC произносит реплику: чат, полоска над хотбаром или строка статуса в телефоне. */
    public enum Channel { CHAT, ACTION_BAR, PHONE }

    /** @return true, если сообщение действительно отправлено. */
    public static boolean say(ServerPlayer p, String npc, Component text, boolean quest) {
        return say(p, npc, text, quest, Channel.CHAT);
    }

    /** То же, но реплика уходит в полоску над хотбаром (так говорят компаньоны и репетитор). */
    public static boolean sayActionBar(ServerPlayer p, String npc, Component text, boolean quest) {
        return say(p, npc, text, quest, Channel.ACTION_BAR);
    }

    /** Реплика в строку статуса телефона (Данил и прочие «сообщения», а не чат). */
    public static boolean sayPhone(ServerPlayer p, String npc, String text, boolean quest) {
        Key k = new Key(p.getUUID(), npc);
        if (!quest && ENDED.contains(k)) return false;
        if (!accept(k, text, quest)) return false;
        DFcraft.message(p, text);
        return true;
    }

    /** @return true, если сообщение действительно отправлено. */
    public static boolean say(ServerPlayer p, String npc, Component text, boolean quest, Channel channel) {
        Key k = new Key(p.getUUID(), npc);
        if (!quest && ENDED.contains(k)) return false;
        if (!accept(k, text.getString(), quest)) return false;
        switch (channel) {
            case ACTION_BAR -> p.displayClientMessage(text, true);
            case PHONE -> DFcraft.message(p, text.getString());
            default -> p.sendSystemMessage(text);
        }
        return true;
    }

    /** Общая проверка «не дубль» и запись последней реплики для пары игрок- NPC. */
    private static boolean accept(Key k, String plain, boolean quest) {
        Long last = LAST_TICK.get(k);
        if (!quest && plain.equals(LAST_TEXT.get(k)) && last != null && serverTicks - last < 40) return false;   // дубль
        LAST_TEXT.put(k, plain);
        LAST_TICK.put(k, serverTicks);
        return true;
    }

    /** Отложенная реплика. Отменяется через finish()/begin()/смерть/выход. */
    public static void schedule(ServerPlayer p, String npc, int delayTicks, Component text, boolean quest) {
        Key k = new Key(p.getUUID(), npc);
        if (!quest && ENDED.contains(k)) return;
        TASKS.computeIfAbsent(k, x -> new ArrayList<>()).add(new Task(Math.max(1, delayTicks), text, quest));
    }

    private static void cancelTasks(Key k) {
        List<Task> list = TASKS.remove(k);
        if (list != null) for (Task t : list) t.cancelled = true;
    }

    private static void clearPlayer(UUID id) {
        ENDED.removeIf(k -> k.player().equals(id));
        for (Key k : new ArrayList<>(TASKS.keySet())) if (k.player().equals(id)) cancelTasks(k);
        LAST_TEXT.keySet().removeIf(k -> k.player().equals(id));
        LAST_TICK.keySet().removeIf(k -> k.player().equals(id));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent.Post e) {
        serverTicks++;
        MinecraftServer server = e.getServer();
        for (Map.Entry<Key, List<Task>> en : TASKS.entrySet()) {
            Iterator<Task> it = en.getValue().iterator();
            while (it.hasNext()) {
                Task t = it.next();
                if (t.cancelled) { it.remove(); continue; }
                if (--t.ticks > 0) continue;
                it.remove();
                ServerPlayer p = server.getPlayerList().getPlayer(en.getKey().player());
                if (p != null) say(p, en.getKey().npc(), t.text, t.quest);
            }
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) { if (e.getEntity() instanceof ServerPlayer p) clearPlayer(p.getUUID()); }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { clearPlayer(e.getEntity().getUUID()); }
}
