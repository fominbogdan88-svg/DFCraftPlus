package ru.dfcraft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;
import ru.dfcraft.client.DotaVideoPlayer;
import ru.dfcraft.client.GreyWorldHallucinations;
import ru.dfcraft.client.LipstickAlert;
import ru.dfcraft.client.PhoneClientState;
import ru.dfcraft.client.PotassiumWidthClient;
import ru.dfcraft.client.TrialScreen;

/** Client UI requests are validated against server-side player state. */
public final class PhoneNetwork {
    public record Action(String action, String text) { }
    public record Trial(String[] options, String feedback, boolean close) { }
    public record DotaVideoCue(int preferredClip) { }
    public record ScreenAlert(int durationTicks) { }
    public record AftermathCue(int durationTicks) { }
    public record PotassiumWidthSync(int entityId, int potassiumMg) { }
    public record ProteinBulkSync(int entityId, int proteinGrams) { }
    public record CarInputPacket(int entityId, boolean handbrake, boolean horn, boolean toggleLights, boolean toggleRadio, int turnSignal) { }
    public record ProteinTransferPacket(int targetEntityId, int blockX, int blockY, int blockZ, int amount) { }
    public record HallucinationCuePacket(int kind, int intensity) { }
    public record DrugTripPacket(int tier, int ticks) { }
    /** mode: 1 = старт «я рыба», 0 = всплыл (плавно), -1 = снять сразу (смерть/урон/выход). */
    public record FishPacket(int mode, int ticks) { }
    /** mode: 1 = старт полёта на элитрах (Чёрная), 0 = плавное приземление, -1 = прервать сразу. */
    public record BlackFlightPacket(int mode, int ticks) { }

    public record State(int dopamine, String status, String session, int timer, int cooldown, int views,
                        int dotaChoice, int dotaStep, boolean dotaCompleted, String octopusChat,
                        String doubleWhopperChat, boolean spotifyActive, boolean spotifyPaused,
                        boolean diBargain, boolean sugarVision, int sparkPrice, int wavePrice, int blackPrice,
                        boolean adultActive, int adultTimer, boolean taxiActive, int taxiX, int taxiZ,
                        int proteinGrams, int potassiumMg,
                        int dotaMmr, int dotaStage, String dotaHero, int dotaGold, String dotaLog,
                        int tiktokLikes, int hypeCoins, int dfCoins, int dfCoinPrice, int dfCoinTrend,
                        int gpuLevel, int watchSteps, int watchStreak,
                        boolean streamActive, int streamViewers, int streamTimer, int streamSubs, String streamChat) { }

    public record ExtraState(int battery, boolean charging, int phoneSkin, int ringtone,
                             int unlockedSkinsMask, int unlockedRingtonesMask, int detoxLockSeconds,
                             int streamDailyTicksUsed, int vodkaTripTicks, int addiction,
                             int notifId, String notifSender, String notifText,
                             boolean mathCallActive, int mathTutorIndex, String mathTutorName,
                             String mathQuestion, String mathOpt0, String mathOpt1, String mathOpt2, String mathOpt3,
                             int mathTimeLeft, int deliverySeconds, String deliveryLabel, int mamoFails,
                             int flags) {
        /** bit 0 = fat, bit 1 = detox lock, bit 2 = stream live, bit 3 = owner admin pages. */
        public boolean fat() { return (flags & 1) != 0; }
        public boolean detoxLocked() { return (flags & 2) != 0; }
        public boolean streamLive() { return (flags & 4) != 0; }
        /** The hidden admin pages exist only for an unlocked owner; the server still checks every action. */
        public boolean admin() { return (flags & 8) != 0; }
        /** bit 4 = дофаминовая яма (вышел из Серого мира без испытаний), bit 5 = испытания Ди пройдены. */
        public boolean dopaminePit() { return (flags & 16) != 0; }
        public boolean trialsPassed() { return (flags & 32) != 0; }
        /** Видео и Dota закрыты: яма или пройденные испытания. */
        public boolean videoLocked() { return (flags & 48) != 0; }
    }

    /**
     * FriendlyByteBuf.writeUtf throws EncoderException when the value is longer than the limit,
     * which kicks the player out of the world until their state is repaired. Always clip first.
     */
    static String clip(String value, int max) {
        if (value == null) {
            return "";
        }
        if (value.length() <= max) {
            return value;
        }
        return value.substring(0, Math.max(0, max - 1)) + "\u2026";
    }

    private static final java.util.Set<String> ACTIONS = java.util.Set.of(
            "add", "adult", "air_jump", "app", "apple", "baked_potato", "banana",
            "beetroot", "beetroot_soup", "buy_black", "buy_spark", "buy_wave", "cake", "cancel", "carrot",
            "clicker", "clicker_open", "cooked_cod", "cooked_salmon", "cookie", "crypto",
            "crypto_buy", "crypto_sell", "crypto_upgrade", "delivery", "delivery_banana",
            "delivery_energy", "delivery_healthy", "delivery_powerbank", "delivery_shawarma", "delivery_vodka",
            "dismiss_status", "dopamine", "dota", "dota_archer", "dota_buy_aghs", "dota_buy_blink",
            "dota_buy_midas", "dota_fight_backdoor", "dota_fight_save", "dota_fight_ult", "dota_lane_farm",
            "dota_lane_gank", "dota_lane_stack", "dota_mag", "dota_new", "dota_ogrmag", "dota_other",
            "dota_pick_invoker", "dota_pick_ogrmag", "dota_pick_pudge", "dota_pick_sf", "dota_replay",
            "dried_kelp", "energy", "ffmpeg", "format", "glow_berries", "golden_apple", "golden_carrot",
            "group", "group_message", "healthy", "home", "honey_block", "honey_bottle", "hype_shop", "karina",
            "karina_signal", "lipstick_heartbeat", "lipstick_resume", "lipstick_start", "mamo", "math_answer",
            "math_ignore", "melon_slice", "menu", "momo", "mushroom_stew", "nazar", "nazar_start", "netherite",
            "no", "notif_block", "notif_ignore", "notif_reply", "octo_message", "octopus", "order", "order_no",
            "order_yes", "perks", "phone_opened", "powerbank", "pumpkin_pie", "rabbit_stew", "rest", "shawarma", "shop",
            "shop_crate", "shop_detox", "shop_energy", "shop_scooter", "shop_sneakers", "shop_upgrader", "skins",
            "slime_block",
            "son", "sponge", "spotify", "spotify_heartbeat", "spotify_pause", "spotify_resume",
            "spotify_start", "spotify_stop", "spotify_track_normal", "squirrel", "stream", "stream_start",
            "summon_scooter", "surge", "surge_axe", "surge_pickaxe", "surge_shovel", "surge_sword",
            "sweet_berries", "sync", "taxi", "taxi_cancel", "taxi_request", "tg", "tg_call_danila",
            "tg_call_karina", "tiktok", "tiktok_like", "tiktok_video_abort", "tiktok_video_begin",
            "tiktok_video_complete", "tiktok_video_stop", "trial_answer", "upg_exchange",
            "upg_exchange_all", "upg_wheel", "vodka", "wendis", "wet_sponge", "yes", "youtube",
            "youtube_pause", "youtube_resume", "youtube_video_abort", "youtube_video_begin",
            "youtube_video_complete", "youtube_video_stop");

    /** Все известные действия телефона — используется для подсказок в /dfcraft <действие>. */
    static java.util.Set<String> knownActions() { return ACTIONS; }

    private static final String[] ACTION_PREFIXES = {
            "admin_", "admin_addiction_", "admin_dopamine_", "admin_views_", "delivery_", "notif_",
            "ringtone_", "skin_"
    };

    private static final int ACTION_BURST = 40;
    private static final int ACTION_PER_SECOND = 20;
    private static final int ACTION_KICK_THRESHOLD = 400;
    private static final java.util.Map<java.util.UUID, Bucket> BUCKETS =
            new java.util.concurrent.ConcurrentHashMap<>();

    private static final class Bucket {
        double tokens = ACTION_BURST;
        long lastMs = System.currentTimeMillis();
        int violations;
    }

    private static boolean known(String action) {
        if (ACTIONS.contains(action)) {
            return true;
        }
        for (String prefix : ACTION_PREFIXES) {
            if (action.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    /** Spends one token of the per-player bucket; false when the player is over the rate limit. */
    private static boolean consumeToken(ServerPlayer player) {
        Bucket bucket = BUCKETS.computeIfAbsent(player.getUUID(), id -> new Bucket());
        long now = System.currentTimeMillis();
        synchronized (bucket) {
            bucket.tokens = Math.min(ACTION_BURST,
                    bucket.tokens + (now - bucket.lastMs) * ACTION_PER_SECOND / 1000.0);
            bucket.lastMs = now;
            if (bucket.tokens < 1.0) {
                if (++bucket.violations > ACTION_KICK_THRESHOLD) {
                    player.connection.disconnect(net.minecraft.network.chat.Component
                            .translatable("dfcraft.net.too_many_packets"));
                }
                return false;
            }
            bucket.tokens -= 1.0;
        }
        return true;
    }

    /** Token bucket + whitelist: a flood or a garbage action never reaches the game logic. */
    private static boolean guard(ServerPlayer player, String action) {
        if (action.isEmpty() || action.length() > 64 || !action.matches("[a-z][a-z0-9_]*")) {
            return false;
        }
        if (!consumeToken(player)) return false;
        if (!known(action)) {
            LOGGER.warn("Dropping unknown phone action '{}' from {}",
                    action, player.getGameProfile().getName());
            return false;
        }
        return true;
    }

    /** Действия, которые обслуживает PhoneAppsService (а не DFcraft.action). */
    private static boolean isPhoneAppsAction(String act) {
        return act.startsWith("delivery_") || act.equals("clicker_tap") || act.startsWith("upg_")
            || act.startsWith("skin_") || act.startsWith("ringtone_") || act.equals("summon_scooter")
            || act.startsWith("notif_") || act.startsWith("tg_call_");
    }

    /**
     * Единая точка входа для действий телефона. Её используют И сетевой пакет, И команды
     * /dfcraft ... — раньше команды шли мимо PhoneAppsService и получали «Неизвестное действие».
     */
    static int dispatch(ServerPlayer p, String act, String text) {
        if (text == null) text = "";
        switch (act) {
            case "trial_answer" -> { AbandonedWorld.answer(p, text); return 1; }
            case "air_jump" -> { YouthSystems.handleAirJump(p); return 1; }
            case "math_answer", "math_ignore" -> { MathTutorService.handleAction(p, act, text); return 1; }
            case "taxi_request" -> { MomoTaxiService.request(p, text); return 1; }
            case "taxi_cancel" -> { MomoTaxiService.cancel(p); return 1; }
            case "group_message" -> { ChatService.doubleWhopperChat(p, text); return 1; }
            case "octo_message" -> { ChatService.octopusChat(p, text); return 1; }
            case "sync" -> { return 1; }
            case "phone_opened" -> { DiRelapse.onPhoneOpened(p); return 1; }
            default -> { }
        }
        if (isPhoneAppsAction(act)) {
            if (AbandonedWorld.inside(p) || NazarArena.inside(p)) { DFcraft.message(p, "Телефон здесь не работает."); return 0; }
            if (!DFcraft.hasPhone(p)) { DFcraft.message(p, "Нужен телефон в инвентаре."); return 0; }
            return PhoneAppsService.handleAction(p, act, text);
        }
        return DFcraft.action(p, act, text);
    }

    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    private static final SimpleChannel CHANNEL = ChannelBuilder.named("dfcraft:phone")
        .networkProtocolVersion(23).simpleChannel();

    static {
        CHANNEL.messageBuilder(Action.class, NetworkDirection.PLAY_TO_SERVER)
            .encoder((msg, buf) -> { buf.writeUtf(clip(msg.action(), 64), 64); buf.writeUtf(clip(msg.text(), 160), 160); })
            .decoder(buf -> new Action(buf.readUtf(64), buf.readUtf(160)))
            .consumerMainThread((msg, ctx) -> {
                ServerPlayer p = ctx.getSender();
                if (p == null) return;
                String act = msg.action();
                if (!guard(p, act)) return;
                dispatch(p, act, msg.text());
                sync(p);
            }).add();

        CHANNEL.messageBuilder(State.class, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg, buf) -> {
                buf.writeVarInt(msg.dopamine()); buf.writeUtf(clip(msg.status(), 512), 512); buf.writeUtf(clip(msg.session(), 32), 32);
                buf.writeVarInt(msg.timer()); buf.writeVarInt(msg.cooldown()); buf.writeVarInt(msg.views());
                buf.writeVarInt(msg.dotaChoice()); buf.writeVarInt(msg.dotaStep()); buf.writeBoolean(msg.dotaCompleted());
                buf.writeUtf(clip(msg.octopusChat(), 2048), 2048); buf.writeUtf(clip(msg.doubleWhopperChat(), 2048), 2048);
                buf.writeBoolean(msg.spotifyActive()); buf.writeBoolean(msg.spotifyPaused());
                buf.writeBoolean(msg.diBargain()); buf.writeBoolean(msg.sugarVision());
                buf.writeVarInt(msg.sparkPrice()); buf.writeVarInt(msg.wavePrice()); buf.writeVarInt(msg.blackPrice());
                buf.writeBoolean(msg.adultActive()); buf.writeVarInt(msg.adultTimer());
                buf.writeBoolean(msg.taxiActive()); buf.writeVarInt(msg.taxiX()); buf.writeVarInt(msg.taxiZ());
                buf.writeVarInt(msg.proteinGrams()); buf.writeVarInt(msg.potassiumMg());
                buf.writeVarInt(msg.dotaMmr()); buf.writeVarInt(msg.dotaStage());
                buf.writeUtf(clip(msg.dotaHero(), 32), 32); buf.writeVarInt(msg.dotaGold()); buf.writeUtf(clip(msg.dotaLog(), 256), 256);
                buf.writeVarInt(msg.tiktokLikes()); buf.writeVarInt(msg.hypeCoins()); buf.writeVarInt(msg.dfCoins());
                buf.writeVarInt(msg.dfCoinPrice()); buf.writeVarInt(msg.dfCoinTrend()); buf.writeVarInt(msg.gpuLevel());
                buf.writeVarInt(msg.watchSteps()); buf.writeVarInt(msg.watchStreak());
                buf.writeBoolean(msg.streamActive()); buf.writeVarInt(msg.streamViewers());
                buf.writeVarInt(msg.streamTimer()); buf.writeVarInt(msg.streamSubs()); buf.writeUtf(clip(msg.streamChat(), 256), 256);
            })
            .decoder(buf -> new State(
                buf.readVarInt(), buf.readUtf(512), buf.readUtf(32), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readUtf(2048),
                buf.readUtf(2048), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(),
                buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readUtf(32), buf.readVarInt(), buf.readUtf(256),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(256)))
            .consumerMainThread((msg, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PhoneClientState.receive(msg)))
            .add();

        CHANNEL.messageBuilder(ExtraState.class, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg, buf) -> {
                buf.writeVarInt(msg.battery()); buf.writeBoolean(msg.charging());
                buf.writeVarInt(msg.phoneSkin()); buf.writeVarInt(msg.ringtone());
                buf.writeVarInt(msg.unlockedSkinsMask()); buf.writeVarInt(msg.unlockedRingtonesMask());
                buf.writeVarInt(msg.detoxLockSeconds()); buf.writeVarInt(msg.streamDailyTicksUsed());
                buf.writeVarInt(msg.vodkaTripTicks()); buf.writeVarInt(msg.addiction());
                buf.writeVarInt(msg.notifId()); buf.writeUtf(clip(msg.notifSender(), 64), 64); buf.writeUtf(clip(msg.notifText(), 256), 256);
                buf.writeBoolean(msg.mathCallActive()); buf.writeVarInt(msg.mathTutorIndex());
                buf.writeUtf(clip(msg.mathTutorName(), 64), 64); buf.writeUtf(clip(msg.mathQuestion(), 256), 256);
                buf.writeUtf(clip(msg.mathOpt0(), 96), 96); buf.writeUtf(clip(msg.mathOpt1(), 96), 96);
                buf.writeUtf(clip(msg.mathOpt2(), 96), 96); buf.writeUtf(clip(msg.mathOpt3(), 96), 96);
                buf.writeVarInt(msg.mathTimeLeft()); buf.writeVarInt(msg.deliverySeconds());
                buf.writeUtf(clip(msg.deliveryLabel(), 96), 96); buf.writeVarInt(msg.mamoFails());
                buf.writeVarInt(msg.flags());
            })
            .decoder(buf -> new ExtraState(
                buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(64), buf.readUtf(256),
                buf.readBoolean(), buf.readVarInt(), buf.readUtf(64), buf.readUtf(256),
                buf.readUtf(96), buf.readUtf(96), buf.readUtf(96), buf.readUtf(96),
                buf.readVarInt(), buf.readVarInt(), buf.readUtf(96), buf.readVarInt(),
                buf.readVarInt()))
            .consumerMainThread((msg, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> PhoneClientState.receiveExtra(msg)))
            .add();

        CHANNEL.messageBuilder(Trial.class, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg, buf) -> {
                buf.writeBoolean(msg.close()); buf.writeUtf(clip(msg.feedback(), 128), 128);
                for (String option : msg.options()) buf.writeUtf(clip(option, 128), 128);
            })
            .decoder(buf -> {
                boolean close = buf.readBoolean(); String feedback = buf.readUtf(128);
                String[] options = new String[5];
                for (int i = 0; i < 5; i++) options[i] = buf.readUtf(128);
                return new Trial(options, feedback, close);
            })
            .consumerMainThread((msg, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TrialScreen.receive(msg)))
            .add();

        CHANNEL.messageBuilder(DotaVideoCue.class, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg, buf) -> buf.writeVarInt(msg.preferredClip()))
            .decoder(buf -> new DotaVideoCue(buf.readVarInt()))
            .consumerMainThread((msg, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> DotaVideoPlayer.start(msg.preferredClip())))
            .add();

        CHANNEL.messageBuilder(ScreenAlert.class, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg, buf) -> buf.writeVarInt(msg.durationTicks()))
            .decoder(buf -> new ScreenAlert(buf.readVarInt()))
            .consumerMainThread((msg, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> LipstickAlert.show(msg.durationTicks())))
            .add();

        CHANNEL.messageBuilder(AftermathCue.class, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg, buf) -> buf.writeVarInt(msg.durationTicks()))
            .decoder(buf -> new AftermathCue(buf.readVarInt()))
            .consumerMainThread((msg, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
                if (msg.durationTicks() <= 0) ru.dfcraft.client.DiAftermath.stop();
                else ru.dfcraft.client.DiAftermath.start(msg.durationTicks());
            }))
            .add();

        CHANNEL.messageBuilder(PotassiumWidthSync.class, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg, buf) -> { buf.writeVarInt(msg.entityId()); buf.writeVarInt(msg.potassiumMg()); })
            .decoder(buf -> new PotassiumWidthSync(buf.readVarInt(), buf.readVarInt()))
            .consumerMainThread((msg, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> PotassiumWidthClient.receive(msg.entityId(), msg.potassiumMg())))
            .add();

        CHANNEL.messageBuilder(ProteinBulkSync.class, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg, buf) -> { buf.writeVarInt(msg.entityId()); buf.writeVarInt(msg.proteinGrams()); })
            .decoder(buf -> new ProteinBulkSync(buf.readVarInt(), buf.readVarInt()))
            .consumerMainThread((msg, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> PotassiumWidthClient.receiveProtein(msg.entityId(), msg.proteinGrams())))
            .add();

        CHANNEL.messageBuilder(CarInputPacket.class, NetworkDirection.PLAY_TO_SERVER)
            .encoder((msg, buf) -> {
                buf.writeVarInt(msg.entityId()); buf.writeBoolean(msg.handbrake()); buf.writeBoolean(msg.horn());
                buf.writeBoolean(msg.toggleLights()); buf.writeBoolean(msg.toggleRadio()); buf.writeVarInt(msg.turnSignal());
            })
            .decoder(buf -> new CarInputPacket(buf.readVarInt(), buf.readBoolean(), buf.readBoolean(),
                buf.readBoolean(), buf.readBoolean(), buf.readVarInt()))
            .consumerMainThread((msg, ctx) -> {
                ServerPlayer p = ctx.getSender();
                if (p != null) AbstractCarEntity.handleDriverPacket(p, msg);
            }).add();

        CHANNEL.messageBuilder(ProteinTransferPacket.class, NetworkDirection.PLAY_TO_SERVER)
            .encoder((msg, buf) -> {
                buf.writeVarInt(msg.targetEntityId()); buf.writeVarInt(msg.blockX());
                buf.writeVarInt(msg.blockY()); buf.writeVarInt(msg.blockZ()); buf.writeVarInt(msg.amount());
            })
            .decoder(buf -> new ProteinTransferPacket(buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarInt(), buf.readVarInt()))
            .consumerMainThread((msg, ctx) -> {
                ServerPlayer p = ctx.getSender();
                if (p != null && consumeToken(p)) DFcraft.handleProteinTransfer(p, msg.targetEntityId(), msg.blockX(), msg.blockY(), msg.blockZ(), msg.amount());
            }).add();

        CHANNEL.messageBuilder(DrugTripPacket.class, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg, buf) -> { buf.writeVarInt(msg.tier()); buf.writeVarInt(msg.ticks()); })
            .decoder(buf -> new DrugTripPacket(buf.readVarInt(), buf.readVarInt()))
            .consumerMainThread((msg, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ru.dfcraft.client.DrugTripFx.receive(msg.tier(), msg.ticks())))
            .add();

        CHANNEL.messageBuilder(FishPacket.class, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg, buf) -> { buf.writeVarInt(msg.mode() + 1); buf.writeVarInt(msg.ticks()); })
            .decoder(buf -> new FishPacket(buf.readVarInt() - 1, buf.readVarInt()))
            .consumerMainThread((msg, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ru.dfcraft.client.FishCamera.receive(msg.mode(), msg.ticks())))
            .add();

        CHANNEL.messageBuilder(BlackFlightPacket.class, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg, buf) -> { buf.writeVarInt(msg.mode() + 1); buf.writeVarInt(msg.ticks()); })
            .decoder(buf -> new BlackFlightPacket(buf.readVarInt() - 1, buf.readVarInt()))
            .consumerMainThread((msg, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ru.dfcraft.client.BlackFlight.receive(msg.mode(), msg.ticks())))
            .add();

        CHANNEL.messageBuilder(HallucinationCuePacket.class, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg, buf) -> { buf.writeVarInt(msg.kind()); buf.writeVarInt(msg.intensity()); })
            .decoder(buf -> new HallucinationCuePacket(buf.readVarInt(), buf.readVarInt()))
            .consumerMainThread((msg, ctx) -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> GreyWorldHallucinations.trigger(msg.kind(), msg.intensity())))
            .add();

        CHANNEL.build();
    }

    private PhoneNetwork() { }
    public static void init() { }
    public static void send(String action, String text) { CHANNEL.send(new Action(action, text), PacketDistributor.SERVER.noArg()); }
    public static void sendCarInput(int entityId, boolean handbrake, boolean horn, boolean toggleLights, boolean toggleRadio, int turnSignal) {
        CHANNEL.send(new CarInputPacket(entityId, handbrake, horn, toggleLights, toggleRadio, turnSignal), PacketDistributor.SERVER.noArg());
    }
    public static void sendProteinTransfer(int entityId, int bx, int by, int bz, int amount) {
        CHANNEL.send(new ProteinTransferPacket(entityId, bx, by, bz, amount), PacketDistributor.SERVER.noArg());
    }
    public static void sendDrugTrip(ServerPlayer p, int tier, int ticks) {
        CHANNEL.send(new DrugTripPacket(tier, ticks), PacketDistributor.PLAYER.with(p));
    }
    public static void sendBlackFlight(ServerPlayer p, int mode, int ticks) {
        CHANNEL.send(new BlackFlightPacket(mode, ticks), PacketDistributor.PLAYER.with(p));
    }
    public static void sendFish(ServerPlayer p, int mode, int ticks) {
        CHANNEL.send(new FishPacket(mode, ticks), PacketDistributor.PLAYER.with(p));
    }
    public static void sendHallucination(ServerPlayer p, int kind, int intensity) {
        CHANNEL.send(new HallucinationCuePacket(kind, intensity), PacketDistributor.PLAYER.with(p));
    }

    static void openTrial(ServerPlayer p, String[] options, String feedback) {
        CHANNEL.send(new Trial(options, feedback, false), PacketDistributor.PLAYER.with(p));
    }
    static void closeTrial(ServerPlayer p) {
        CHANNEL.send(new Trial(new String[]{"", "", "", "", ""}, "", true), PacketDistributor.PLAYER.with(p));
    }
    static void broadcastPotassiumWidth(ServerPlayer target, int potassiumMg) {
        CHANNEL.send(new PotassiumWidthSync(target.getId(), potassiumMg),
            PacketDistributor.TRACKING_ENTITY_AND_SELF.with(target));
    }
    static void broadcastProteinBulk(ServerPlayer target, int proteinGrams) {
        CHANNEL.send(new ProteinBulkSync(target.getId(), proteinGrams),
            PacketDistributor.TRACKING_ENTITY_AND_SELF.with(target));
    }
    static void sendPotassiumWidthToTracker(ServerPlayer viewer, ServerPlayer target) {
        var st = DFcraft.state(target);
        CHANNEL.send(new PotassiumWidthSync(target.getId(), NutritionSystem.potassiumMg(st)), PacketDistributor.PLAYER.with(viewer));
        CHANNEL.send(new ProteinBulkSync(target.getId(), NutritionSystem.proteinGrams(st)), PacketDistributor.PLAYER.with(viewer));
    }
    static void cueDotaVideo(ServerPlayer p, int preferredClip) {
        CHANNEL.send(new DotaVideoCue(Math.floorMod(preferredClip, 2)), PacketDistributor.PLAYER.with(p));
    }
    static void lipstickAlert(ServerPlayer p, int durationTicks) {
        CHANNEL.send(new ScreenAlert(Math.clamp(durationTicks, 1, 200)), PacketDistributor.PLAYER.with(p));
    }
    static void startDiAftermath(ServerPlayer p, int durationTicks) {
        CHANNEL.send(new AftermathCue(Math.clamp(durationTicks, 1, 1_200)), PacketDistributor.PLAYER.with(p));
    }
    static void stopDiAftermath(ServerPlayer p) {
        CHANNEL.send(new AftermathCue(0), PacketDistributor.PLAYER.with(p));
    }

    public static void sync(ServerPlayer p) {
        var s = DFcraft.state(p);
        String visibleSession = s.getString(DfKeys.SESSION);
        int visibleTimer = s.getInt(DfKeys.SESSION_TIMER);
        var sessions = s.getCompound(DfKeys.SESSIONS);
        if (sessions.contains(DfKeys.DOTA)) {
            visibleSession = "dota";
            visibleTimer = sessions.getInt(DfKeys.DOTA);
        } else if (sessions.contains(DfKeys.ADULT)) {
            visibleSession = "adult";
            visibleTimer = sessions.getInt(DfKeys.ADULT);
        } else if (s.getBoolean(DfKeys.SPOTIFY_ACTIVE)) {
            visibleSession = "spotify";
            visibleTimer = s.getInt(DfKeys.SPOTIFY_TIMER);
        }
        boolean adultActive = sessions.contains(DfKeys.ADULT) || s.getString(DfKeys.SESSION).equals("adult");
        int adultTimer = sessions.contains(DfKeys.ADULT) ? sessions.getInt(DfKeys.ADULT) :
            s.getString(DfKeys.SESSION).equals("adult") ? s.getInt(DfKeys.SESSION_TIMER) : 0;
        MomoTaxiService.TaxiView taxi = MomoTaxiService.view(p);
        int mmr = s.contains(DfKeys.DOTA_MMR) ? s.getInt(DfKeys.DOTA_MMR) : 1000;
        int gpu = Math.clamp(s.getInt(DfKeys.GPU_LEVEL), 1, 5);
        State state = new State(
            s.getBoolean(DfKeys.FREEDOM) ? -1 : s.getInt(DfKeys.DOPAMINE), s.getString(DfKeys.PHONE_STATUS), visibleSession,
            visibleTimer, s.getInt(DfKeys.COOLDOWN), s.getInt(DfKeys.VIEWS), s.getInt(DfKeys.DOTA_CHOICE),
            s.getInt(DfKeys.DOTA_STEP), s.getBoolean(DfKeys.DOTA_COMPLETED), s.getString(DfKeys.OCTOPUS_CHAT),
            s.getString(DfKeys.DOUBLE_WHOPPER_CHAT), s.getBoolean(DfKeys.SPOTIFY_ACTIVE), s.getBoolean(DfKeys.SPOTIFY_PAUSED),
            DiRelapse.visibleBargain(s), s.getInt(DfKeys.SUGAR_VISION_SECONDS) > 0,
            DFcraft.sugarPrice(1, s), DFcraft.sugarPrice(2, s), DFcraft.sugarPrice(3, s),
            adultActive, adultTimer, taxi.active(), taxi.x(), taxi.z(),
            NutritionSystem.proteinGrams(s), NutritionSystem.potassiumMg(s),
            mmr, s.getInt(DfKeys.DOTA_STAGE), s.getString(DfKeys.DOTA_HERO), s.getInt(DfKeys.DOTA_GOLD), s.getString(DfKeys.DOTA_LOG),
            s.getInt(DfKeys.TIKTOK_LIKES), Math.max(0, s.getInt(DfKeys.HYPE_COINS)), Math.max(0, s.getInt(DfKeys.DF_COINS)),
            YouthSystems.marketPrice(), YouthSystems.marketTrend(), gpu,
            0, 0,
            s.getBoolean(DfKeys.STREAM_ACTIVE), s.getInt(DfKeys.STREAM_VIEWERS), s.getInt(DfKeys.STREAM_TIMER),
            s.getInt(DfKeys.STREAM_SUBS), s.getString(DfKeys.STREAM_CHAT));

        boolean mathActive = s.getBoolean(DfKeys.MATH_CALL_ACTIVE);
        int tutorIdx = s.getInt(DfKeys.MATH_TUTOR_INDEX);
        int qIdx = s.getInt(DfKeys.MATH_QUESTION_INDEX);
        MathTutorCatalog.Task task = MathTutorCatalog.task(qIdx);
        ExtraState extra = new ExtraState(
            PhoneBatteryService.battery(s), PhoneBatteryService.isCharging(s),
            s.getInt(DfKeys.PHONE_SKIN), s.getInt(DfKeys.PHONE_RINGTONE),
            s.getInt(DfKeys.UNLOCKED_SKINS_MASK) | 1, s.getInt(DfKeys.UNLOCKED_RINGTONES_MASK) | 1,
            DigitalDetoxSafeBlock.lockSeconds(s), s.getInt(DfKeys.STREAM_DAILY_TICKS_USED),
            s.getInt(DfKeys.VODKA_TRIP_TICKS), Math.clamp(s.getBoolean(DfKeys.FREEDOM) ? 0 : s.getInt(DfKeys.ADDICTION), 0, 100),
            s.getInt(DfKeys.PUSH_NOTIF_ID), s.getString(DfKeys.PUSH_SENDER), s.getString(DfKeys.PUSH_TEXT),
            mathActive, tutorIdx, MathTutorCatalog.tutorName(tutorIdx),
            mathActive ? task.question() : "",
            mathActive ? task.options()[0] : "", mathActive ? task.options()[1] : "",
            mathActive ? task.options()[2] : "", mathActive ? task.options()[3] : "",
            s.getInt(DfKeys.MATH_CALL_TIME_LEFT), s.getInt(DfKeys.APP_DELIVERY_SEC),
            s.getString(DfKeys.APP_DELIVERY_LABEL), s.getInt(DfKeys.MAMO_VIOLATIONS),
            (NutritionSystem.fatSeverity(NutritionSystem.potassiumMg(s)) > 0.02 ? 1 : 0)
                    | (DigitalDetoxSafeBlock.lockSeconds(s) > 0 ? 2 : 0)
                    | (s.getBoolean(DfKeys.STREAM_ACTIVE) ? 4 : 0)
                    | (OwnerAccess.allowed(p) ? 8 : 0)
                    | (DopaminePit.in(s) ? 16 : 0)
                    | (DopaminePit.passed(s) ? 32 : 0));

        // Dirty sync: an unchanged snapshot is not resent, and at most one pair per 2 ticks.
        Snapshot snapshot = new Snapshot(state, extra);
        Snapshot previous = LAST_SNAPSHOT.get(p.getUUID());
        Integer lastTick = LAST_SYNC_TICK.get(p.getUUID());
        if (snapshot.equals(previous)) {
            return;
        }
        if (lastTick != null && p.tickCount > lastTick && p.tickCount - lastTick < 2) {
            return;
        }
        LAST_SNAPSHOT.put(p.getUUID(), snapshot);
        LAST_SYNC_TICK.put(p.getUUID(), p.tickCount);
        CHANNEL.send(state, PacketDistributor.PLAYER.with(p));
        CHANNEL.send(extra, PacketDistributor.PLAYER.with(p));
    }

    private record Snapshot(State state, ExtraState extra) { }

    private static final java.util.Map<java.util.UUID, Snapshot> LAST_SNAPSHOT =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<java.util.UUID, Integer> LAST_SYNC_TICK =
            new java.util.concurrent.ConcurrentHashMap<>();

    /** Drops every per-player cache entry for one player; call on logout. */
    public static void forget(java.util.UUID id) {
        LAST_SNAPSHOT.remove(id);
        LAST_SYNC_TICK.remove(id);
        BUCKETS.remove(id);
    }

    /** Drops all per-player caches (server stop / world unload). */
    public static void clearAll() {
        LAST_SNAPSHOT.clear();
        LAST_SYNC_TICK.clear();
        BUCKETS.clear();
    }
}
