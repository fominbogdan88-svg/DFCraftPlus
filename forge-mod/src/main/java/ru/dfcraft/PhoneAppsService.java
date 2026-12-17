package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Server logic for modern Phone apps: Food/Item Delivery, Push Notifications, Clicker Mini-Game, Skins & Ringtones. */
public final class PhoneAppsService {
    public static final int BEAT_MS = 500;      // 120 BPM
    public static final int PERFECT_MS = 90;
    public static final int ON_BEAT_MS = 170;
    public static final int MAX_COMBO = 30;

    public static final String[] SKIN_NAMES = {"Midnight OLED", "Cyber Neon", "Rose Gold", "Ocean Glass", "Matrix Emerald"};
    public static final int[] SKIN_COSTS = {0, 80, 140, 200, 300};
    public static final String[] RINGTONE_NAMES = {"Классика", "Фонк-рингтон", "Пиксель-бип", "Октава Pro"};
    public static final int[] RINGTONE_COSTS = {0, 60, 120, 180};

    private static final String[] PUSH_SENDERS = {"Карина", "Батёк", "Момо", "Сын"};
    private static final String[] PUSH_TEXTS = {
        "Назар, где еда?! Хочу шаурму или банан прямо сейчас!",
        "Сынок, опять в телефоне залипаешь? Завязывай с этим.",
        "Я уже рядом с перекрёстком, хочешь доставку или такси?",
        "Пап, купи мне что-нибудь хайповое из магазина!"
    };

    private PhoneAppsService() { }

    public static void tickSecond(ServerPlayer player, CompoundTag s) {
        if (GreyWorld.inside(player) || NazarArena.inside(player) || !DFcraft.hasPhone(player) || !PhoneBatteryService.hasPower(player)) {
            return;
        }
        // 1. Active delivery countdown
        int deliverySec = s.getInt("appDeliverySec");
        if (deliverySec > 0) {
            deliverySec--;
            s.putInt("appDeliverySec", deliverySec);
            if (deliverySec == 0) {
                completeDelivery(player, s);
            }
        }
        // 2. Scooter summon cooldown
        int scooterCd = s.getInt("appScooterSummonCd");
        if (scooterCd > 0) s.putInt("appScooterSummonCd", scooterCd - 1);

        // 3. Push notifications every ~90-140s
        if (s.getInt("pushNotifId") == 0) {
            int timer = s.getInt("pushNextTimer");
            if (timer <= 0) {
                if (s.contains("pushNextTimer")) {
                    triggerPush(player, s);
                }
                s.putInt("pushNextTimer", 95 + player.getRandom().nextInt(45));
            } else {
                s.putInt("pushNextTimer", timer - 1);
            }
        } else {
            int ttl = s.getInt("pushNotifTtl");
            if (ttl > 0) s.putInt("pushNotifTtl", ttl - 1);
            else clearPush(s);
        }
    }

    private static void triggerPush(ServerPlayer player, CompoundTag s) {
        int who = player.getRandom().nextInt(PUSH_SENDERS.length);
        // Respect blocked contacts
        int blockedMask = s.getInt("pushBlockedMask");
        for (int tries = 0; tries < 4; tries++) {
            int idx = (who + tries) % PUSH_SENDERS.length;
            if ((blockedMask & (1 << idx)) == 0) {
                who = idx;
                break;
            }
        }
        if ((blockedMask & (1 << who)) != 0) return;

        s.putInt("pushNotifId", who + 1);
        s.putString("pushSender", PUSH_SENDERS[who]);
        s.putString("pushText", PUSH_TEXTS[who]);
        s.putInt("pushNotifTtl", 45);
        playRingtone(player, s, 1.35f);
        player.displayClientMessage(Component.literal("🔔 Уведомление от " + PUSH_SENDERS[who] + ": откройте телефон!").withStyle(ChatFormatting.AQUA), true);
    }

    public static void playRingtone(ServerPlayer player, CompoundTag s, float pitchBoost) {
        int ring = Math.clamp(s.getInt("phoneRingtone"), 0, RINGTONE_NAMES.length - 1);
        var sound = switch (ring) {
            case 1 -> SoundEvents.NOTE_BLOCK_BASS.value();
            case 2 -> SoundEvents.NOTE_BLOCK_BIT.value();
            case 3 -> SoundEvents.AMETHYST_BLOCK_CHIME;
            default -> SoundEvents.NOTE_BLOCK_PLING.value();
        };
        player.playNotifySound(sound, SoundSource.PLAYERS, 0.55f, pitchBoost);
    }

    private static void clearPush(CompoundTag s) {
        s.putInt("pushNotifId", 0);
        s.putString("pushSender", "");
        s.putString("pushText", "");
        s.putInt("pushNotifTtl", 0);
    }

    public static int handleAction(ServerPlayer player, String action, String text) {
        CompoundTag s = DFcraft.state(player);
        if (!PhoneBatteryService.hasPower(player)) {
            DFcraft.message(player, "Телефон разряжен (0%). Используйте Пауэрбанк или Док-станцию.");
            return 0;
        }
        switch (action) {
            case "clicker_open" -> { return 1; }
            case "clicker_tap" -> { return clickerTap(player, s); }
            case "vault_deposit" -> { return PhoneVault.deposit(player, parseInt(text, -1), false); }
            case "vault_deposit_all" -> { return PhoneVault.deposit(player, parseInt(text, -1), true); }
            case "vault_withdraw" -> { return PhoneVault.withdraw(player); }
            case "tg_call_danila" -> { return DanilaService.call(player); }
            case "tg_call_karina" -> { return KarinaService.callTo(player); }
            case "delivery_shawarma" -> { return startDelivery(player, s, "shawarma", "Шаурма (доставка)", 35, 22); }
            case "delivery_banana" -> { return startDelivery(player, s, "banana", "Банан VIP", 60, 25); }
            case "delivery_healthy" -> { return startDelivery(player, s, "healthy", "ЗОЖ-набор (яблоки+лосось)", 25, 20); }
            case "delivery_energy" -> { return startDelivery(player, s, "energy", "HYPER MONSTER x2", 40, 22); }
            case "delivery_powerbank" -> { return startDelivery(player, s, "powerbank", "Пауэрбанк", 80, 26); }
            case "delivery_vodka" -> { return startDelivery(player, s, "vodka", "Водка «Хаски»", 150, 30); }
            case "summon_scooter" -> {
                if (s.getInt("appScooterSummonCd") > 0) {
                    DFcraft.message(player, "Призыв самоката на перезарядке (" + s.getInt("appScooterSummonCd") + " с).");
                    return 0;
                }
                int hc = Math.max(0, s.getInt("hypeCoins"));
                if (hc < 120) {
                    DFcraft.message(player, "Нужно 120 HC для вызова Cyber Scooter.");
                    return 0;
                }
                if (!(player.level() instanceof ServerLevel srv)) return 0;
                Vec3 fwd = player.getLookAngle();
                BlockPos pos = MomoTaxiService.findSafeSurface(srv,
                    (int) Math.floor(player.getX() + fwd.x * 2.5),
                    (int) Math.floor(player.getZ() + fwd.z * 2.5), 3);
                if (pos == null) {
                    DFcraft.message(player, "Нет ровного места рядом для самоката.");
                    return 0;
                }
                CyberScooterEntity scooter = DFcraft.CYBER_SCOOTER.get().create(srv);
                if (scooter == null) return 0;
                scooter.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), 0.0f);
                if (!srv.noCollision(scooter) || !srv.addFreshEntity(scooter)) {
                    scooter.discard();
                    DFcraft.message(player, "Самокат не поместился рядом.");
                    return 0;
                }
                s.putInt("hypeCoins", hc - 120);
                s.putInt("appScooterSummonCd", 60);
                srv.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 18, 0.4, 0.4, 0.4, 0.1);
                player.startRiding(scooter, true);
                DFcraft.message(player, "🛴 Cyber Scooter вызван и припаркован под вами! (−120 HC)");
                return 1;
            }
            case "notif_reply" -> { return resolvePush(player, s, 1); }
            case "notif_ignore" -> { return resolvePush(player, s, 2); }
            case "notif_block" -> { return resolvePush(player, s, 3); }
            default -> {
                if (action.startsWith("skin_")) {
                    int idx = parseIndex(action.substring(5), SKIN_NAMES.length);
                    if (idx < 0) return 0;
                    int mask = s.getInt("unlockedSkinsMask") | 1;
                    if ((mask & (1 << idx)) == 0) {
                        int cost = SKIN_COSTS[idx];
                        int hc = Math.max(0, s.getInt("hypeCoins"));
                        if (hc < cost) {
                            DFcraft.message(player, "Нужно " + cost + " HC для скина «" + SKIN_NAMES[idx] + "».");
                            return 0;
                        }
                        s.putInt("hypeCoins", hc - cost);
                        mask |= (1 << idx);
                        s.putInt("unlockedSkinsMask", mask);
                    }
                    s.putInt("phoneSkin", idx);
                    DFcraft.message(player, "🎨 Установлена тема: " + SKIN_NAMES[idx]);
                    return 1;
                }
                if (action.startsWith("ringtone_")) {
                    int idx = parseIndex(action.substring(9), RINGTONE_NAMES.length);
                    if (idx < 0) return 0;
                    int mask = s.getInt("unlockedRingtonesMask") | 1;
                    if ((mask & (1 << idx)) == 0) {
                        int cost = RINGTONE_COSTS[idx];
                        int hc = Math.max(0, s.getInt("hypeCoins"));
                        if (hc < cost) {
                            DFcraft.message(player, "Нужно " + cost + " HC для рингтона «" + RINGTONE_NAMES[idx] + "».");
                            return 0;
                        }
                        s.putInt("hypeCoins", hc - cost);
                        mask |= (1 << idx);
                        s.putInt("unlockedRingtonesMask", mask);
                    }
                    s.putInt("phoneRingtone", idx);
                    playRingtone(player, s, 1.2f);
                    DFcraft.message(player, "🔔 Рингтон: " + RINGTONE_NAMES[idx]);
                    return 1;
                }
                return 0;
            }
        }
    }

    private static int parseIndex(String raw, int limit) {
        try {
            int i = Integer.parseInt(raw);
            return (i >= 0 && i < limit) ? i : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static int startDelivery(ServerPlayer player, CompoundTag s, String key, String label, int cost, int seconds) {
        if (s.getInt("appDeliverySec") > 0) {
            DFcraft.message(player, "Доставка уже в пути: осталось " + s.getInt("appDeliverySec") + " с.");
            return 0;
        }
        int hc = Math.max(0, s.getInt("hypeCoins"));
        if (hc < cost) {
            DFcraft.message(player, "Недостаточно HC для заказа (нужно " + cost + " HC).");
            return 0;
        }
        s.putInt("hypeCoins", hc - cost);
        s.putString("appDeliveryItem", key);
        s.putString("appDeliveryLabel", label);
        s.putInt("appDeliverySec", seconds);
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5f, 1.3f);
        DFcraft.message(player, "📦 Заказ «" + label + "» принят! Доставка через " + seconds + " с.");
        return 1;
    }

    /** 120 BPM rhythm game: PERFECT (<=90 ms) x3, on-beat (<=170 ms) x2, otherwise a miss. */
    private static int clickerTap(ServerPlayer player, CompoundTag s) {
        long now = System.currentTimeMillis();
        if (s.getLong("clickerReadyAtMs") > now) {
            return 0;
        }
        s.putLong("clickerReadyAtMs", now + ServerConfig.clickerCooldownMs());
        // Sliding one-hour window: without it the rhythm game prints HypeCoins faster than any shop price.
        long windowStart = s.getLong("clickerWindowStartMs");
        int windowCoins = s.getInt("clickerWindowCoins");
        if (windowStart <= 0L || now - windowStart >= 3_600_000L) {
            windowStart = now;
            windowCoins = 0;
        }
        int cap = ServerConfig.clickerHourlyHcCap();
        if (windowCoins >= cap) {
            s.putLong("clickerWindowStartMs", windowStart);
            s.putInt("clickerWindowCoins", windowCoins);
            if (s.getInt("clickerTiredAtMs") == 0 || now - s.getLong("clickerTiredAtMs") > 60_000L) {
                s.putLong("clickerTiredAtMs", now);
                player.displayClientMessage(Component.translatable("dfcraft.clicker.tired", cap), true);
            }
            return 0;
        }
        long phase = Math.floorMod(now, BEAT_MS);
        long offBeat = Math.min(phase, BEAT_MS - phase);
        String grade;
        int multiplier;
        if (offBeat <= PERFECT_MS) {
            grade = "PERFECT";
            multiplier = 3;
            s.putInt("clickerPerfects", s.getInt("clickerPerfects") + 1);
        } else if (offBeat <= ON_BEAT_MS) {
            grade = "В РИТМ";
            multiplier = 2;
            s.putInt("clickerGoods", s.getInt("clickerGoods") + 1);
        } else {
            grade = "МИМО";
            multiplier = 1;
            s.putInt("clickerMisses", s.getInt("clickerMisses") + 1);
        }
        int combo = multiplier > 1 ? Math.min(MAX_COMBO, s.getInt("clickerCombo") + 1) : 0;
        s.putInt("clickerCombo", combo);
        s.putInt("clickerMaxCombo", Math.max(combo, s.getInt("clickerMaxCombo")));
        s.putString("clickerGrade", grade);
        s.putInt("clickerGradeTicks", 40);
        int coins = Math.min(multiplier + combo / 10, Math.max(0, cap - windowCoins));
        windowCoins += coins;
        s.putLong("clickerWindowStartMs", windowStart);
        s.putInt("clickerWindowCoins", windowCoins);
        if (coins > 0) YouthSystems.addHypeCoins(player, coins);
        String bonus = "";
        if (multiplier == 3 && combo % 5 == 0 && combo > 0 && !s.getBoolean("freedom") && !s.getBoolean("diBargain")) {
            DFcraft.grantPhoneDopamine(player, "clicker", 1);
            DFcraft.grantPhoneAddiction(player, 1);
            bonus = ", +дофамин";
        }
        player.playNotifySound(SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS,
                0.4f, multiplier == 3 ? 1.7f : multiplier == 2 ? 1.3f : 0.7f);
        // Action bar, not chat: one tap per beat would flood the chat for everyone else.
        player.displayClientMessage(Component.translatable("dfcraft.clicker.tap",
                grade, combo, MAX_COMBO, coins, bonus), true);
        return 1;
    }

    private static int parseInt(String text, int fallback) {
        try {
            return Integer.parseInt(text.trim());
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    private static void completeDelivery(ServerPlayer player, CompoundTag s) {
        String key = s.getString("appDeliveryItem");
        String label = s.getString("appDeliveryLabel");
        s.putString("appDeliveryItem", "");
        s.putString("appDeliveryLabel", "");
        if (!(player.level() instanceof ServerLevel srv)) return;

        ItemStack[] drops = switch (key) {
            case "shawarma" -> new ItemStack[]{new ItemStack(DFcraft.SHAWARMA.get(), 1)};
            case "banana" -> new ItemStack[]{new ItemStack(DFcraft.BANANA.get(), 1)};
            case "healthy" -> new ItemStack[]{new ItemStack(Items.APPLE, 3), new ItemStack(Items.COOKED_SALMON, 2)};
            case "energy" -> new ItemStack[]{new ItemStack(DFcraft.ENERGY_DRINK.get(), 2)};
            case "powerbank" -> new ItemStack[]{new ItemStack(DFcraft.POWERBANK.get(), 1)};
            case "vodka" -> new ItemStack[]{new ItemStack(DFcraft.VODKA_HUSKY.get(), 1)};
            default -> new ItemStack[0];
        };
        if (drops.length == 0) return;

        BlockPos dropPos = MomoTaxiService.findSafeSurface(srv, player.getBlockX(), player.getBlockZ(), 3);
        double dx = dropPos != null ? dropPos.getX() + 0.5 : player.getX();
        double dy = dropPos != null ? dropPos.getY() + 0.35 : player.getY() + 0.5;
        double dz = dropPos != null ? dropPos.getZ() + 0.5 : player.getZ();

        for (ItemStack st : drops) {
            ItemEntity crate = new ItemEntity(srv, dx, dy, dz, st);
            crate.setGlowingTag(true);
            crate.setPickUpDelay(0);
            srv.addFreshEntity(crate);
        }
        srv.sendParticles(ParticleTypes.FIREWORK, dx, dy + 0.4, dz, 20, 0.35, 0.35, 0.35, 0.08);
        srv.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8f, 1.3f);
        player.sendSystemMessage(Component.literal("📦 Курьер Момо-доставки сбросил посылку рядом с вами: " + label + "!")
            .withStyle(ChatFormatting.GOLD));
    }

    private static int resolvePush(ServerPlayer player, CompoundTag s, int choice) {
        int id = s.getInt("pushNotifId");
        if (id <= 0) {
            DFcraft.message(player, "Нет активных уведомлений.");
            return 0;
        }
        int idx = id - 1;
        String sender = s.getString("pushSender");
        clearPush(s);

        if (choice == 1) { // Reply
            YouthSystems.addHypeCoins(player, 20);
            DFcraft.grantPhoneDopamine(player, "push_reply", 5);
            if (idx == 0 && player.level() instanceof ServerLevel srv) {
                for (KarinaEntity k : srv.getEntitiesOfClass(KarinaEntity.class, player.getBoundingBox().inflate(48.0))) {
                    k.respondToProteinSignal(player);
                }
            } else if (idx == 2 && player.level() instanceof ServerLevel srv) {
                // Momo gift drop
                ItemEntity gift = new ItemEntity(srv, player.getX(), player.getY() + 0.5, player.getZ(), new ItemStack(Items.MELON_SLICE, 2));
                srv.addFreshEntity(gift);
            }
            DFcraft.message(player, "💬 Вы ответили (" + sender + "): +20 HC, +дофамин!");
        } else if (choice == 2) { // Ignore
            s.putInt("dopamine", Math.max(0, s.getInt("dopamine") - 3));
            if (idx == 1) {
                s.putInt("mamoNextVisitSeconds", Math.max(5, s.getInt("mamoNextVisitSeconds") - 30));
            }
            DFcraft.message(player, "🔕 Вы проигнорировали " + sender + " (−3 дофамина).");
        } else { // Block
            s.putInt("pushBlockedMask", s.getInt("pushBlockedMask") | (1 << idx));
            s.putInt("addiction", Math.max(0, s.getInt("addiction") - 5));
            if (idx == 0 && player.level() instanceof ServerLevel srv) {
                for (KarinaEntity k : srv.getEntitiesOfClass(KarinaEntity.class, player.getBoundingBox().inflate(32.0))) {
                    k.setFollowTarget(null);
                }
            }
            DFcraft.message(player, "🚫 Контакт «" + sender + "» заблокирован (−5% зависимости).");
        }
        return 1;
    }
}
