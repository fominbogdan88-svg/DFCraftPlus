package ru.dfcraft;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Точка спавна и «въезд» в заброшенные земли.
 *
 * <p>Раньше мод ставил мировой спавн на въезд в Выселки и телепортировал туда же при первом входе и при
 * респавне без кровати — игрок оказывался внутри старой деревни, да ещё и в тумане земель (видно ~28 блоков).
 * Теперь спавн обычный, в нормальном мире: {@link #ensureNormalSpawn(ServerLevel)} только выправляет уже
 * испорченную сохранённую точку (если она всё-таки попала в земли).</p>
 */
public final class LandsSpawn {
    /** Ближе этого к деревне спавн считаем «в землях». */
    private static final double SAFE_DISTANCE = 140.0;
    /** На сколько отодвигать спавн от деревни (туман земель гаснет к 110 блокам). */
    private static final int RELOCATE_DISTANCE = 320;

    private LandsSpawn() { }

    /**
     * Въезд в деревню: 24 блока к северу от центра, на поверхности (для тестов и админских команд).
     *
     * <p>В заброшенном мире нет ни рельефа, ни карты высот (одна пустота), поэтому высота берётся
     * по площадке деревень: {@code GROUND_Y} + 1 — позиция ног.
     */
    public static BlockPos entrance(ServerLevel ow, AbandonedLands.Village v) {
        int x = v.cx(), z = v.cz() - 24;
        if (ow.dimension().equals(AbandonedWorld.DIMENSION)) return new BlockPos(x, AbandonedLands.GROUND_Y + 1, z);
        return new BlockPos(x, ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    /**
     * Оставляет мировой спавн как есть, если он вне земель, и переносит его на {@value #RELOCATE_DISTANCE}
     * блоков к северу от ближайшей деревни, если он внутри (например, его туда поставила прошлая версия мода).
     */
    public static void ensureNormalSpawn(ServerLevel ow) {
        BlockPos spawn = ow.getSharedSpawnPos();
        if (AbandonedLands.nearest(spawn.getX(), spawn.getZ()) >= SAFE_DISTANCE) return;
        AbandonedLands.Village village = AbandonedLands.nearestVillage(spawn.getX(), spawn.getZ());
        BlockPos target = surface(ow, village.cx(), village.cz() - RELOCATE_DISTANCE);
        ow.setDefaultSpawnPos(target, 0f);
    }

    /** Ближайшая суша: ищем в радиусе 48 блоков точку, где под ногами твёрдый блок, а не вода. */
    private static BlockPos surface(ServerLevel ow, int x, int z) {
        for (int r = 0; r <= 48; r += 8) {
            for (int dx = -r; dx <= r; dx += 8) {
                for (int dz = -r; dz <= r; dz += 8) {
                    int px = x + dx, pz = z + dz;
                    BlockPos top = new BlockPos(px, ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz), pz);
                    BlockState below = ow.getBlockState(top.below());
                    if (below.isAir() || below.getFluidState().is(FluidTags.WATER) || !below.blocksMotion()) continue;
                    if (ow.getFluidState(top).is(FluidTags.WATER)) continue;
                    return top;
                }
            }
        }
        return new BlockPos(x, ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }
}
