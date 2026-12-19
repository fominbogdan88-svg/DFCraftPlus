package ru.dfcraft;

import java.util.List;

import net.minecraftforge.common.ForgeConfigSpec;

/** Server-side balance and cooldown configuration for DFCraftPlus. */
public final class ServerConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.DoubleValue DOPAMINE_DECAY_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue DOPAMINE_GAIN_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue ADDICTION_GAIN_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue BATTERY_DRAIN_SECONDS_PER_PERCENT;
    public static final ForgeConfigSpec.IntValue DETOX_SAFE_DURATION_SECONDS;
    public static final ForgeConfigSpec.IntValue DETOX_SAFE_DECAY_MULTIPLIER;
    public static final ForgeConfigSpec.IntValue STREAM_DAILY_LIMIT_TICKS;
    public static final ForgeConfigSpec.DoubleValue PROXIMITY_CRAVING_RADIUS;
    public static final ForgeConfigSpec.IntValue PROXIMITY_CRAVING_COOLDOWN_SECONDS;
    public static final ForgeConfigSpec.IntValue PVP_DOPAMINE_STEAL_AMOUNT;
    public static final ForgeConfigSpec.IntValue MATH_TUTOR_CALL_INTERVAL_SECONDS;
    public static final ForgeConfigSpec.IntValue MATH_TUTOR_DOPAMINE_PENALTY;
    public static final ForgeConfigSpec.IntValue MAMO_FAILS_FOR_BOSS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ADMIN_UUIDS;
    public static final ForgeConfigSpec.IntValue NO_PHONE_DRAIN_TICKS;
    public static final ForgeConfigSpec.IntValue CLICKER_COOLDOWN_MS;
    public static final ForgeConfigSpec.IntValue CLICKER_HOURLY_HC_CAP;
    public static final ForgeConfigSpec.IntValue DRUG_COMEDOWN_LIGHT_WEAKNESS_SECONDS;
    public static final ForgeConfigSpec.IntValue DRUG_COMEDOWN_LIGHT_HUNGER_SECONDS;
    public static final ForgeConfigSpec.IntValue DRUG_COMEDOWN_HEAVY_WEAKNESS_SECONDS;
    public static final ForgeConfigSpec.IntValue DRUG_COMEDOWN_HEAVY_HUNGER_SECONDS;
    public static final ForgeConfigSpec.IntValue DRUG_COMEDOWN_HEAVY_CONFUSION_SECONDS;
    public static final ForgeConfigSpec.BooleanValue DEBUG_COMMANDS;
    public static final ForgeConfigSpec.BooleanValue WAVE_ENABLED;
    public static final ForgeConfigSpec.DoubleValue TAXI_FLIGHT_SPEED_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue UPGRADER_SHOP_ENABLED;
    public static final ForgeConfigSpec.ConfigValue<String> UPGRADER_ITEM_ID;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("dopamine_and_addiction");
        DOPAMINE_DECAY_MULTIPLIER = b.comment("Multiplier for passive dopamine decay speed.")
            .defineInRange("dopamineDecayMultiplier", 2.0, 0.25, 10.0);
        DOPAMINE_GAIN_MULTIPLIER = b.comment("Multiplier for dopamine rewards.")
            .defineInRange("dopamineGainMultiplier", 2.5, 0.25, 10.0);
        ADDICTION_GAIN_MULTIPLIER = b.comment("Multiplier for addiction growth.")
            .defineInRange("addictionGainMultiplier", 1.67, 0.25, 10.0);
        b.pop();

        b.push("phone_and_detox");
        BATTERY_DRAIN_SECONDS_PER_PERCENT = b.comment("Seconds of active app usage per 1% phone battery drain.")
            .defineInRange("batteryDrainSecondsPerPercent", 6, 1, 120);
        DETOX_SAFE_DURATION_SECONDS = b.comment("How long the Digital Detox Safe locks the phone (seconds).")
            .defineInRange("detoxSafeDurationSeconds", 180, 15, 3600);
        DETOX_SAFE_DECAY_MULTIPLIER = b.comment("Addiction decay speed multiplier while phone is locked in the Detox Safe.")
            .defineInRange("detoxSafeDecayMultiplier", 3, 1, 20);
        NO_PHONE_DRAIN_TICKS = b.comment("Server ticks per 1 dopamine point lost while the player has no phone (20 ticks = 1 s).")
            .defineInRange("noPhoneDrainTicks", 10, 1, 200);
        b.pop();

        b.push("clicker");
        CLICKER_COOLDOWN_MS = b.comment("Minimum milliseconds between two rhythm-game taps (server side).")
            .defineInRange("clickerCooldownMs", 90, 40, 2000);
        CLICKER_HOURLY_HC_CAP = b.comment("Maximum HypeCoins the tap games (rhythm game and crypto rig) can pay out together in a sliding hour.")
            .defineInRange("clickerHourlyHcCap", 600, 0, 20000);
        b.pop();

        b.push("streams_and_tutors");
        STREAM_DAILY_LIMIT_TICKS = b.comment("Maximum livestream ticks allowed per Minecraft day (2000 = 2 in-game hours).")
            .defineInRange("streamDailyLimitTicks", 2000, 200, 24000);
        MATH_TUTOR_CALL_INTERVAL_SECONDS = b.comment("Average seconds between annoying math tutor calls.")
            .defineInRange("mathTutorCallIntervalSeconds", 240, 30, 3600);
        MATH_TUTOR_DOPAMINE_PENALTY = b.comment("Dopamine drained when failing or ignoring a math tutor call.")
            .defineInRange("mathTutorDopaminePenalty", 6, 1, 50);
        b.pop();

        b.push("multiplayer_and_boss");
        PROXIMITY_CRAVING_RADIUS = b.comment("Radius in blocks for multiplayer craving triggers.")
            .defineInRange("proximityCravingRadius", 12.0, 2.0, 64.0);
        PROXIMITY_CRAVING_COOLDOWN_SECONDS = b.comment("Cooldown between proximity craving pulses per player (seconds).")
            .defineInRange("proximityCravingCooldownSeconds", 20, 3, 600);
        PVP_DOPAMINE_STEAL_AMOUNT = b.comment("Dopamine stolen on PvP kill inside Nazar's Dacha / Arena.")
            .defineInRange("pvpDopamineStealAmount", 15, 1, 100);
        MAMO_FAILS_FOR_BOSS = b.comment("Number of failed Mamo/Momo quests before Batyok boss spawns.")
            .defineInRange("mamoFailsForBoss", 3, 1, 20);
        b.pop();

        b.push("drug_comedown");
        DRUG_COMEDOWN_LIGHT_WEAKNESS_SECONDS = b.comment("Слабость после «Искры»/«Волны», секунды.")
            .defineInRange("drugComedownLightWeaknessSeconds", 12, 1, 600);
        DRUG_COMEDOWN_LIGHT_HUNGER_SECONDS = b.comment("Голод после «Искры»/«Волны», секунды.")
            .defineInRange("drugComedownLightHungerSeconds", 10, 1, 600);
        DRUG_COMEDOWN_HEAVY_WEAKNESS_SECONDS = b.comment("Слабость после «Чёрной», секунды.")
            .defineInRange("drugComedownHeavyWeaknessSeconds", 30, 1, 600);
        DRUG_COMEDOWN_HEAVY_HUNGER_SECONDS = b.comment("Голод после «Чёрной», секунды.")
            .defineInRange("drugComedownHeavyHungerSeconds", 20, 1, 600);
        DRUG_COMEDOWN_HEAVY_CONFUSION_SECONDS = b.comment("Тошнота после «Чёрной», секунды.")
            .defineInRange("drugComedownHeavyConfusionSeconds", 8, 1, 600);
        b.pop();

        b.push("drugs");
        WAVE_ENABLED = b.comment("«Волна» (sugar_wave) в продаже и в инвентаре. false — экстренное отключение:",
                "покупка отвечает «нет в наличии», применение предмета тоже ничего не запускает.",
                "«Искра» и «Чёрная» этим переключателем не затрагиваются.")
            .define("waveEnabled", false);
        b.pop();

        b.push("taxi");
        TAXI_FLIGHT_SPEED_MULTIPLIER = b.comment("Множитель горизонтальной скорости полёта Момо такси.",
                "1.0 — как было до ускорения; скорость режется потолком и подлётом к цели.")
            .defineInRange("taxiFlightSpeedMultiplier", 1.9, 1.0, 4.0);
        b.pop();

        b.push("compat_upgrader");
        UPGRADER_SHOP_ENABLED = b.comment("Sell the 'Upgrader items' mod's Upgrader for DFC (crypto) in the phone's Crypto shop.")
            .define("upgraderShopEnabled", true);
        UPGRADER_ITEM_ID = b.comment("Registry id of the item sold in the Crypto shop. Default is the Upgrader items mod. "
                + "Price is fixed at 1489 DFC (UpgraderCompat.PRICE_DFC).")
            .define("upgraderItemId", "upgrader:upgrader");
        b.pop();

        b.push("admin");
        DEBUG_COMMANDS = b.comment("DEPRECATED: ignored. /dfcraft_admin is always registered and gated by the "
                + "owner unlock flag only, so this switch no longer turns the test subtree on or off.")
            .define("debugCommands", false);
        ADMIN_UUIDS = b.comment("DEPRECATED: ignored. An op level or a listed UUID no longer grants /dfcraft_admin; "
                + "the hidden owner unlock is the only way in.")
            .defineListAllowEmpty("adminUuids", List.of(), o -> o instanceof String);
        b.pop();

        SPEC = b.build();
    }

    private ServerConfig() { }

    public static double dopamineDecayMultiplier() {
        return SPEC.isLoaded() ? DOPAMINE_DECAY_MULTIPLIER.get() : 2.0;
    }

    public static double dopamineGainMultiplier() {
        return SPEC.isLoaded() ? DOPAMINE_GAIN_MULTIPLIER.get() : 2.5;
    }

    public static double addictionGainMultiplier() {
        return SPEC.isLoaded() ? ADDICTION_GAIN_MULTIPLIER.get() : 1.67;
    }

    public static int batteryDrainSecondsPerPercent() {
        return SPEC.isLoaded() ? BATTERY_DRAIN_SECONDS_PER_PERCENT.get() : 6;
    }

    public static int detoxSafeDurationSeconds() {
        return SPEC.isLoaded() ? DETOX_SAFE_DURATION_SECONDS.get() : 180;
    }

    public static int detoxSafeDecayMultiplier() {
        return SPEC.isLoaded() ? DETOX_SAFE_DECAY_MULTIPLIER.get() : 3;
    }

    public static int streamDailyLimitTicks() {
        return SPEC.isLoaded() ? STREAM_DAILY_LIMIT_TICKS.get() : 2000;
    }

    public static double proximityCravingRadius() {
        return SPEC.isLoaded() ? PROXIMITY_CRAVING_RADIUS.get() : 12.0;
    }

    public static int proximityCravingCooldownSeconds() {
        return SPEC.isLoaded() ? PROXIMITY_CRAVING_COOLDOWN_SECONDS.get() : 20;
    }

    public static int pvpDopamineStealAmount() {
        return SPEC.isLoaded() ? PVP_DOPAMINE_STEAL_AMOUNT.get() : 15;
    }

    public static int mathTutorCallIntervalSeconds() {
        return SPEC.isLoaded() ? MATH_TUTOR_CALL_INTERVAL_SECONDS.get() : 240;
    }

    public static int mathTutorDopaminePenalty() {
        return SPEC.isLoaded() ? MATH_TUTOR_DOPAMINE_PENALTY.get() : 6;
    }

    public static List<? extends String> adminUuids() {
        return SPEC.isLoaded() ? ADMIN_UUIDS.get() : List.of();
    }

    public static boolean debugCommands() {
        return SPEC.isLoaded() && DEBUG_COMMANDS.get();
    }

    public static int clickerCooldownMs() {
        return SPEC.isLoaded() ? CLICKER_COOLDOWN_MS.get() : 90;
    }

    public static int clickerHourlyHcCap() {
        return SPEC.isLoaded() ? CLICKER_HOURLY_HC_CAP.get() : 600;
    }

    public static int noPhoneDrainTicks() {
        return SPEC.isLoaded() ? NO_PHONE_DRAIN_TICKS.get() : 10;
    }

    public static int mamoFailsForBoss() {
        return SPEC.isLoaded() ? MAMO_FAILS_FOR_BOSS.get() : 3;
    }

    public static int drugComedownLightWeaknessSeconds() {
        return SPEC.isLoaded() ? DRUG_COMEDOWN_LIGHT_WEAKNESS_SECONDS.get() : 12;
    }

    public static int drugComedownLightHungerSeconds() {
        return SPEC.isLoaded() ? DRUG_COMEDOWN_LIGHT_HUNGER_SECONDS.get() : 10;
    }

    public static int drugComedownHeavyWeaknessSeconds() {
        return SPEC.isLoaded() ? DRUG_COMEDOWN_HEAVY_WEAKNESS_SECONDS.get() : 30;
    }

    public static int drugComedownHeavyHungerSeconds() {
        return SPEC.isLoaded() ? DRUG_COMEDOWN_HEAVY_HUNGER_SECONDS.get() : 20;
    }

    public static int drugComedownHeavyConfusionSeconds() {
        return SPEC.isLoaded() ? DRUG_COMEDOWN_HEAVY_CONFUSION_SECONDS.get() : 8;
    }

    /** Экстренный выключатель «Волны»: false — «нет в наличии» и при покупке, и при использовании. */
    public static boolean waveEnabled() {
        return SPEC.isLoaded() && WAVE_ENABLED.get();
    }

    public static double taxiFlightSpeedMultiplier() {
        return SPEC.isLoaded() ? TAXI_FLIGHT_SPEED_MULTIPLIER.get() : 1.9;
    }

    public static boolean upgraderShopEnabled() {
        return !SPEC.isLoaded() || UPGRADER_SHOP_ENABLED.get();
    }

    public static String upgraderItemId() {
        return SPEC.isLoaded() ? UPGRADER_ITEM_ID.get() : "upgrader:upgrader";
    }
}
