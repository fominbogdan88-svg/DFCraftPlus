package ru.dfcraft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Серверная сторона «полёта на элитрах» под Чёрной. Это ЧИСТО клиентский приход:
 * <ul>
 *   <li>сервер лишь «замораживает» тело на месте (как FishTrip) — остальные игроки видят обычного стоящего игрока;</li>
 *   <li>камера, элитры, алмазы/изумруды, салюты, фейковые предметы в инвентаре рисуются только у самого игрока;</li>
 *   <li>в мир ничего не спавнится, предметы не выдаются — дюпа и мусора в чужих клиентах нет;</li>
 *   <li>урон / смерть / выход мгновенно прерывают полёт.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID)
public final class BlackTrip {
    /** Максимум 45 секунд полёта за один приход. */
    static final int MAX_TICKS = 900;
    private static final int MIN_TICKS = 200;

    private record Frozen(double x, double y, double z, int endsAtTick) { }

    private static final Map<UUID, Frozen> ACTIVE = new ConcurrentHashMap<>();

    private BlackTrip() { }

    public static boolean isFlying(ServerPlayer p) { return ACTIVE.containsKey(p.getUUID()); }

    /** effectTicks — сколько тиков ещё действует Чёрная; полёт не длиннее эффекта. */
    public static void start(ServerPlayer p, int effectTicks) {
        if (ACTIVE.containsKey(p.getUUID()) || FishTrip.isFish(p)) return;
        if (p.isPassenger() || p.isSleeping() || p.isSpectator() || p.isFallFlying()) return;
        int ticks = Math.min(MAX_TICKS, effectTicks);
        if (ticks < MIN_TICKS) return;
        ACTIVE.put(p.getUUID(), new Frozen(p.getX(), p.getY(), p.getZ(), p.tickCount + ticks));
        PhoneNetwork.sendBlackFlight(p, 1, ticks);
        // звук слышит только сам игрок
        p.playNotifySound(SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 0.8f, 0.6f);
    }

    /** abort=true — смерть/урон/выход: камеру вернуть сразу; false — плавное «приземление». */
    static void stop(ServerPlayer p, boolean abort) {
        if (ACTIVE.remove(p.getUUID()) == null) return;
        PhoneNetwork.sendBlackFlight(p, abort ? -1 : 0, 0);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent.Post e) {
        if (!(e.player instanceof ServerPlayer p)) return;
        Frozen f = ACTIVE.get(p.getUUID());
        if (f == null) return;
        if (p.tickCount >= f.endsAtTick()) { stop(p, false); return; }
        double dx = p.getX() - f.x(), dy = p.getY() - f.y(), dz = p.getZ() - f.z();
        // на земле держим жёстко, в воздухе даём небольшой дрейф, чтобы не спамить телепортами каждый тик
        double limit = p.onGround() ? 0.0004 : 0.09;
        if (dx * dx + dy * dy + dz * dz > limit) {
            p.connection.teleport(f.x(), f.y(), f.z(), p.getYRot(), p.getXRot());
        }
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance = 0;
        p.setSprinting(false);
        p.setShiftKeyDown(false);
        p.setPose(Pose.STANDING);
    }

    @SubscribeEvent
    public static void hurt(LivingHurtEvent e) { if (e.getEntity() instanceof ServerPlayer p) stop(p, true); }

    @SubscribeEvent
    public static void death(LivingDeathEvent e) { if (e.getEntity() instanceof ServerPlayer p) stop(p, true); }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { ACTIVE.remove(e.getEntity().getUUID()); }

    @SubscribeEvent
    public static void changeDim(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) stop(p, true);
    }

    // пока «летишь» — тело ничего не трогает
    @SubscribeEvent
    public static void rcBlock(PlayerInteractEvent.RightClickBlock e) { if (e.getEntity() instanceof ServerPlayer p && isFlying(p)) e.setCanceled(true); }
    @SubscribeEvent
    public static void rcItem(PlayerInteractEvent.RightClickItem e) { if (e.getEntity() instanceof ServerPlayer p && isFlying(p)) e.setCanceled(true); }
    @SubscribeEvent
    public static void lcBlock(PlayerInteractEvent.LeftClickBlock e) { if (e.getEntity() instanceof ServerPlayer p && isFlying(p)) e.setCanceled(true); }
}
