package ru.dfcraft;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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

/** Серверная сторона «я рыба»: позиция заморожена, остальные видят обычного стоящего игрока. */
@Mod.EventBusSubscriber(modid = DFcraft.ID)
public final class FishTrip {
    static final int FISH_TICKS = 600;                       // 30 секунд

    private record Frozen(double x, double y, double z, int endsAtTick) { }

    private static final Map<UUID, Frozen> ACTIVE = new ConcurrentHashMap<>();

    private FishTrip() { }

    public static boolean isFish(ServerPlayer p) { return ACTIVE.containsKey(p.getUUID()); }

    public static void start(ServerPlayer p) {
        if (ACTIVE.containsKey(p.getUUID()) || BlackTrip.isFlying(p)) return;
        ACTIVE.put(p.getUUID(), new Frozen(p.getX(), p.getY(), p.getZ(), p.tickCount + FISH_TICKS));
        PhoneNetwork.sendFish(p, 1, FISH_TICKS);
    }

    /** abort=true — смерть/урон/выход: камеру вернуть мгновенно; false — плавное «всплытие». */
    static void stop(ServerPlayer p, boolean abort) {
        if (ACTIVE.remove(p.getUUID()) == null) return;
        PhoneNetwork.sendFish(p, abort ? -1 : 0, 0);
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent.Post e) {
        if (!(e.player instanceof ServerPlayer p)) return;
        Frozen f = ACTIVE.get(p.getUUID());
        if (f == null) return;
        if (p.tickCount >= f.endsAtTick()) { stop(p, false); return; }
        double dx = p.getX() - f.x(), dy = p.getY() - f.y(), dz = p.getZ() - f.z();
        if (dx * dx + dy * dy + dz * dz > 0.0004) {
            p.connection.teleport(f.x(), f.y(), f.z(), p.getYRot(), p.getXRot());        // сервер не принимает ходьбу
        }
        p.setDeltaMovement(Vec3.ZERO);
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

    // пока «плывёшь», тело ничего не трогает
    @SubscribeEvent
    public static void rcBlock(PlayerInteractEvent.RightClickBlock e) { if (e.getEntity() instanceof ServerPlayer p && isFish(p)) e.setCanceled(true); }
    @SubscribeEvent
    public static void rcItem(PlayerInteractEvent.RightClickItem e) { if (e.getEntity() instanceof ServerPlayer p && isFish(p)) e.setCanceled(true); }
    @SubscribeEvent
    public static void lcBlock(PlayerInteractEvent.LeftClickBlock e) { if (e.getEntity() instanceof ServerPlayer p && isFish(p)) e.setCanceled(true); }
}
