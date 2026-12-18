package ru.dfcraft;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;

/**
 * Патч P6. Общая «мягкая заморозка» тела для клиентских трипов («Волна» = рыба, «Чёрная» = полёт).
 *
 * <p><b>Почему раньше вылетал гость.</b> Старый код каждый тик, когда игрок сдвинулся хоть на 0,02 блока,
 * вызывал {@code connection.teleport(...)} в ту же точку (в том числе по Y). Для игрока на удалённом клиенте
 * (не хост LAN-мира) это ломает ванильный антифлай-счётчик: каждый телепорт ставит
 * {@code awaitingPositionFromClient}, пакеты движения клиента отбрасываются, флаг {@code clientIsFloating}
 * не обновляется, и через 80 тиков сервер кикает с «Flying is not enabled on this server» /
 * «kicked for floating too long». У хоста интегрированного сервера {@code isFlightAllowed()} всегда true —
 * поэтому у него всё работало.</p>
 *
 * <p><b>Как теперь.</b> Телепорт — только если тело уехало дальше {@link #MAX_DRIFT_SQ} по ГОРИЗОНТАЛИ
 * и не чаще раза в {@link #MIN_GAP_TICKS} тиков; вертикаль не трогаем (игрок падает/стоит естественно).</p>
 */
final class TripFreeze {
    static final double MAX_DRIFT_SQ = 2.25;   // 1,5 блока
    static final int MIN_GAP_TICKS = 10;

    private static final Map<UUID, Integer> LAST_TELEPORT = new ConcurrentHashMap<>();

    private TripFreeze() { }

    static void hold(ServerPlayer p, double x, double z) {
        double dx = p.getX() - x, dz = p.getZ() - z;
        if (dx * dx + dz * dz > MAX_DRIFT_SQ) {
            Integer last = LAST_TELEPORT.get(p.getUUID());
            if (last == null || p.tickCount - last >= MIN_GAP_TICKS || p.tickCount < last) {
                LAST_TELEPORT.put(p.getUUID(), p.tickCount);
                p.connection.teleport(x, p.getY(), z, p.getYRot(), p.getXRot());
            }
        }
        Vec3 v = p.getDeltaMovement();
        p.setDeltaMovement(0.0, v.y, 0.0);
        p.setSprinting(false);
        p.setShiftKeyDown(false);
        p.setPose(Pose.STANDING);
    }

    static void release(UUID id) {
        LAST_TELEPORT.remove(id);
    }
}
