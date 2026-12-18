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
        "Назар, я голодная. Принеси шаурму или банан, пожалуйста.",
        "Сынок, ты слишком долго сидишь в телефоне. Отложи его.",
        "Уже темно. Могу забрать на такси — только напиши.",
        "Пап, у тебя накопились ДК. Купи мне что-нибудь в магазине!"
    };

    private PhoneAppsService() { }

    public static void tickSecond(ServerPlayer player, CompoundTag s) {
        if (AbandonedWorld.inside(player) || NazarArena.inside(player) || !DFcraft.hasPhone(player) || !PhoneBatteryService.hasPower(player)) {
            return;
        }
        // 1. Active delivery countdown
        int deliverySec = s.getInt(DfKeys.APP_DELIVERY_SEC);
        if (deliverySec > 0) {
            deliverySec--;
            s.putInt(DfKeys.APP_DELIVERY_SEC, deliverySec);
            if (deliverySec == 0) {
                completeDelivery(player, s);
            }
        }
        // 2. Scooter summon cooldown
        int scooterCd = s.getInt(DfKeys.APP_SCOOTER_SUMMON_CD);
        if (scooterCd > 0) s.putInt(DfKeys.APP_SCOOTER_SUMMON_CD, scooterCd - 1);

        // 3. Push notifications every ~90-140s
        if (s.getInt(DfKeys.PUSH_NOTIF_ID) == 0) {
            int timer = s.getInt(DfKeys.PUSH_NEXT_TIMER);
            if (timer <= 0) {
                if (s.contains(DfKeys.PUSH_NEXT_TIMER)) {
                    triggerPush(player, s);
                }
                s.putInt(DfKeys.PUSH_NEXT_TIMER, 30 + player.getRandom().nextInt(30)); // проверка повода каждые 30–60 с
            } else {
                s.putInt(DfKeys.PUSH_NEXT_TIMER, timer - 1);
            }
        } else {
            int ttl = s.getInt(DfKeys.PUSH_NOTIF_TTL);
            if (ttl > 0) s.putInt(DfKeys.PUSH_NOTIF_TTL, ttl - 1);
            else clearPush(s);
        }
    }

    private static final String PUSH_LAST_ANY = "pushLastAnyTick";
    /** Минимальная пауза между сообщениями одного и того же контакта, секунд. */
    private static final int[] PUSH_SENDER_COOLDOWN_SEC = {600, 900, 900, 900};
    /** Общая пауза между любыми сообщениями родни, секунд. */
    private static final int PUSH_GLOBAL_COOLDOWN_SEC = 300;

    private static boolean pushCooledDown(CompoundTag s, int idx, long now) {
        long last = s.getLong("pushLast" + idx);
        return last == 0L || now - last >= PUSH_SENDER_COOLDOWN_SEC[idx] * 20L;
    }

    private static boolean karinaIsHungry(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return false;
        for (KarinaEntity k : level.getEntitiesOfClass(KarinaEntity.class, player.getBoundingBox().inflate(96.0))) {
            if (!(k instanceof MomoEntity) && k.isAlive() && k.foodLevel() <= 25) return true;
        }
        return false;
    }

    /** Кому РЕАЛЬНО есть что сказать прямо сейчас; -1 — никому, тогда уведомления не будет. */
    private static int pushReason(ServerPlayer player, CompoundTag s, int blockedMask, long now) {
        java.util.List<Integer> who = new java.util.ArrayList<>();
        // Карина — только когда она действительно голодна.
        if ((blockedMask & 1) == 0 && pushCooledDown(s, 0, now) && karinaIsHungry(player)) who.add(0);
        // Батёк — когда телефон уже затянул (высокая зависимость) и нет активного задания Мамо.
        if ((blockedMask & 2) == 0 && pushCooledDown(s, 1, now) && s.getInt(DfKeys.ADDICTION) >= 45
                && !s.getBoolean(DfKeys.MAMO_TASK_ACTIVE)) who.add(1);
        // Момо — ночью и когда доставка не едет: предлагает такси.
        if ((blockedMask & 4) == 0 && pushCooledDown(s, 2, now) && player.level().isNight()
                && s.getInt(DfKeys.APP_DELIVERY_SEC) <= 0) who.add(2);
        // Сын — когда у отца накопились ДК на покупки.
        if ((blockedMask & 8) == 0 && pushCooledDown(s, 3, now) && s.getBoolean(DfKeys.SON_BORN)
                && s.getInt(DfKeys.HYPE_COINS) >= 100) who.add(3);
        if (who.isEmpty()) return -1;
        return who.get(player.getRandom().nextInt(who.size()));
    }

    private static void triggerPush(ServerPlayer player, CompoundTag s) {
        if (s.getBoolean(DfKeys.MATH_CALL_ACTIVE)) return;
        long now = player.level().getGameTime();
        long lastAny = s.getLong(PUSH_LAST_ANY);
        if (lastAny != 0L && now - lastAny < PUSH_GLOBAL_COOLDOWN_SEC * 20L) return;
        int who = pushReason(player, s, s.getInt(DfKeys.PUSH_BLOCKED_MASK), now);
        if (who < 0) return;

        s.putInt(DfKeys.PUSH_NOTIF_ID, who + 1);
        s.putString(DfKeys.PUSH_SENDER, PUSH_SENDERS[who]);
        s.putString(DfKeys.PUSH_TEXT, PUSH_TEXTS[who]);
        s.putInt(DfKeys.PUSH_NOTIF_TTL, 45);
        s.putLong("pushLast" + who, now);
        s.putLong(PUSH_LAST_ANY, now);
        playRingtone(player, s, 1.35f);
        player.displayClientMessage(Component.translatable("dfcraft.auto.uvedomlenie_ot_s_otkroyte_telefo", PUSH_SENDERS[who]).withStyle(ChatFormatting.AQUA), true);
    }

    public static void playRingtone(ServerPlayer player, CompoundTag s, float pitchBoost) {
        int ring = Math.clamp(s.getInt(DfKeys.PHONE_RINGTONE), 0, RINGTONE_NAMES.length - 1);
        var sound = switch (ring) {
            case 1 -> SoundEvents.NOTE_BLOCK_BASS.value();
            case 2 -> SoundEvents.NOTE_BLOCK_BIT.value();
            case 3 -> SoundEvents.AMETHYST_BLOCK_CHIME;
            default -> SoundEvents.NOTE_BLOCK_PLING.value();
        };
        player.playNotifySound(sound, SoundSource.PLAYERS, 0.55f, pitchBoost);
    }

    private static void clearPush(CompoundTag s) {
        s.putInt(DfKeys.PUSH_NOTIF_ID, 0);
        s.putString(DfKeys.PUSH_SENDER, "");
        s.putString(DfKeys.PUSH_TEXT, "");
        s.putInt(DfKeys.PUSH_NOTIF_TTL, 0);
    }

    public static int handleAction(ServerPlayer player, String action, String text) {
        CompoundTag s = DFcraft.state(player);
        if (!PhoneBatteryService.hasPower(player)) {
            DFcraft.message(player, "Телефон разряжен (0%). Используйте Пауэрбанк или Док-станцию.");
            return 0;
        }
        switch (action) {
            case "clicker_open" -> { return 1; }
            case "clicker_tap" -> { return clickerTap(player, s, text); }
            case "upg_exchange" -> { return PhoneUpgrader.exchange(player, parseInt(text, -1), false); }
            case "upg_exchange_all" -> { return PhoneUpgrader.exchange(player, parseInt(text, -1), true); }
            case "upg_wheel" -> { return PhoneUpgrader.wheel(player, parseInt(text, -1)); }
            case "tg_call_danila" -> { return DanilaService.call(player); }
            case "tg_call_karina" -> { return KarinaService.callTo(player); }
            case "delivery_shawarma" -> { return startDelivery(player, s, "shawarma", "Шаурма (доставка)", 35, 22); }
            case "delivery_banana" -> { return startDelivery(player, s, "banana", "Банан VIP", 60, 25); }
            case "delivery_healthy" -> { return startDelivery(player, s, "healthy", "ЗОЖ-набор (яблоки+лосось)", 25, 20); }
            case "delivery_energy" -> { return startDelivery(player, s, "energy", "HYPER MONSTER x2", 40, 22); }
            case "delivery_powerbank" -> { return startDelivery(player, s, "powerbank", "Пауэрбанк", 80, 26); }
            case "delivery_vodka" -> { return startDelivery(player, s, "vodka", "Водка «Хаски»", 150, 30); }
            case "summon_scooter" -> {
                if (s.getInt(DfKeys.APP_SCOOTER_SUMMON_CD) > 0) {
                    DFcraft.message(player, "Призыв самоката на перезарядке (" + s.getInt(DfKeys.APP_SCOOTER_SUMMON_CD) + " с).");
                    return 0;
                }
                int hc = Math.max(0, s.getInt(DfKeys.HYPE_COINS));
                if (hc < 120) {
                    DFcraft.message(player, "Нужно 120 ДК для вызова Cyber Scooter.");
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
                CyberScooterEntity scooter = ModEntities.CYBER_SCOOTER.get().create(srv);
                if (scooter == null) return 0;
                scooter.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), 0.0f);
                if (!srv.noCollision(scooter) || !srv.addFreshEntity(scooter)) {
                    scooter.discard();
                    DFcraft.message(player, "Самокат не поместился рядом.");
                    return 0;
                }
                s.putInt(DfKeys.HYPE_COINS, hc - 120);
                s.putInt(DfKeys.APP_SCOOTER_SUMMON_CD, 60);
                srv.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 18, 0.4, 0.4, 0.4, 0.1);
                player.startRiding(scooter, true);
                DFcraft.message(player, "🛴 Cyber Scooter вызван и припаркован под вами! (−120 ДК)");
                return 1;
            }
            case "notif_reply" -> { return resolvePush(player, s, 1); }
            case "notif_ignore" -> { return resolvePush(player, s, 2); }
            case "notif_block" -> { return resolvePush(player, s, 3); }
            default -> {
                if (action.startsWith("skin_")) {
                    int idx = parseIndex(action.substring(5), SKIN_NAMES.length);
                    if (idx < 0) return 0;
                    int mask = s.getInt(DfKeys.UNLOCKED_SKINS_MASK) | 1;
                    if ((mask & (1 << idx)) == 0) {
                        int cost = SKIN_COSTS[idx];
                        int hc = Math.max(0, s.getInt(DfKeys.HYPE_COINS));
                        if (hc < cost) {
                            DFcraft.message(player, "Нужно " + cost + " ДК для скина «" + SKIN_NAMES[idx] + "».");
                            return 0;
                        }
                        s.putInt(DfKeys.HYPE_COINS, hc - cost);
                        mask |= (1 << idx);
                        s.putInt(DfKeys.UNLOCKED_SKINS_MASK, mask);
                    }
                    s.putInt(DfKeys.PHONE_SKIN, idx);
                    DFcraft.message(player, "🎨 Установлена тема: " + SKIN_NAMES[idx]);
                    return 1;
                }
                if (action.startsWith("ringtone_")) {
                    int idx = parseIndex(action.substring(9), RINGTONE_NAMES.length);
                    if (idx < 0) return 0;
                    int mask = s.getInt(DfKeys.UNLOCKED_RINGTONES_MASK) | 1;
                    if ((mask & (1 << idx)) == 0) {
                        int cost = RINGTONE_COSTS[idx];
                        int hc = Math.max(0, s.getInt(DfKeys.HYPE_COINS));
                        if (hc < cost) {
                            DFcraft.message(player, "Нужно " + cost + " ДК для рингтона «" + RINGTONE_NAMES[idx] + "».");
                            return 0;
                        }
                        s.putInt(DfKeys.HYPE_COINS, hc - cost);
                        mask |= (1 << idx);
                        s.putInt(DfKeys.UNLOCKED_RINGTONES_MASK, mask);
                    }
                    s.putInt(DfKeys.PHONE_RINGTONE, idx);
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
        if (s.getInt(DfKeys.APP_DELIVERY_SEC) > 0) {
            DFcraft.message(player, "Доставка уже в пути: осталось " + s.getInt(DfKeys.APP_DELIVERY_SEC) + " с.");
            return 0;
        }
        int hc = Math.max(0, s.getInt(DfKeys.HYPE_COINS));
        if (hc < cost) {
            DFcraft.message(player, "Недостаточно ДК для заказа (нужно " + cost + " ДК).");
            return 0;
        }
        s.putInt(DfKeys.HYPE_COINS, hc - cost);
        s.putString(DfKeys.APP_DELIVERY_ITEM, key);
        s.putString(DfKeys.APP_DELIVERY_LABEL, label);
        s.putInt(DfKeys.APP_DELIVERY_SEC, seconds);
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.5f, 1.3f);
        DFcraft.message(player, "📦 Заказ «" + label + "» принят! Доставка через " + seconds + " с.");
        return 1;
    }

    /** 120 BPM rhythm game: PERFECT (<=90 ms) x3, on-beat (<=170 ms) x2, otherwise a miss. */
    /**
     * Beat phase of a tap in ms. The client sends its own phase because the wall clocks of a client and a
     * dedicated server are not synchronised (PERFECT used to be random there). Missing or out-of-range
     * values fall back to the server clock. Abuse is bounded by the tap cooldown and the hourly HC cap.
     */
    static long tapPhase(String text, long now) {
        if (text != null) {
            try {
                long reported = Long.parseLong(text.trim());
                if (reported >= 0L && reported < BEAT_MS) return reported;
            } catch (RuntimeException ignored) {
                // fall through to the server clock
            }
        }
        return Math.floorMod(now, (long) BEAT_MS);
    }

    /**
     * One sliding-hour HC budget shared by every tap game (rhythm game and crypto rig).
     * Returns how many of {@code requested} coins may be paid out right now and books them.
     */
    static int reserveHourlyHc(CompoundTag s, long now, int requested) {
        if (requested <= 0) return 0;
        long windowStart = s.getLong(DfKeys.CLICKER_WINDOW_START_MS);
        int windowCoins = s.getInt(DfKeys.CLICKER_WINDOW_COINS);
        if (windowStart <= 0L || now < windowStart || now - windowStart >= 3_600_000L) {
            windowStart = now;
            windowCoins = 0;
        }
        int granted = Math.max(0, Math.min(requested, ServerConfig.clickerHourlyHcCap() - windowCoins));
        s.putLong(DfKeys.CLICKER_WINDOW_START_MS, windowStart);
        s.putInt(DfKeys.CLICKER_WINDOW_COINS, windowCoins + granted);
        return granted;
    }

    private static int clickerTap(ServerPlayer player, CompoundTag s, String text) {
        long now = System.currentTimeMillis();
        if (s.getLong(DfKeys.CLICKER_READY_AT_MS) > now) {
            return 0;
        }
        s.putLong(DfKeys.CLICKER_READY_AT_MS, now + ServerConfig.clickerCooldownMs());
        // Sliding one-hour window: without it the rhythm game prints HypeCoins faster than any shop price.
        long windowStart = s.getLong(DfKeys.CLICKER_WINDOW_START_MS);
        int windowCoins = s.getInt(DfKeys.CLICKER_WINDOW_COINS);
        if (windowStart <= 0L || now < windowStart || now - windowStart >= 3_600_000L) {
            windowStart = now;
            windowCoins = 0;
        }
        int cap = ServerConfig.clickerHourlyHcCap();
        if (windowCoins >= cap) {
            s.putLong(DfKeys.CLICKER_WINDOW_START_MS, windowStart);
            s.putInt(DfKeys.CLICKER_WINDOW_COINS, windowCoins);
            if (s.getLong(DfKeys.CLICKER_TIRED_AT_MS) == 0L || now - s.getLong(DfKeys.CLICKER_TIRED_AT_MS) > 60_000L) {
                s.putLong(DfKeys.CLICKER_TIRED_AT_MS, now);
                player.displayClientMessage(Component.translatable("dfcraft.clicker.tired", cap), true);
            }
            return 0;
        }
        long phase = tapPhase(text, now);
        long offBeat = Math.min(phase, BEAT_MS - phase);
        String grade;
        int multiplier;
        if (offBeat <= PERFECT_MS) {
            grade = "PERFECT";
            multiplier = 3;
            s.putInt(DfKeys.CLICKER_PERFECTS, s.getInt(DfKeys.CLICKER_PERFECTS) + 1);
        } else if (offBeat <= ON_BEAT_MS) {
            grade = "В РИТМ";
            multiplier = 2;
            s.putInt(DfKeys.CLICKER_GOODS, s.getInt(DfKeys.CLICKER_GOODS) + 1);
        } else {
            grade = "МИМО";
            multiplier = 1;
            s.putInt(DfKeys.CLICKER_MISSES, s.getInt(DfKeys.CLICKER_MISSES) + 1);
        }
        int combo = multiplier > 1 ? Math.min(MAX_COMBO, s.getInt(DfKeys.CLICKER_COMBO) + 1) : 0;
        s.putInt(DfKeys.CLICKER_COMBO, combo);
        s.putInt(DfKeys.CLICKER_MAX_COMBO, Math.max(combo, s.getInt(DfKeys.CLICKER_MAX_COMBO)));
        s.putString(DfKeys.CLICKER_GRADE, grade);
        s.putInt(DfKeys.CLICKER_GRADE_TICKS, 40);
        int coins = Math.min(multiplier + combo / 10, Math.max(0, cap - windowCoins));
        windowCoins += coins;
        s.putLong(DfKeys.CLICKER_WINDOW_START_MS, windowStart);
        s.putInt(DfKeys.CLICKER_WINDOW_COINS, windowCoins);
        if (coins > 0) YouthSystems.addHypeCoins(player, coins);
        String bonus = "";
        if (multiplier == 3 && combo % 5 == 0 && combo > 0 && !s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.DI_BARGAIN)) {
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
        String key = s.getString(DfKeys.APP_DELIVERY_ITEM);
        String label = s.getString(DfKeys.APP_DELIVERY_LABEL);
        s.putString(DfKeys.APP_DELIVERY_ITEM, "");
        s.putString(DfKeys.APP_DELIVERY_LABEL, "");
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
        player.sendSystemMessage(Component.translatable("dfcraft.auto.kurer_momo_dostavki_sbrosil_posy", label)
            .withStyle(ChatFormatting.GOLD));
    }

    private static int resolvePush(ServerPlayer player, CompoundTag s, int choice) {
        int id = s.getInt(DfKeys.PUSH_NOTIF_ID);
        if (id <= 0) {
            DFcraft.message(player, "Нет активных уведомлений.");
            return 0;
        }
        int idx = id - 1;
        String sender = s.getString(DfKeys.PUSH_SENDER);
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
            DFcraft.message(player, "💬 Вы ответили (" + sender + "): +20 ДК, +дофамин!");
        } else if (choice == 2) { // Ignore
            s.putInt(DfKeys.DOPAMINE, Math.max(0, s.getInt(DfKeys.DOPAMINE) - 3));
            if (idx == 1) {
                s.putInt(DfKeys.MAMO_NEXT_VISIT_SECONDS, Math.max(5, s.getInt(DfKeys.MAMO_NEXT_VISIT_SECONDS) - 30));
            }
            DFcraft.message(player, "🔕 Вы проигнорировали " + sender + " (−3 дофамина).");
        } else { // Block
            s.putInt(DfKeys.PUSH_BLOCKED_MASK, s.getInt(DfKeys.PUSH_BLOCKED_MASK) | (1 << idx));
            s.putInt(DfKeys.ADDICTION, Math.max(0, s.getInt(DfKeys.ADDICTION) - 5));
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
