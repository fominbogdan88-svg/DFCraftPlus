package ru.dfcraft;

import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Server-owned Mamo tasks, gear confiscation, apologies, and the linked Batyok finale. */
public final class MamoService {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    /** How long to wait before another try when the Batyok fight could not be started. */
    static final int MAMO_BOSS_RETRY_SECONDS = 15;
    /** One chat line per this many failed attempts, so a stuck boss does not spam the player. */
    private static final int BOSS_ATTEMPT_REPORT_EVERY = 8;
    private static final int TASK_DURATION_SECONDS = 5 * 60;
    private static final int FIRST_VISIT_SECONDS = 45;
    private static final int REPEAT_VISIT_SECONDS = 5 * 60;
    private static final int REQUIRED_APOLOGIES = 3;
    private static int requiredViolations() { return ServerConfig.mamoFailsForBoss(); }

    private record Task(Item item, int amount, String description) { }
    private static final List<Task> TASKS = List.of(
        new Task(Items.WHEAT, 12, "12 пшеницы"),
        new Task(Items.BREAD, 4, "4 хлеба"),
        new Task(Items.COOKED_CHICKEN, 3, "3 жареные курицы")
    );

    MamoService() { }

    @SubscribeEvent
    public void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mamo")
            .then(Commands.literal("task").executes(context -> {
                ServerPlayer player = context.getSource().getPlayerOrException();
                CompoundTag state = DFcraft.state(player);
                if (state.getBoolean(DfKeys.MAMO_PUNISHED)) {
                    say(player, "Мамо ждёт ещё " + Math.max(0, state.getInt(DfKeys.MAMO_APOLOGIES_REQUIRED_CURRENT) -
                        state.getInt(DfKeys.MAMO_APOLOGIES_SINCE_VIOLATION)) + " извинений: /mamo apologize.");
                } else if (state.getBoolean(DfKeys.MAMO_TASK_ACTIVE)) {
                    showTask(player, state);
                } else {
                    assignTask(player, state);
                }
                return 1;
            }))
            .then(Commands.literal("apologize").executes(context -> apologize(context.getSource().getPlayerOrException())))
            .then(Commands.literal("refuse").executes(context -> refuse(context.getSource().getPlayerOrException())))
            .then(Commands.literal("status").executes(context -> status(context.getSource().getPlayerOrException()))));
    }

    @SubscribeEvent
    public void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CompoundTag state = DFcraft.state(player);
        if (!state.contains(DfKeys.MAMO_NEXT_VISIT_SECONDS)) state.putInt(DfKeys.MAMO_NEXT_VISIT_SECONDS, FIRST_VISIT_SECONDS);
    }

    /** Игроки, убившие Карину/Момо: им осталось попасть к Батьку (телепорт делаем в тике игрока, не внутри события смерти). */
    private static final java.util.Map<java.util.UUID, Integer> VENGEANCE = new java.util.concurrent.ConcurrentHashMap<>();
    private static final int VENGEANCE_ATTEMPTS = 30;

    /** Убийство Карины или Момо игроком (рукой, стрелой, чем угодно) сразу отправляет убийцу на Дачу Батька. */
    @SubscribeEvent
    public void companionKilled(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof KarinaEntity companion) || companion.level().isClientSide) return;
        var source = event.getSource();
        ServerPlayer killer = source.getEntity() instanceof ServerPlayer p ? p : null;
        if (killer == null && source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile projectile &&
            projectile.getOwner() instanceof ServerPlayer shooter) killer = shooter;
        if (killer == null) return;
        // Заранее сообщаем, кто именно пал: имя берём у самого спутника (Карина или Момо).
        killer.sendSystemMessage(Component.literal("Батёк: Ты тронул " + (companion instanceof MomoEntity ? "Момо" : "Карину") + "?! Ну иди сюда, поговорим по-мужски!"));
        VENGEANCE.put(killer.getUUID(), VENGEANCE_ATTEMPTS);
    }

    private static void tickVengeance(ServerPlayer player) {
        Integer left = VENGEANCE.get(player.getUUID());
        if (left == null || player.tickCount % 10 != 0) return;
        if (!player.isAlive() || player.isSpectator()) { VENGEANCE.remove(player.getUUID()); return; }
        CompoundTag state = DFcraft.state(player);
        // Уже на Даче или бой идёт — второй раз телепортировать некуда.
        if (state.getBoolean(DfKeys.NAZAR_ACTIVE) || NazarArena.inside(player)) { VENGEANCE.remove(player.getUUID()); return; }
        // Вещи, забранные Мамо, возвращаем до боя — на дачу идут со своим снаряжением.
        if (state.getBoolean(DfKeys.MAMO_PUNISHED)) {
            state.putBoolean(DfKeys.MAMO_PUNISHED, false);
            state.putInt(DfKeys.MAMO_APOLOGIES_SINCE_VIOLATION, 0);
            restoreConfiscatedItems(player, state);
        }
        if (!AbandonedWorld.inside(player) && NazarArena.startFromMamo(player) == 1) {
            VENGEANCE.remove(player.getUUID());
            state.putInt(DfKeys.MAMO_BOSS_ATTEMPTS, 0);
            state.putInt(DfKeys.MAMO_BOSS_RETRY_SECONDS, 0);
            state.putBoolean(DfKeys.MAMO_BOSS_TRIGGERED, true);
            state.putBoolean(DfKeys.MAMO_TASK_ACTIVE, false);
            player.sendSystemMessage(Component.literal("Батёк забрал вас на Дачу за расправу над спутницей!"));
            return;
        }
        if (left <= 1) VENGEANCE.remove(player.getUUID());
        else VENGEANCE.put(player.getUUID(), left - 1);
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent.Post event) {
        if (event.player instanceof ServerPlayer vengeful) {
            try {
                tickVengeance(vengeful);
            } catch (RuntimeException ex) {
                VENGEANCE.remove(vengeful.getUUID());
                LOGGER.error("Batyok vengeance failed for {}", vengeful.getGameProfile().getName(), ex);
            }
        }
        if (!(event.player instanceof ServerPlayer player) || player.tickCount % 20 != 0) return;
        try {
            tickPlayer(player);
        } catch (RuntimeException ex) {
            // Один сломанный тик Мамо не должен ронять очередь тиков игрока: пишем в лог и живём дальше.
            LOGGER.error("Mamo tick failed for {}", player.getGameProfile().getName(), ex);
        }
    }

    private static void tickPlayer(ServerPlayer player) {
        CompoundTag state = DFcraft.state(player);
        healStaleBossFlag(player, state);

        if (state.getBoolean(DfKeys.MAMO_PUNISHED)) enforceConfiscation(player, state);
        if (state.getBoolean(DfKeys.MAMO_TASK_ACTIVE) && !AbandonedWorld.inside(player) && !NazarArena.inside(player)) {
            int remaining = state.getInt(DfKeys.MAMO_TASK_SECONDS) - 1;
            state.putInt(DfKeys.MAMO_TASK_SECONDS, Math.max(0, remaining));
            if (remaining <= 0) {
                violate(player, state, "Время задания истекло.");
                return;
            }
        }

        int bossRetry = state.getInt(DfKeys.MAMO_BOSS_RETRY_SECONDS);
        if (bossRetry > 0) state.putInt(DfKeys.MAMO_BOSS_RETRY_SECONDS, bossRetry - 1);
        else maybeStartBoss(player, state);
        if (state.getBoolean(DfKeys.MAMO_ARC_COMPLETE) || state.getBoolean(DfKeys.MAMO_BOSS_TRIGGERED) ||
            state.getBoolean(DfKeys.NAZAR_ACTIVE) || player.isCreative() || player.isSpectator() ||
            !player.isAlive() || AbandonedWorld.inside(player) || NazarArena.inside(player)) return;

        int visitSeconds = state.contains(DfKeys.MAMO_NEXT_VISIT_SECONDS)
            ? state.getInt(DfKeys.MAMO_NEXT_VISIT_SECONDS) : FIRST_VISIT_SECONDS;
        if (visitSeconds > 0) {
            state.putInt(DfKeys.MAMO_NEXT_VISIT_SECONDS, visitSeconds - 1);
            return;
        }
        if (hasNearbyMamo(player)) {
            state.putInt(DfKeys.MAMO_NEXT_VISIT_SECONDS, 30);
            return;
        }
        if (spawnMamo(player)) {
            state.putInt(DfKeys.MAMO_NEXT_VISIT_SECONDS, REPEAT_VISIT_SECONDS);
            say(player, "Мамо пришла. Подойдите и нажмите ПКМ, чтобы получить задание.");
        } else {
            state.putInt(DfKeys.MAMO_NEXT_VISIT_SECONDS, 10);
        }
    }

    static void interact(ServerPlayer player, MamoEntity mamo) {
        CompoundTag state = DFcraft.state(player);
        if (AbandonedWorld.inside(player) || NazarArena.inside(player)) {
            say(player, "Мамо сейчас не может поговорить с вами.");
            return;
        }
        NpcDialogGate.begin(player, "mamo");
        if (state.getBoolean(DfKeys.MAMO_PUNISHED)) {
            say(player, "Мамо: извинись " + Math.max(1, state.getInt(DfKeys.MAMO_APOLOGIES_REQUIRED_CURRENT) -
                state.getInt(DfKeys.MAMO_APOLOGIES_SINCE_VIOLATION)) + " раз(а) — ПКМ или /mamo apologize.");
            return;
        }
        if (!state.getBoolean(DfKeys.MAMO_TASK_ACTIVE)) {
            assignTask(player, state);
            return;
        }
        turnInTask(player, state);
    }

    private static boolean spawnMamo(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return false;
        BlockPos spawn = KarinaService.findSafePosition(level, player);
        if (spawn == null) return false;
        MamoEntity mamo = ModEntities.MAMO.get().create(level);
        if (mamo == null) return false;
        mamo.setTargetPlayer(player.getUUID());
        mamo.moveTo(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, player.getYRot(), 0.0f);
        if (!level.noCollision(mamo)) {
            mamo.discard();
            return false;
        }
        if (level.addFreshEntity(mamo)) return true;
        mamo.discard();
        return false;
    }

    private static boolean hasNearbyMamo(ServerPlayer player) {
        return !player.level().getEntitiesOfClass(MamoEntity.class, player.getBoundingBox().inflate(48.0),
            entity -> player.getUUID().equals(entity.targetPlayer())).isEmpty();
    }

    private static void assignTask(ServerPlayer player, CompoundTag state) {
        if (state.getBoolean(DfKeys.MAMO_PUNISHED)) {
            say(player, "Нужно ещё " + Math.max(0, state.getInt(DfKeys.MAMO_APOLOGIES_REQUIRED_CURRENT) -
                state.getInt(DfKeys.MAMO_APOLOGIES_SINCE_VIOLATION)) + " извинений: /mamo apologize.");
            return;
        }
        if (state.getBoolean(DfKeys.MAMO_ARC_COMPLETE)) {
            say(player, "Мамо больше не выдаёт вам заданий.");
            return;
        }
        int index = player.getRandom().nextInt(TASKS.size());
        state.putInt(DfKeys.MAMO_TASK_INDEX, index);
        state.putInt(DfKeys.MAMO_TASK_SECONDS, TASK_DURATION_SECONDS);
        state.putBoolean(DfKeys.MAMO_TASK_ACTIVE, true);
        LOGGER.info("[Mamo] task issued: player={} index={} seconds={}",
            player.getGameProfile().getName(), index, TASK_DURATION_SECONDS);
        say(player, "Мамо: принеси " + TASKS.get(index).description() +
            " за 5 минут. Вернись ко мне и нажми ПКМ. Отказ: /mamo refuse.");
    }

    private static void showTask(ServerPlayer player, CompoundTag state) {
        int index = Math.clamp(state.getInt(DfKeys.MAMO_TASK_INDEX), 0, TASKS.size() - 1);
        say(player, "Задание Мамо: принести " + TASKS.get(index).description() +
            ". Осталось " + state.getInt(DfKeys.MAMO_TASK_SECONDS) + " с. Вернитесь к Мамо и нажмите ПКМ.");
    }

    private static void turnInTask(ServerPlayer player, CompoundTag state) {
        int index = Math.clamp(state.getInt(DfKeys.MAMO_TASK_INDEX), 0, TASKS.size() - 1);
        Task task = TASKS.get(index);
        if (count(player, task.item()) < task.amount()) {
            LOGGER.warn("[Mamo] hand-in refused: player={} reason=missing {} (have {})",
                player.getGameProfile().getName(), task.description(), count(player, task.item()));
            say(player, "Мамо ждёт " + task.description() + ". Осталось " + state.getInt(DfKeys.MAMO_TASK_SECONDS) + " с.");
            return;
        }
        remove(player, task.item(), task.amount());
        state.putBoolean(DfKeys.MAMO_TASK_ACTIVE, false);
        state.putInt(DfKeys.MAMO_TASK_SECONDS, 0);
        state.putInt(DfKeys.MAMO_COMPLETED_TASKS, state.getInt(DfKeys.MAMO_COMPLETED_TASKS) + 1);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        LOGGER.info("[Mamo] task handed in: player={} index={} reward={}",
            player.getGameProfile().getName(), index, task.description());
        say(player, "Мамо: задание выполнено. Спасибо. Новое задание можно получить при следующем визите или командой /mamo task.");
    }

    private static int count(ServerPlayer player, Item item) {
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item)) count += stack.getCount();
        }
        return count;
    }

    private static void remove(ServerPlayer player, Item item, int amount) {
        int remaining = amount;
        for (int slot = 0; slot < player.getInventory().getContainerSize() && remaining > 0; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.is(item)) continue;
            int taken = Math.min(remaining, stack.getCount());
            stack.shrink(taken);
            remaining -= taken;
        }
    }

    static int apologize(ServerPlayer player) {
        CompoundTag state = DFcraft.state(player);
        if (!state.getBoolean(DfKeys.MAMO_PUNISHED)) {
            say(player, "Сейчас извиняться не за что.");
            return 0;
        }
        long nowTick = player.level().getGameTime();
        long nextApology = state.getLong(DfKeys.MAMO_APOLOGY_NEXT_TICK);
        if (nowTick < nextApology) {
            say(player, "Мамо: извиняйся искренне, а не залпом. Подожди ещё "
                + ((nextApology - nowTick + 19) / 20) + " с.");
            return 0;
        }
        state.putLong(DfKeys.MAMO_APOLOGY_NEXT_TICK, nowTick + 20L * 20L); // 20 s between apologies
        int localApologies = state.getInt(DfKeys.MAMO_APOLOGIES_SINCE_VIOLATION) + 1;
        state.putInt(DfKeys.MAMO_APOLOGIES_SINCE_VIOLATION, localApologies);
        state.putInt(DfKeys.MAMO_APOLOGIES, state.getInt(DfKeys.MAMO_APOLOGIES) + 1);
        int requiredApologies = Math.max(1, state.getInt(DfKeys.MAMO_APOLOGIES_REQUIRED_CURRENT));
        say(player, "Мамо: извинение принято (" + localApologies + "/" + requiredApologies + ").");
        if (localApologies >= requiredApologies) {
            state.putBoolean(DfKeys.MAMO_PUNISHED, false);
            state.putInt(DfKeys.MAMO_APOLOGIES_SINCE_VIOLATION, 0);
            restoreConfiscatedItems(player, state);
            say(player, "Мамо вернула сохранённые вещи.");
            maybeStartBoss(player, state);
        }
        return 1;
    }

    private static int refuse(ServerPlayer player) {
        CompoundTag state = DFcraft.state(player);
        if (!state.getBoolean(DfKeys.MAMO_TASK_ACTIVE)) {
            say(player, "У вас нет активного задания Мамо.");
            return 0;
        }
        violate(player, state, "Вы отказались от задания.");
        return 1;
    }

    private static int status(ServerPlayer player) {
        CompoundTag state = DFcraft.state(player);
        if (state.getBoolean(DfKeys.MAMO_PUNISHED)) {
            say(player, "Нарушений: " + state.getInt(DfKeys.MAMO_VIOLATIONS) + "/" + requiredViolations() +
                "; извинений всего: " + state.getInt(DfKeys.MAMO_APOLOGIES) + "; нужно ещё " +
                Math.max(0, state.getInt(DfKeys.MAMO_APOLOGIES_REQUIRED_CURRENT) - state.getInt(DfKeys.MAMO_APOLOGIES_SINCE_VIOLATION)) +
                " извинений для возврата вещей.");
        } else if (state.getBoolean(DfKeys.MAMO_TASK_ACTIVE)) showTask(player, state);
        else say(player, "Нарушений: " + state.getInt(DfKeys.MAMO_VIOLATIONS) + "/" + requiredViolations() +
            "; извинений: " + state.getInt(DfKeys.MAMO_APOLOGIES) + ". Следующий визит Мамо — примерно через " +
            state.getInt(DfKeys.MAMO_NEXT_VISIT_SECONDS) + " с. Команда /mamo task выдаёт задание.");
        return 1;
    }

    private static void violate(ServerPlayer player, CompoundTag state, String reason) {
        if (state.getBoolean(DfKeys.MAMO_PUNISHED)) return;
        state.putBoolean(DfKeys.MAMO_TASK_ACTIVE, false);
        state.putInt(DfKeys.MAMO_TASK_SECONDS, 0);
        state.putInt(DfKeys.MAMO_VIOLATIONS, state.getInt(DfKeys.MAMO_VIOLATIONS) + 1);
        state.putBoolean(DfKeys.MAMO_PUNISHED, true);
        state.putInt(DfKeys.MAMO_APOLOGIES_SINCE_VIOLATION, 0);
        int apologiesAlreadyMade = Math.max(0, state.getInt(DfKeys.MAMO_APOLOGIES));
        state.putInt(DfKeys.MAMO_APOLOGIES_REQUIRED_CURRENT,
            Math.max(1, REQUIRED_APOLOGIES - Math.min(REQUIRED_APOLOGIES, apologiesAlreadyMade)));
        state.putInt(DfKeys.MAMO_NEXT_VISIT_SECONDS, 30);
        player.closeContainer();
        confiscateInventory(player, state);
        say(player, "Мамо: " + reason + " Нарушение " + state.getInt(DfKeys.MAMO_VIOLATIONS) +
            "/" + requiredViolations() + ". Я забираю вещи. Чтобы вернуть их, извинись " +
            state.getInt(DfKeys.MAMO_APOLOGIES_REQUIRED_CURRENT) + " раз(а): /mamo apologize.");
        if (state.getInt(DfKeys.MAMO_VIOLATIONS) >= requiredViolations()) {
            state.putBoolean(DfKeys.MAMO_PUNISHED, false);
            state.putInt(DfKeys.MAMO_APOLOGIES_SINCE_VIOLATION, 0);
            restoreConfiscatedItems(player, state);
            maybeStartBoss(player, state);
        }
    }

    private static void confiscateInventory(ServerPlayer player, CompoundTag state) {
        ListTag saved = state.getList("mamoConfiscatedItems", Tag.TAG_COMPOUND);
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) continue;
            if (stack.is(DFcraft.PHONE.get())) continue; // the phone is part of the main story, Mamo takes the rest
            CompoundTag entry = new CompoundTag();
            entry.putInt(DfKeys.SLOT, slot);
            entry.put("stack", stack.save(player.registryAccess()));
            saved.add(entry);
            inventory.setItem(slot, ItemStack.EMPTY);
        }
        state.put("mamoConfiscatedItems", saved);
        inventory.setChanged();
        player.inventoryMenu.broadcastChanges();
    }

    private static void enforceConfiscation(ServerPlayer player, CompoundTag state) {
        // Any item obtained while punished is added to the same sealed cache, not lost.
        confiscateInventory(player, state);
    }

    private static void restoreConfiscatedItems(ServerPlayer player, CompoundTag state) {
        ListTag saved = state.getList("mamoConfiscatedItems", Tag.TAG_COMPOUND);
        var inventory = player.getInventory();
        for (int i = 0; i < saved.size(); i++) {
            CompoundTag entry = saved.getCompound(i);
            ItemStack stack = ItemStack.parseOptional(player.registryAccess(), entry.getCompound(DfKeys.STACK));
            if (stack.isEmpty()) continue;
            int slot = entry.getInt(DfKeys.SLOT);
            if (slot >= 0 && slot < inventory.getContainerSize() && inventory.getItem(slot).isEmpty())
                inventory.setItem(slot, stack);
            else if (!inventory.add(stack)) player.drop(stack, false);
        }
        state.remove(DfKeys.MAMO_CONFISCATED_ITEMS);
        inventory.setChanged();
        player.inventoryMenu.broadcastChanges();
    }

    private static void maybeStartBoss(ServerPlayer player, CompoundTag state) {
        if (state.getBoolean(DfKeys.MAMO_ARC_COMPLETE) || state.getBoolean(DfKeys.MAMO_BOSS_TRIGGERED) ||
            state.getBoolean(DfKeys.MAMO_PUNISHED) || state.getBoolean(DfKeys.NAZAR_ACTIVE) ||
            state.getInt(DfKeys.MAMO_VIOLATIONS) < requiredViolations() ||
            state.getInt(DfKeys.MAMO_BOSS_RETRY_SECONDS) > 0 || !player.isAlive() || player.isSpectator() ||
            AbandonedWorld.inside(player) || NazarArena.inside(player)) return;
        if (NazarArena.startFromMamo(player) == 1) {
            state.putInt(DfKeys.MAMO_BOSS_ATTEMPTS, 0);
            state.putBoolean(DfKeys.MAMO_BOSS_TRIGGERED, true);
            state.putBoolean(DfKeys.MAMO_TASK_ACTIVE, false);
            say(player, "Три провала задания Момо/Мамо позади! Батёк вызывает вас на Дачу Батёка!");
            return;
        }
        // Бой не начался (нет места, арена занята, телепорт не удался). Не теряем игрока и не молчим
        // вечно: короткая повторная попытка, а в чат — одна строка раз в несколько попыток.
        int attempts = state.getInt(DfKeys.MAMO_BOSS_ATTEMPTS) + 1;
        state.putInt(DfKeys.MAMO_BOSS_ATTEMPTS, attempts);
        state.putInt(DfKeys.MAMO_BOSS_RETRY_SECONDS, MAMO_BOSS_RETRY_SECONDS);
        if (attempts % BOSS_ATTEMPT_REPORT_EVERY == 0) {
            say(player, "Батёк не смог выйти на связь (попытка " + attempts +
                "). Освободите место рядом с собой — попробую снова через " + MAMO_BOSS_RETRY_SECONDS + " с.");
        }
    }

    /**
     * Самолечение флага «Батёк вызван». Если бой так и не состоялся (сорванный телепорт, вылет,
     * перезаход, чужой бой на арене), игрок оставался с MAMO_BOSS_TRIGGERED = true и без боя навсегда.
     */
    private static void healStaleBossFlag(ServerPlayer player, CompoundTag state) {
        if (!state.getBoolean(DfKeys.MAMO_BOSS_TRIGGERED) || state.getBoolean(DfKeys.MAMO_ARC_COMPLETE)) return;
        if (state.getBoolean(DfKeys.NAZAR_ACTIVE) || NazarArena.inside(player)) return;
        state.putBoolean(DfKeys.MAMO_BOSS_TRIGGERED, false);
        state.putInt(DfKeys.MAMO_BOSS_RETRY_SECONDS, MAMO_BOSS_RETRY_SECONDS);
    }

    /** Admin: bring the Batyok fight up right now, no violations and no retry delay. */
    static int adminForceBoss(ServerPlayer player) {
        CompoundTag state = DFcraft.state(player);
        state.putBoolean(DfKeys.MAMO_BOSS_TRIGGERED, false);
        state.putInt(DfKeys.MAMO_BOSS_RETRY_SECONDS, 0);
        state.putInt(DfKeys.MAMO_BOSS_ATTEMPTS, 0);
        if (NazarArena.startFromMamo(player) != 1) {
            say(player, "Батёк сейчас недоступен: освободите место или выйдите из арены/Заброшенного мира.");
            return 0;
        }
        state.putBoolean(DfKeys.MAMO_BOSS_TRIGGERED, true);
        state.putBoolean(DfKeys.MAMO_TASK_ACTIVE, false);
        say(player, "Батёк вызван принудительно.");
        return 1;
    }

    /** Admin: wipe the Mamo cycle, return the confiscated items and stop the boss retries. */
    static int adminReset(ServerPlayer player) {
        CompoundTag state = DFcraft.state(player);
        if (state.getBoolean(DfKeys.MAMO_PUNISHED)) {
            restoreConfiscatedItems(player, state);
        }
        state.putInt(DfKeys.MAMO_VIOLATIONS, 0);
        state.putBoolean(DfKeys.MAMO_PUNISHED, false);
        state.putBoolean(DfKeys.MAMO_TASK_ACTIVE, false);
        state.putInt(DfKeys.MAMO_TASK_SECONDS, 0);
        state.putInt(DfKeys.MAMO_APOLOGIES_SINCE_VIOLATION, 0);
        state.putInt(DfKeys.MAMO_APOLOGIES_REQUIRED_CURRENT, 0);
        state.putBoolean(DfKeys.MAMO_BOSS_TRIGGERED, false);
        state.putInt(DfKeys.MAMO_BOSS_RETRY_SECONDS, 0);
        state.putInt(DfKeys.MAMO_BOSS_ATTEMPTS, 0);
        state.putInt(DfKeys.MAMO_NEXT_VISIT_SECONDS, FIRST_VISIT_SECONDS);
        say(player, "Цикл Мамо сброшен: нарушения, задание и ожидание Батёка обнулены.");
        return 1;
    }

    /** Реплики Мамо идут через шлюз: квестовые сообщения не глушатся никогда (B2/B5). */
    private static void say(ServerPlayer player, String text) {
        NpcDialogGate.say(player, "mamo", Component.literal(text), true);
    }
}
