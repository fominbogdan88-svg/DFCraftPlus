package ru.dfcraft;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mojang.logging.LogUtils;

/**
 * Single source of truth for the per-player plot offset used by Nazar's dacha and the abandoned world.
 *
 * <p>The offset is derived from the player UUID: 18 bits per axis, 64 blocks per plot. Two different
 * players can therefore land on the same plot (birthday collision over 2^36 cells), which used to be
 * invisible — the second player simply built inside the first one's arena. {@link #note(UUID)} keeps a
 * registry of used plots and warns once per collision.
 */
public final class PlotAllocator {
    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();
    private static final int MASK = 0x3ffff;
    private static final int CENTER = 131072;
    private static final int PLOT_SIZE = 64;
    private static final Map<Long, UUID> USED = new ConcurrentHashMap<>();

    private PlotAllocator() {
    }

    public static int originX(UUID id) {
        return (((int) (id.getMostSignificantBits() & MASK)) - CENTER) * PLOT_SIZE;
    }

    public static int originZ(UUID id) {
        return (((int) (id.getLeastSignificantBits() & MASK)) - CENTER) * PLOT_SIZE;
    }

    private static long key(UUID id) {
        return ((long) originX(id) << 32) ^ (originZ(id) & 0xffffffffL);
    }

    /** Registers the plot of this player and reports a collision with a different UUID. */
    public static void note(UUID id) {
        UUID previous = USED.putIfAbsent(key(id), id);
        if (previous != null && !previous.equals(id)) {
            LOGGER.warn("Plot collision: {} and {} share the plot at x={} z={}; geometry will overlap",
                    previous, id, originX(id), originZ(id));
        }
    }

    /** Number of distinct plots seen since the server started (diagnostics). */
    public static int usedPlots() {
        return USED.size();
    }
}
