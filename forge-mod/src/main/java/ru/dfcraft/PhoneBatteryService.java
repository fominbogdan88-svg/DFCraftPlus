package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Server-authoritative smartphone battery tracking, active drain, charging state, and 0%-battery detox shock. */
public final class PhoneBatteryService {
    private static final String BATTERY_KEY = "phoneBattery";
    private static final String DRAIN_ACCUM_KEY = "phoneBatteryDrainSec";
    private static final String CHARGING_TICKS_KEY = "phoneChargingTicks";

    private PhoneBatteryService() { }

    public static void initialize(CompoundTag s) {
        if (!s.contains(BATTERY_KEY)) s.putInt(BATTERY_KEY, 100);
        s.putInt(BATTERY_KEY, Math.clamp(s.getInt(BATTERY_KEY), 0, 100));
    }

    public static int battery(ServerPlayer player) {
        CompoundTag s = DFcraft.state(player);
        initialize(s);
        return s.getInt(BATTERY_KEY);
    }

    public static int battery(CompoundTag s) {
        initialize(s);
        return s.getInt(BATTERY_KEY);
    }

    public static boolean isCharging(CompoundTag s) {
        return s.getInt(CHARGING_TICKS_KEY) > 0;
    }

    public static void markCharging(ServerPlayer player) {
        DFcraft.state(player).putInt(CHARGING_TICKS_KEY, 3);
    }

    public static int charge(ServerPlayer player, int amount) {
        CompoundTag s = DFcraft.state(player);
        initialize(s);
        int next = Math.clamp(s.getInt(BATTERY_KEY) + Math.max(0, amount), 0, 100);
        s.putInt(BATTERY_KEY, next);
        s.putInt(DRAIN_ACCUM_KEY, 0);
        return next;
    }

    public static boolean hasPower(ServerPlayer player) {
        return battery(player) > 0;
    }

    /** Called once per second for each player. */
    public static void tickSecond(ServerPlayer player, CompoundTag s) {
        initialize(s);
        int ch = s.getInt(CHARGING_TICKS_KEY);
        if (ch > 0) s.putInt(CHARGING_TICKS_KEY, ch - 1);

        if (s.getBoolean(DfKeys.FREEDOM) || !DFcraft.hasPhone(player) || player.isCreative() || player.isSpectator()) return;

        int battery = s.getInt(BATTERY_KEY);
        if (battery <= 0) return;

        boolean usingMedia = s.getBoolean(DfKeys.TIKTOK_FEED_ACTIVE)
            || s.getBoolean(DfKeys.YOUTUBE_ACTIVE)
            || (s.getBoolean(DfKeys.SPOTIFY_ACTIVE) && !s.getBoolean(DfKeys.SPOTIFY_PAUSED))
            || s.getCompound(DfKeys.SESSIONS).contains(DfKeys.DOTA)
            || s.getBoolean(DfKeys.STREAM_ACTIVE);
        if (!usingMedia) return;

        int drainStep = Math.max(1, ServerConfig.batteryDrainSecondsPerPercent());
        int accum = s.getInt(DRAIN_ACCUM_KEY) + 1;
        if (accum < drainStep) {
            s.putInt(DRAIN_ACCUM_KEY, accum);
            return;
        }
        s.putInt(DRAIN_ACCUM_KEY, 0);
        int next = Math.max(0, battery - 1);
        s.putInt(BATTERY_KEY, next);

        if (next == 15) {
            player.displayClientMessage(Component.literal("🪫 Заряд телефона 15%! Подключите док-станцию или Пауэрбанк.").withStyle(ChatFormatting.YELLOW), true);
            player.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.5f, 0.6f);
        } else if (next == 0) {
            onBatteryDepleted(player, s);
        }
    }

    public static void onBatteryDepleted(ServerPlayer player, CompoundTag s) {
        stopAllApps(player, s, "Телефон разрядился до 0%!");
        int dop = s.getInt(DfKeys.DOPAMINE);
        int add = s.getInt(DfKeys.ADDICTION);
        s.putInt(DfKeys.DOPAMINE, Math.max(0, dop - 50));
        int nextAddiction = Math.max(0, add - 35);
        s.putInt(DfKeys.ADDICTION, nextAddiction);
        player.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8f, 0.65f);
        player.sendSystemMessage(Component.literal(
            "🪫 Батарея 0%! Резкий провал дофамина (−50), НО цифровая зависимость снизилась (−35 п.п., осталось " + nextAddiction + "%).")
            .withStyle(ChatFormatting.GOLD));
        DFcraft.grantAdvancement(player, "battery_zero");
    }

    public static void stopAllApps(ServerPlayer player, CompoundTag s, String notice) {
        s.remove(DfKeys.SESSIONS);
        s.putString(DfKeys.SESSION, "");
        s.putInt(DfKeys.SESSION_TIMER, 0);
        s.putBoolean(DfKeys.SPOTIFY_ACTIVE, false);
        s.putBoolean(DfKeys.SPOTIFY_PAUSED, false);
        s.putInt(DfKeys.SPOTIFY_LEASE, 0);
        s.putInt(DfKeys.LIPSTICK_LEASE, 0);
        LipstickDomain.release(player);
        s.putBoolean(DfKeys.TIKTOK_FEED_ACTIVE, false);
        s.putBoolean(DfKeys.TIKTOK_VIDEO_IN_PROGRESS, false);
        s.putBoolean(DfKeys.YOUTUBE_ACTIVE, false);
        s.putBoolean(DfKeys.YOUTUBE_VIDEO_IN_PROGRESS, false);
        s.putBoolean(DfKeys.YOUTUBE_PAUSED, false);
        if (s.getBoolean(DfKeys.STREAM_ACTIVE)) {
            s.putBoolean(DfKeys.STREAM_ACTIVE, false);
            s.putInt(DfKeys.STREAM_TIMER, 0);
        }
        if (notice != null && !notice.isEmpty()) DFcraft.message(player, notice);
    }
}
