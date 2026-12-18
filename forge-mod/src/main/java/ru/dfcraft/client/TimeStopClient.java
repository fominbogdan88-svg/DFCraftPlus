package ru.dfcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;
import ru.dfcraft.SandevistanService;
import ru.dfcraft.TimeStop;

/**
 * Клиентская сторона остановки времени ({@link TimeStop}).
 *
 * <ul>
 *   <li>Подменяет менеджер тиков ClientLevel, чтобы замороженные сущности (в т.ч. стрелы, предметы, динамит,
 *       лодки) не тикали и на клиенте — иначе у них продолжали бы играть анимации и «прыгать» интерполяция.</li>
 *   <li>Каждый тик «закрепляет» старые позиции/повороты замороженных, чтобы они не дрожали между кадрами.</li>
 *   <li>Замороженных живых рисует с partialTick = 0: поза и анимация конечностей стоят абсолютно неподвижно.</li>
 *   <li>Локальный замороженный игрок не может бить, ломать, ставить и использовать предметы.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class TimeStopClient {
    private static boolean redrawing;

    private TimeStopClient() {
    }

    /** Должен ли экран локального игрока быть серым: он двигает время или стоит в чужом остановленном времени. */
    public static boolean screenGrey() {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        return p != null && mc.level != null && (SandevistanService.hasSand(p) || TimeStop.isFrozen(p));
    }

    public static boolean localFrozen() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && TimeStop.isFrozen(mc.player);
    }

    @SubscribeEvent
    public static void onClientTickPre(TickEvent.ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            TimeStop.ensureClientManager(mc.level);
        }
    }

    /** Закрепляем интерполяцию замороженных: после этого между кадрами у них нечего «доигрывать». */
    @SubscribeEvent
    public static void onClientTickPost(TickEvent.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused() || TimeStop.emitters(level).isEmpty()) {
            return;
        }
        for (Entity e : level.entitiesForRendering()) {
            if (!TimeStop.isFrozen(e)) {
                continue;
            }
            e.setOldPosAndRot();
            if (e instanceof LivingEntity le) {
                le.yBodyRotO = le.yBodyRot;
                le.yHeadRotO = le.yHeadRot;
                le.oAttackAnim = le.attackAnim;
                if (le.hurtTime > 0) {
                    le.hurtTime--; // красная вспышка от удара должна погаснуть, хотя tick() замороженного не идёт
                }
            }
            if (e instanceof Player p) {
                p.walkDistO = p.walkDist;
                p.oBob = p.bob;
            }
        }
    }

    /** Поза замороженного не должна пульсировать от partialTick: рисуем её «на нуле». */
    @SubscribeEvent
    public static void onRenderLiving(RenderLivingEvent.Pre<?, ?> event) {
        redraw(event);
    }

    private static <T extends LivingEntity, M extends EntityModel<T>> void redraw(RenderLivingEvent.Pre<T, M> event) {
        if (redrawing || event.getPartialTick() == 0.0F || !TimeStop.isFrozen(event.getEntity())) {
            return;
        }
        @SuppressWarnings("unchecked")
        T entity = (T) event.getEntity();
        event.setCanceled(true);
        redrawing = true;
        try {
            event.getRenderer().render(entity, entity.getYRot(), 0.0F, event.getPoseStack(),
                    event.getMultiBufferSource(), event.getPackedLight());
        } finally {
            redrawing = false;
        }
    }

    /** Замороженный игрок не бьёт, не ломает и не ставит: его время стоит. */
    @SubscribeEvent
    public static void onInteract(InputEvent.InteractionKeyMappingTriggered event) {
        if (localFrozen()) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }
}
