package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Vector3f;

/** Server coordinator for youth/trendy mechanics: Hype Coins, Crypto, Energy Drinks, Sneakers, Crate & Live Stream. */
public final class YouthSystems {
    private static final DustParticleOptions NEON_CYAN = new DustParticleOptions(new Vector3f(0.15f, 0.95f, 1.0f), 1.0f);
    private static final DustParticleOptions NEON_PINK = new DustParticleOptions(new Vector3f(1.0f, 0.25f, 0.78f), 1.0f);
    private static final String[] STREAM_CHAT_MESSAGES = {
        "фан_99: ХАРОШШШ 🔥🔥🔥",
        "крипер_про: ЧТО ЗА ТЯГИ?!",
        "мемлорд: ИМБА КОНТЕНТ ЛЕТС ГОУ",
        "вика_тт: передай привет Карине!!",
        "хайпбист: СКИНЬ ПРОМОКОД НА БАНАН",
        "олд_дотер: А ОГРМАГ МУЛЬТИКАСТ БЫЛ??",
        "топ_донатер: ЗАНОСИ ЛУТБОКС 💎",
        "ночной_вайб: ЛУЧШИЙ СТРИМЕР НА СЕРВЕРЕ"
    };

    private static final int MARKET_BASE_PRICE = 42;
    private static int marketPrice = MARKET_BASE_PRICE;
    private static int marketTrend = 1;
    private static long lastMarketTick;

    static final int AIR_JUMP_POTASSIUM_MG = 60;
    /** 500 ms = 120 BPM. */
    static final long RHYTHM_BEAT_MS = 500L;
    /** Upper bound of live-stream viewers; kills, jumps and drifts used to raise it without limit. */
    static final int STREAM_VIEWERS_MAX = 400;

    static void addStreamViewers(CompoundTag s, int delta) {
        s.putInt(DfKeys.STREAM_VIEWERS, Math.clamp((long) s.getInt(DfKeys.STREAM_VIEWERS) + delta, 0, STREAM_VIEWERS_MAX));
    }

    public YouthSystems() { }

    public static void addHypeCoins(ServerPlayer player, int delta) {
        CompoundTag s = DFcraft.state(player);
        int current = Math.max(0, s.getInt(DfKeys.HYPE_COINS));
        s.putInt(DfKeys.HYPE_COINS, Math.max(0, current + delta));
    }

    /** Called on server stop so a new world does not inherit the previous market state. */
    static void resetMarket() {
        marketPrice = MARKET_BASE_PRICE;
        marketTrend = 1;
        lastMarketTick = 0L;
    }

    public static int marketPrice() { return marketPrice; }
    public static int marketTrend() { return marketTrend; }

    public static boolean wearingSneakers(ServerPlayer player) {
        return player.getItemBySlot(EquipmentSlot.FEET).is(DFcraft.CYBER_SNEAKERS.get());
    }

    static boolean drinkEnergy(ServerPlayer player) {
        CompoundTag s = DFcraft.state(player);
        if (AbandonedWorld.inside(player) || NazarArena.inside(player)) {
            player.displayClientMessage(Component.translatable("dfcraft.energy.no_effect"), true);
            return false;
        }
        long now = System.currentTimeMillis();
        // Two-second sip cooldown so a stack of cans cannot be chugged in one tick.
        if (s.getLong(DfKeys.ENERGY_NEXT_AT_MS) > now) {
            player.displayClientMessage(Component.translatable("dfcraft.energy.too_soon"), true);
            return false;
        }
        s.putLong(DfKeys.ENERGY_NEXT_AT_MS, now + 2_000L);
        long windowEnd = s.getLong(DfKeys.ENERGY_WINDOW_END_MS);
        int stacks = windowEnd > now ? s.getInt(DfKeys.ENERGY_STACKS) + 1 : 1;
        s.putLong(DfKeys.ENERGY_WINDOW_END_MS, now + 120_000L);
        s.putInt(DfKeys.ENERGY_STACKS, stacks);
        s.putInt(DfKeys.ENERGY_RUSH_TICKS, 45 * 20);
        // The crash now starts on the second can, not the third: the energy bonus was the cheapest dopamine.
        s.putBoolean(DfKeys.ENERGY_CRASH_PENDING, stacks >= 2);

        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 45 * 20, 1, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 45 * 20, 1, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.JUMP, 45 * 20, 0, true, false, true));

        int k = NutritionSystem.potassiumMg(s);
        s.putInt(DfKeys.NUTRITION_POTASSIUM_MG, Math.min(NutritionSystem.MAX_POTASSIUM_MG, k + 200));
        if (!s.getBoolean(DfKeys.FREEDOM)) {
            // Through the shared tolerance/cap path, not as a flat +15 that ignored every limit.
            DFcraft.grantPhoneDopamine(player, "energy", 15);
        }
        addHypeCoins(player, 15);
        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.4, 0.5, 0.4, 0.12);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 1.4f);
        }
        String msg = stacks >= 2
            ? "⚡ HYPER MONSTER x" + stacks + "! Предупреждение: после заряда будет сахарный краш!"
            : "⚡ HYPER MONSTER! Скорость II, Спешка II, +15 дофамина, +15 ДК!";
        player.displayClientMessage(Component.literal(msg).withStyle(stacks >= 2 ? ChatFormatting.YELLOW : ChatFormatting.AQUA), true);
        PhoneNetwork.sync(player);
        return true;
    }

    static boolean openHypeCrate(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return false;
        int roll = player.getRandom().nextInt(100);
        String dropLabel;
        if (roll < 10) {
            ItemStack main = player.getRandom().nextBoolean()
                ? new ItemStack(DFcraft.CYBER_SCOOTER_ITEM.get())
                : new ItemStack(Items.ENCHANTED_GOLDEN_APPLE);
            giveOrDrop(player, main);
            addHypeCoins(player, 150);
            dropLabel = "★ ЛЕГЕНДАРКА: " + main.getHoverName().getString() + " + 150 ДК!";
        } else if (roll < 35) {
            int sub = player.getRandom().nextInt(2);
            ItemStack main = sub == 0 ? new ItemStack(DFcraft.CYBER_SNEAKERS.get())
                : new ItemStack(DFcraft.STREAM_CAMERA.get());
            giveOrDrop(player, main);
            addHypeCoins(player, 80);
            dropLabel = "◆ ЭПИК: " + main.getHoverName().getString() + " + 80 ДК!";
        } else if (roll < 70) {
            if (player.getRandom().nextBoolean()) {
                giveOrDrop(player, new ItemStack(DFcraft.POWERBANK.get()));
                dropLabel = "● РЕДКИЙ: Пауэрбанк + 50 ДК!";
            } else {
                giveOrDrop(player, new ItemStack(Items.DIAMOND, 3));
                giveOrDrop(player, new ItemStack(DFcraft.ENERGY_DRINK.get()));
                dropLabel = "● РЕДКИЙ: 3 Алмаза + HYPER MONSTER + 50 ДК!";
            }
            addHypeCoins(player, 50);
        } else {
            giveOrDrop(player, new ItemStack(DFcraft.ENERGY_DRINK.get(), 2));
            giveOrDrop(player, new ItemStack(Items.EMERALD, 2));
            addHypeCoins(player, 35);
            dropLabel = "○ ДРОП: 2× HYPER MONSTER + 2 Изумруда + 35 ДК!";
        }

        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.1, player.getZ(), 32, 0.5, 0.5, 0.5, 0.15);
        level.sendParticles(ParticleTypes.FIREWORK, player.getX(), player.getY() + 1.3, player.getZ(), 16, 0.4, 0.4, 0.4, 0.08);
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.85f, 1.2f);
        player.sendSystemMessage(Component.literal("🎁 HYPE DROP: " + dropLabel).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        PhoneNetwork.sync(player);
        return true;
    }

    static void startStream(ServerPlayer player) {
        if (AbandonedWorld.inside(player) || NazarArena.inside(player)) {
            player.displayClientMessage(Component.translatable("dfcraft.stream.no_signal"), true);
            return;
        }
        CompoundTag s = DFcraft.state(player);
        if (s.getBoolean(DfKeys.STREAM_ACTIVE)) {
            player.displayClientMessage(Component.translatable("dfcraft.auto.pryamoy_efir_uzhe_idet_ostalos_s", s.getInt(DfKeys.STREAM_TIMER)), true);
            return;
        }
        // gameTime is monotonic and ignores /time set and sleeping, unlike dayTime.
        long currentDay = player.level().getGameTime() / 24_000L;
        if (s.getLong(DfKeys.STREAM_DAY_INDEX) != currentDay) {
            s.putLong(DfKeys.STREAM_DAY_INDEX, currentDay);
            s.putInt(DfKeys.STREAM_DAILY_TICKS_USED, 0);
        }
        int limitTicks = ServerConfig.streamDailyLimitTicks();
        if (s.getInt(DfKeys.STREAM_DAILY_TICKS_USED) >= limitTicks) {
            player.displayClientMessage(Component.translatable("dfcraft.stream.limit_start").withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        int cd = s.getInt(DfKeys.STREAM_COOLDOWN);
        if (cd > 0) {
            player.displayClientMessage(Component.translatable("dfcraft.auto.kamera_zaryazhaetsya_podozhdite", cd), true);
            return;
        }
        int baseViewers = 24 + s.getInt(DfKeys.STREAM_SUBS) / 3 + player.getRandom().nextInt(25);
        s.putBoolean(DfKeys.STREAM_ACTIVE, true);
        s.putInt(DfKeys.STREAM_TIMER, 60);
        s.putInt(DfKeys.STREAM_VIEWERS, baseViewers);
        s.putString(DfKeys.STREAM_CHAT, "чат: Погнали стрим! Всем привет 👋");
        player.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6f, 1.4f);
        player.sendSystemMessage(Component.translatable("dfcraft.stream.live")
            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        PhoneNetwork.sync(player);
    }

    private static final DustParticleOptions STINK_GREEN = new DustParticleOptions(new Vector3f(0.45f, 0.72f, 0.12f), 1.3f);
    private static final DustParticleOptions STINK_BROWN = new DustParticleOptions(new Vector3f(0.40f, 0.36f, 0.08f), 1.0f);

    /**
     * «Вонь» Траков Назара: зелёное облачко у ног, вонючий вздох раз в несколько секунд,
     * а все живые существа рядом (кроме владельца) получают слабость; игроки ещё и тошноту.
     */
    private static void stinkAura(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel lvl) || player.isSpectator()) return;
        int t = player.tickCount;
        if (t % 4 == 0) {
            lvl.sendParticles(STINK_GREEN, player.getX(), player.getY() + 0.12, player.getZ(), 3, 0.28, 0.06, 0.28, 0.0);
            if (t % 8 == 0) lvl.sendParticles(STINK_BROWN, player.getX(), player.getY() + 0.3, player.getZ(), 2, 0.22, 0.12, 0.22, 0.0);
        }
        if (t % 20 == 0) {
            lvl.sendParticles(ParticleTypes.SNEEZE, player.getX(), player.getY() + 0.25, player.getZ(), 2, 0.2, 0.05, 0.2, 0.01);
            double r = 3.5;
            for (net.minecraft.world.entity.LivingEntity e : lvl.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                    player.getBoundingBox().inflate(r, 1.5, r), x -> x != player && x.isAlive())) {
                if (e instanceof net.minecraft.world.entity.decoration.ArmorStand) continue;
                if (e instanceof ServerPlayer other && (other.isCreative() || other.isSpectator())) continue;
                e.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.WEAKNESS, 80, 0, true, true, true));
                if (e instanceof net.minecraft.world.entity.player.Player)
                    e.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.CONFUSION, 100, 0, true, true, true));
            }
        }
        if (t % 160 == 0) {
            lvl.playSound(null, player.blockPosition(), SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.PLAYERS, 0.35f, 0.5f);
            player.displayClientMessage(Component.literal("Траки Назара воняют на всю округу..."), true);
        }
    }

    /** Sneaker fart: the compressed air escapes when the air-jump lands. */
    static void fart(ServerPlayer player) {
        if (!wearingSneakers(player) || !(player.level() instanceof ServerLevel lvl)) return;
        lvl.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.35f, 0.55f);
        lvl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                player.getX(), player.getY() + 0.15, player.getZ(), 8, 0.18, 0.05, 0.18, 0.01);
    }

    static void handleAirJump(ServerPlayer player) {
        if (!wearingSneakers(player) || player.onGround() || player.isPassenger() ||
            player.getAbilities().flying || player.isInWater()) return;
        CompoundTag s = DFcraft.state(player);
        if (s.getBoolean(DfKeys.AIR_JUMP_USED)) return;
        // Calcium-free potassium sink: a mid-air jump burns K+ from the muscles.
        if (!player.isCreative() && !NutritionSystem.spendPotassium(player, AIR_JUMP_POTASSIUM_MG)) {
            player.displayClientMessage(Component.translatable("dfcraft.auto.sudoroga_ne_hvataet_kaliya_dlya", AIR_JUMP_POTASSIUM_MG), true);
            return;
        }
        s.putBoolean(DfKeys.AIR_JUMP_USED, true);

        Vec3 look = player.getLookAngle();
        Vec3 horiz = new Vec3(look.x, 0.0, look.z);
        if (horiz.lengthSqr() > 1.0e-4) horiz = horiz.normalize().scale(0.42);
        player.setDeltaMovement(horiz.x, 0.58, horiz.z);
        player.hurtMarked = true;
        player.resetFallDistance();

        if (player.level() instanceof ServerLevel server) {
            for (int i = 0; i < 12; i++) {
                double a = Math.PI * 2.0 * i / 12.0;
                server.sendParticles(i % 2 == 0 ? NEON_CYAN : NEON_PINK,
                    player.getX() + Math.cos(a) * 0.5, player.getY() + 0.1, player.getZ() + Math.sin(a) * 0.5,
                    1, 0.02, 0.02, 0.02, 0.0);
            }
            server.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(), 6, 0.25, 0.05, 0.25, 0.02);
            server.playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.45f, 1.6f);
        }
        if (s.getBoolean(DfKeys.STREAM_ACTIVE)) {
            addStreamViewers(s, 12);
            s.putString(DfKeys.STREAM_CHAT, "чат: КАКОЙ ПРЫЖОК НА ТРАКАХ НАЗАРА!! 👟⚡");
        }
    }

    static void boostStreamOnScooter(ServerPlayer player) {
        CompoundTag s = DFcraft.state(player);
        if (s.getBoolean(DfKeys.STREAM_ACTIVE)) {
            addStreamViewers(s, 8);
            s.putString(DfKeys.STREAM_CHAT, "чат: ДРИФТ НА САМОКАТЕ ЖЁСТКИЙ 🛴💨");
        }
    }

    static int handlePhoneAction(ServerPlayer player, String action) {
        CompoundTag s = DFcraft.state(player);
        int hc = Math.max(0, s.getInt(DfKeys.HYPE_COINS));
        int gpu = Math.clamp(s.getInt(DfKeys.GPU_LEVEL), 1, 5);
        int dfc = Math.max(0, s.getInt(DfKeys.DF_COINS));

        switch (action) {
            case "crypto_tap" -> {
                // Rhythm mode: a hidden 120 BPM metronome plays in the phone. Taps close to the beat build a combo,
                // off-beat taps break it. The pulse is audible through the tap sound pitch.
                long now = System.currentTimeMillis();
                if (s.getLong(DfKeys.CRYPTO_TAP_COOLDOWN_MS) > now) {
                    DFcraft.message(player, "Не кликайте слишком быстро!");
                    return 0;
                }
                s.putLong(DfKeys.CRYPTO_TAP_COOLDOWN_MS, now + 180L);
                long phase = now % RHYTHM_BEAT_MS;
                long offBeat = Math.min(phase, RHYTHM_BEAT_MS - phase);
                boolean perfect = offBeat <= 70, good = offBeat <= 140;
                int combo = s.getInt(DfKeys.RHYTHM_COMBO);
                int base = gpu * 2;
                int gain;
                String verdict;
                if (perfect) { combo = Math.min(30, combo + 1); gain = base * (2 + combo / 6); verdict = "🎵 PERFECT"; }
                else if (good) { combo = Math.min(30, combo + 1); gain = base + combo / 3; verdict = "🎶 В ритм"; }
                else { combo = 0; gain = Math.max(1, base / 3); verdict = "💤 Мимо ритма"; }
                s.putInt(DfKeys.RHYTHM_COMBO, combo);
                // The rig used to print up to 70 HC per tap with no ceiling, bypassing the rhythm-game cap.
                gain = PhoneAppsService.reserveHourlyHc(s, now, gain);
                if (gain <= 0) {
                    DFcraft.message(player, "Риг перегрелся: лимит HC за час исчерпан. Передохните.");
                    return 0;
                }
                s.putInt(DfKeys.HYPE_COINS, hc + gain);
                player.playNotifySound(perfect ? SoundEvents.NOTE_BLOCK_PLING.value() : SoundEvents.NOTE_BLOCK_BASEDRUM.value(),
                    SoundSource.PLAYERS, 0.4f, perfect ? 1.6f : 0.8f);
                DFcraft.message(player, verdict + " x" + combo + ": +" + gain + " ДК (Риг Ур." + gpu + ")");
                return 1;
            }
            case "crypto_upgrade" -> {
                if (gpu >= 5) { DFcraft.message(player, "Риг уже максимального 5-го уровня!"); return 0; }
                int cost = gpu * 100;
                if (hc < cost) { DFcraft.message(player, "Нужно " + cost + " ДК для апгрейда рига."); return 0; }
                s.putInt(DfKeys.HYPE_COINS, hc - cost);
                s.putInt(DfKeys.GPU_LEVEL, gpu + 1);
                player.playNotifySound(SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.45f, 1.4f);
                DFcraft.message(player, "Майнинг-риг улучшен до уровня " + (gpu + 1) + "!");
                return 1;
            }
            case "crypto_buy" -> {
                if (hc < marketPrice) { DFcraft.message(player, "Нужно " + marketPrice + " ДК для 1 DFC."); return 0; }
                s.putInt(DfKeys.HYPE_COINS, hc - marketPrice);
                s.putInt(DfKeys.DF_COINS, dfc + 1);
                player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5f, 1.2f);
                DFcraft.message(player, "Куплен 1 DFC за " + marketPrice + " ДК.");
                return 1;
            }
            case "crypto_sell" -> {
                if (dfc <= 0) { DFcraft.message(player, "У вас нет DFCoin для продажи."); return 0; }
                s.putInt(DfKeys.DF_COINS, dfc - 1);
                s.putInt(DfKeys.HYPE_COINS, hc + marketPrice);
                player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5f, 1.2f);
                DFcraft.message(player, "Продан 1 DFC за +" + marketPrice + " ДК!");
                return 1;
            }
            case "shop_energy" -> { return buyShopItem(player, s, 40, new ItemStack(DFcraft.ENERGY_DRINK.get()), "HYPER MONSTER"); }
            case "shop_crate" -> { return buyShopItem(player, s, 120, new ItemStack(DFcraft.HYPE_CRATE.get()), "HYPE DROP"); }
            case "shop_detox" -> {
                if (hc < 150) { DFcraft.message(player, "Нужно 150 ДК для детокса."); return 0; }
                s.putInt(DfKeys.HYPE_COINS, hc - 150);
                s.putInt(DfKeys.ADDICTION, Math.max(0, s.getInt(DfKeys.ADDICTION) - 15));
                if (!s.getBoolean(DfKeys.FREEDOM)) s.putInt(DfKeys.DOPAMINE, Math.min(100, s.getInt(DfKeys.DOPAMINE) + 10));
                player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.4f, 1.3f);
                DFcraft.message(player, "Детокс применён: зависимость −15%, дофамин +10.");
                return 1;
            }
            case "shop_sneakers" -> { return buyShopItem(player, s, 250, new ItemStack(DFcraft.CYBER_SNEAKERS.get()), "Траки Назара"); }
            case "shop_scooter" -> { return buyShopItem(player, s, 400, new ItemStack(DFcraft.CYBER_SCOOTER_ITEM.get()), "CYBER SCOOTER"); }
            case "shop_upgrader" -> { return UpgraderCompat.buy(player, s); }
            case "stream_start" -> { startStream(player); return 1; }
            default -> { return 0; }
        }
    }

    private static int buyShopItem(ServerPlayer player, CompoundTag s, int cost, ItemStack stack, String name) {
        int hc = Math.max(0, s.getInt(DfKeys.HYPE_COINS));
        if (hc < cost) { DFcraft.message(player, "Недостаточно ДК (нужно " + cost + " ДК)."); return 0; }
        s.putInt(DfKeys.HYPE_COINS, hc - cost);
        giveOrDrop(player, stack);
        player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5f, 1.3f);
        DFcraft.message(player, "Куплено: " + name + " (−" + cost + " ДК).");
        return 1;
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent.Post event) {
        long tick = event.getServer().getTickCount();
        // getTickCount() restarts at zero with a new server while the static survives: a backwards jump
        // means a restart, otherwise the market would stay frozen until the old counter is reached again.
        if (tick < lastMarketTick) lastMarketTick = 0L;
        if (tick - lastMarketTick >= 300L) {
            lastMarketTick = tick;
            int delta = event.getServer().overworld().getRandom().nextInt(25) - 12;
            int next = Math.clamp(marketPrice + delta, 15, 120);
            marketTrend = Integer.compare(next, marketPrice);
            marketPrice = next;
        }
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent.Post event) {
        if (!(event.player instanceof ServerPlayer player)) return;
        CompoundTag s = DFcraft.state(player);

        if (player.onGround() && s.getBoolean(DfKeys.AIR_JUMP_USED)) {
            s.putBoolean(DfKeys.AIR_JUMP_USED, false);
            fart(player);
        }
        if (wearingSneakers(player)) stinkAura(player);
        if (player.isSprinting() && player.onGround() && player.tickCount % 3 == 0 && wearingSneakers(player)) {
            ((ServerLevel) player.level()).sendParticles(
                player.tickCount % 6 == 0 ? NEON_CYAN : NEON_PINK,
                player.getX(), player.getY() + 0.08, player.getZ(), 2, 0.18, 0.02, 0.18, 0.0);
        }

        int rush = s.getInt(DfKeys.ENERGY_RUSH_TICKS);
        if (rush > 0) {
            rush--;
            s.putInt(DfKeys.ENERGY_RUSH_TICKS, rush);
            if (rush % 4 == 0 && player.level() instanceof ServerLevel srv) {
                srv.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 0.9, player.getZ(), 1, 0.25, 0.35, 0.25, 0.02);
            }
            if (rush == 0 && s.getBoolean(DfKeys.ENERGY_CRASH_PENDING)) {
                s.putBoolean(DfKeys.ENERGY_CRASH_PENDING, false);
                s.putInt(DfKeys.ENERGY_STACKS, 0);
                player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 12 * 20, 0, true, false, true));
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12 * 20, 0, true, false, true));
                player.sendSystemMessage(Component.translatable("dfcraft.energy.crash").withStyle(ChatFormatting.YELLOW));
            }
        }

        if (s.getBoolean(DfKeys.STREAM_ACTIVE)) {
            // gameTime is monotonic and ignores /time set and sleeping, unlike dayTime.
            long currentDay = player.level().getGameTime() / 24_000L;
            if (s.getLong(DfKeys.STREAM_DAY_INDEX) != currentDay) {
                s.putLong(DfKeys.STREAM_DAY_INDEX, currentDay);
                s.putInt(DfKeys.STREAM_DAILY_TICKS_USED, 0);
            }
            int used = s.getInt(DfKeys.STREAM_DAILY_TICKS_USED) + 1;
            s.putInt(DfKeys.STREAM_DAILY_TICKS_USED, used);
            if (used >= ServerConfig.streamDailyLimitTicks()) {
                s.putBoolean(DfKeys.STREAM_ACTIVE, false);
                s.putInt(DfKeys.STREAM_TIMER, 0);
                s.putInt(DfKeys.STREAM_COOLDOWN, 30);
                player.sendSystemMessage(Component.translatable("dfcraft.stream.limit_end")
                    .withStyle(ChatFormatting.YELLOW));
                PhoneNetwork.sync(player);
            }
        }

        if (player.tickCount % 20 != 0) return;

        if (s.getInt(DfKeys.STREAM_COOLDOWN) > 0) s.putInt(DfKeys.STREAM_COOLDOWN, s.getInt(DfKeys.STREAM_COOLDOWN) - 1);
        if (s.getBoolean(DfKeys.STREAM_ACTIVE)) tickStream(player, s);
    }

    private static void tickStream(ServerPlayer player, CompoundTag s) {
        if (AbandonedWorld.inside(player) || NazarArena.inside(player)) {
            s.putBoolean(DfKeys.STREAM_ACTIVE, false);
            s.putInt(DfKeys.STREAM_TIMER, 0);
            s.putInt(DfKeys.STREAM_COOLDOWN, 45);
            return;
        }
        int remaining = s.getInt(DfKeys.STREAM_TIMER) - 1;
        s.putInt(DfKeys.STREAM_TIMER, Math.max(0, remaining));
        int viewers = Math.min(STREAM_VIEWERS_MAX, Math.max(10, s.getInt(DfKeys.STREAM_VIEWERS) + player.getRandom().nextInt(13) - 4));
        s.putInt(DfKeys.STREAM_VIEWERS, viewers);

        if (player.level() instanceof ServerLevel srv) {
            srv.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.8, player.getZ(), 2, 0.35, 0.15, 0.35, 0.01);
        }

        if (remaining % 8 == 0) {
            String chatLine = STREAM_CHAT_MESSAGES[player.getRandom().nextInt(STREAM_CHAT_MESSAGES.length)];
            s.putString(DfKeys.STREAM_CHAT, chatLine);
        }
        if (remaining % 10 == 0 && !s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.DI_BARGAIN)) {
            DFcraft.grantPhoneDopamine(player, "stream", 2);
        }
        if (remaining % 15 == 0 && player.getRandom().nextFloat() < 0.70F) {
            int donateHc = 15 + viewers / 4 + player.getRandom().nextInt(25);
            addHypeCoins(player, donateHc);
            s.putString(DfKeys.STREAM_CHAT, "💎 ДОНАТ +" + donateHc + " ДК: «ТОП СТРИМ!»");
            player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.35f, 1.5f);
            if (player.getRandom().nextFloat() < 0.25F) {
                giveOrDrop(player, new ItemStack(Items.EMERALD, 1));
            }
        }

        if (remaining <= 0) {
            s.putBoolean(DfKeys.STREAM_ACTIVE, false);
            s.putInt(DfKeys.STREAM_COOLDOWN, 90);
            int gainedSubs = Math.max(1, viewers / 10);
            int totalSubs = s.getInt(DfKeys.STREAM_SUBS) + gainedSubs;
            s.putInt(DfKeys.STREAM_SUBS, totalSubs);
            int rewardHc = 30 + viewers / 2;
            addHypeCoins(player, rewardHc);
            if (player.level() instanceof ServerLevel srv) {
                ExperienceOrb.award(srv, player.position(), 25 + viewers / 3);
            }
            DFcraft.grantPhoneDopamine(player, "stream", 8);
            player.sendSystemMessage(Component.translatable("dfcraft.auto.strim_zavershen_pik_zriteley_s_n", viewers, gainedSubs, totalSubs, rewardHc)
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    @SubscribeEvent
    public void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && wearingSneakers(player)) {
            // Springy soles absorb the first 8 blocks of the fall completely and 75% of the rest.
            event.setDistance(Math.max(0.0F, event.getDistance() - 8.0F));
            event.setDamageMultiplier(0.25F);
        }
    }

    /** Every jump in Cyber Sneakers ends with a loud, deeply regrettable sound. */
    @SubscribeEvent
    public void onSneakerJump(net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !wearingSneakers(player)) return;
        if (!(player.level() instanceof ServerLevel server)) return;
        float pitch = 0.55F + player.getRandom().nextFloat() * 0.35F;
        server.playSound(null, player.blockPosition(), SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.PLAYERS, 1.0F, pitch);
        server.playSound(null, player.blockPosition(), SoundEvents.GOAT_SCREAMING_AMBIENT, SoundSource.PLAYERS, 0.25F, 0.5F);
        server.sendParticles(ParticleTypes.SNEEZE, player.getX(), player.getY() + 0.3, player.getZ(), 6, 0.15, 0.05, 0.15, 0.02);
        server.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 0.4, player.getZ(), 4, 0.1, 0.05, 0.1, 0.01);
        player.displayClientMessage(Component.translatable("dfcraft.car.horn_text"), true);
    }

    @SubscribeEvent
    public void onKillMob(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer killer) {
            CompoundTag s = DFcraft.state(killer);
            if (s.getBoolean(DfKeys.STREAM_ACTIVE)) {
                addStreamViewers(s, 15);
                s.putString(DfKeys.STREAM_CHAT, "чат: ЖЁСТКИЙ КИЛЛ В ЭФИРЕ!! 🔥");
            }
        }
    }
}
