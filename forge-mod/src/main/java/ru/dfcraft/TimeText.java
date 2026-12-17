package ru.dfcraft;

import net.minecraft.network.chat.Component;

/** Single place for tick/second conversions so no timer is ever shown 50 times too small. */
public final class TimeText {
    private TimeText() {
    }

    /** Game ticks to whole seconds, never below one. */
    public static long ticksToSeconds(long ticks) {
        return Math.max(1L, (Math.max(0L, ticks) + 19L) / 20L);
    }

    /** Localised short duration: "45 с", "12 мин", "1 ч 05 мин". */
    public static Component describe(long ticks) {
        long seconds = ticksToSeconds(ticks);
        if (seconds >= 3600L) {
            return Component.translatable("dfcraft.time.hours_minutes", seconds / 3600L, (seconds % 3600L) / 60L);
        }
        if (seconds >= 60L) {
            return Component.translatable("dfcraft.time.minutes", seconds / 60L);
        }
        return Component.translatable("dfcraft.time.seconds", seconds);
    }
}
