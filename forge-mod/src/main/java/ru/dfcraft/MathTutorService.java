package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Periodic annoying phone calls from 9 distinct math tutors assigning Profile Math (ЕГЭ) questions. */
public final class MathTutorService {
    /** Идентификатор репетитора в NpcDialogGate. */
    public static final String NPC = "tutor";

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<UUID, String> LAST_SKIP_REASON = new ConcurrentHashMap<>();
    /** Игроки, у которых репик текущего звонка уже появился в мире (чтобы повторять спавн только при неудаче). */
    private static final java.util.Set<UUID> TUTOR_SPAWNED = ConcurrentHashMap.newKeySet();
    private static int callsStarted;
    private static int tutorsSpawned;
    private static int spawnFailures;

    public MathTutorService() { }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent.Post event) {
        if (!(event.player instanceof ServerPlayer player) || player.tickCount % 20 != 0) return;
        CompoundTag s = DFcraft.state(player);
        String reason = skipReason(player);
        if (reason == null) {
            LAST_SKIP_REASON.remove(player.getUUID());
        } else {
            LAST_SKIP_REASON.put(player.getUUID(), reason); // видно в /dfcraft_admin test mathstatus
        }
        if (reason != null) {
            if (s.getBoolean(DfKeys.MATH_CALL_ACTIVE)) {
                logSkip(player, reason);
                s.putBoolean(DfKeys.MATH_CALL_ACTIVE, false);
                s.putInt(DfKeys.MATH_CALL_TIME_LEFT, 0);
            }
            return;
        }
        if (s.getBoolean(DfKeys.FREEDOM) || AbandonedWorld.inside(player) || NazarArena.inside(player)
            || !DFcraft.hasPhone(player) || !PhoneBatteryService.hasPower(player)
            || player.isCreative() || player.isSpectator()) {
            return;
        }

        if (s.getBoolean(DfKeys.MATH_CALL_ACTIVE)) {
            int left = s.getInt(DfKeys.MATH_CALL_TIME_LEFT) - 1;
            s.putInt(DfKeys.MATH_CALL_TIME_LEFT, Math.max(0, left));
            if (left % 5 == 0 && left > 0) {
                PhoneAppsService.playRingtone(player, s, 1.15f);
            }
            if (left <= 0) {
                endCallWithPenalty(player, s, "⏰ Вы не успели ответить репику!");
            } else if (left % 3 == 0 && !TUTOR_SPAWNED.contains(player.getUUID())) {
                // Первый спавн не удался (тесное место, блок рядом) — пробуем ещё раз каждые 3 с.
                spawnTutorNearby(player, s.getInt(DfKeys.MATH_TUTOR_INDEX));
            }
            return;
        }

        int timer = s.getInt(DfKeys.MATH_CALL_COOLDOWN);
        if (timer <= 0) {
            int base = ServerConfig.mathTutorCallIntervalSeconds();
            int nextCooldown = base + player.getRandom().nextInt(60);
            if (s.contains(DfKeys.MATH_CALL_COOLDOWN)) {
                // Патч P2: звонок репика получают ВСЕ подходящие игроки сразу, а не только тот, у кого сработал таймер.
                startGroupCall(player, nextCooldown);
            }
            s.putInt(DfKeys.MATH_CALL_COOLDOWN, nextCooldown);
        } else {
            s.putInt(DfKeys.MATH_CALL_COOLDOWN, timer - 1);
        }
    }

    /**
     * Патч P2: групповой звонок. Раньше у каждого игрока был свой таймер со случайным разбросом, поэтому репик
     * приходил «только одному». Теперь, когда таймер сработал у кого-то, звонок получают все игроки онлайн,
     * которые вообще могут его принять (телефон, заряд, не креатив, не «Свобода», не Серый мир/арена).
     * У каждого — свой репетитор и свой вопрос; таймеры всех участников выравниваются.
     */
    private static void startGroupCall(ServerPlayer trigger, int nextCooldown) {
        var server = trigger.getServer();
        if (server == null) {
            startCall(trigger, trigger.getRandom().nextInt(MathTutorCatalog.tutorCount()));
            return;
        }
        int called = 0;
        for (ServerPlayer other : server.getPlayerList().getPlayers()) {
            String reason = other == trigger ? null : skipReason(other);
            if (reason != null) {
                LOGGER.info("[MathTutor] групповой звонок: {} пропущен, reason={}", other.getGameProfile().getName(), reason);
                continue;
            }
            CompoundTag os = DFcraft.state(other);
            if (os.getBoolean(DfKeys.MATH_CALL_ACTIVE)) continue; // уже разговаривает с репиком
            startCall(other, other.getRandom().nextInt(MathTutorCatalog.tutorCount()));
            os.putInt(DfKeys.MATH_CALL_COOLDOWN, nextCooldown);
            called++;
        }
        LOGGER.info("[MathTutor] групповой звонок: получили {} игрок(ов)", called);
    }

    public static void startCall(ServerPlayer player, int tutorIndex) {
        CompoundTag s = DFcraft.state(player);
        if (s.getBoolean(DfKeys.MATH_CALL_ACTIVE)) return;
        int safeTutor = Math.floorMod(tutorIndex, MathTutorCatalog.tutorCount());
        int questionIdx = player.getRandom().nextInt(MathTutorCatalog.TASKS.length);
        s.putBoolean(DfKeys.MATH_CALL_ACTIVE, true);
        s.putInt(DfKeys.MATH_TUTOR_INDEX, safeTutor);
        s.putInt(DfKeys.MATH_QUESTION_INDEX, questionIdx);
        s.putInt(DfKeys.MATH_CALL_TIME_LEFT, 35);

        // Receiving an annoying tutor call immediately drains a small amount of dopamine
        s.putInt(DfKeys.DOPAMINE, Math.max(0, s.getInt(DfKeys.DOPAMINE) - 3));
        PhoneAppsService.playRingtone(player, s, 1.25f);
        NpcDialogGate.begin(player, NPC);
        NpcDialogGate.say(player, NPC, Component.translatable("dfcraft.auto.zvonit_repik_s_s_3_dofamina_otkr", MathTutorCatalog.tutorName(safeTutor), MathTutorCatalog.catchphrase(safeTutor))
            .withStyle(ChatFormatting.YELLOW), false);

        callsStarted++;
        LOGGER.info("[MathTutor] звонок #{}: player={} tutor={} question={}",
            callsStarted, player.getGameProfile().getName(), safeTutor, questionIdx);
        TUTOR_SPAWNED.remove(player.getUUID());
        spawnTutorNearby(player, safeTutor);
        PhoneNetwork.sync(player);
    }

    private static boolean spawnTutorNearby(ServerPlayer player, int tutorIndex) {
        if (!(player.level() instanceof ServerLevel srv)) return false;
        MathTutorEntity npc = ModEntities.MATH_TUTOR.get().create(srv);
        if (npc == null) {
            spawnFailures++;
            LOGGER.warn("[MathTutor] EntityType.create вернул null (player={})", player.getGameProfile().getName());
            return false;
        }
        npc.configure(tutorIndex, player);
        float yaw = player.getYRot() + 180f;
        BlockPos center = player.blockPosition();
        int[] radii = {3, 2, 4, 5, 6, 1};
        int[] dys = {0, 1, -1, 2, -2, 3, -3};
        // 1) Подходящая клетка вокруг игрока. Каждый кандидат проверяется по реальному хитбоксу репика —
        //    раньше брался первый «standable» и при коллизии спавн молча отменялся.
        for (int r : radii) {
            for (int dy : dys) {
                for (int a = 0; a < 16; a++) {
                    double ang = a * Math.PI * 2.0 / 16.0;
                    BlockPos cand = new BlockPos(
                        center.getX() + (int) Math.round(Math.cos(ang) * r),
                        center.getY() + dy,
                        center.getZ() + (int) Math.round(Math.sin(ang) * r));
                    if (!standable(srv, cand)) continue;
                    npc.moveTo(cand.getX() + 0.5, cand.getY(), cand.getZ() + 0.5, yaw, 0.0f);
                    if (srv.noCollision(npc) && srv.addFreshEntity(npc)) {
                        return spawned(player, npc);
                    }
                }
            }
        }
        // 2) Запасной вариант: вплотную к игроку на его высоте.
        double[][] offsets = {{0.8, 0}, {-0.8, 0}, {0, 0.8}, {0, -0.8}, {1.5, 0}, {-1.5, 0}, {0, 1.5}, {0, -1.5}};
        for (double[] o : offsets) {
            npc.moveTo(player.getX() + o[0], player.getY(), player.getZ() + o[1], yaw, 0.0f);
            if (srv.noCollision(npc) && srv.addFreshEntity(npc)) {
                return spawned(player, npc);
            }
        }
        npc.discard();
        spawnFailures++;
        LOGGER.info("[MathTutor] spawn blocked near {} (player={}), повтор через 3 с", center, player.getGameProfile().getName());
        return false;
    }

    private static boolean spawned(ServerPlayer player, MathTutorEntity npc) {
        TUTOR_SPAWNED.add(player.getUUID());
        tutorsSpawned++;
        LOGGER.info("[MathTutor] entity #{} spawned at {} (player={})",
            tutorsSpawned, npc.blockPosition(), player.getGameProfile().getName());
        return true;
    }

    /** Под ногами есть опора (любой блок с коллизией: полублок, ступенька, забор и т. п.), две клетки над ней свободны. */
    private static boolean standable(ServerLevel srv, BlockPos p) {
        BlockPos below = p.below();
        return !srv.getBlockState(below).getCollisionShape(srv, below).isEmpty()
            && srv.getBlockState(below).getFluidState().isEmpty()
            && srv.getBlockState(p).getCollisionShape(srv, p).isEmpty()
            && srv.getBlockState(p.above()).getCollisionShape(srv, p.above()).isEmpty();
    }

    /** Why the current tick cannot start/continue a call (null = allowed). */
    static String skipReason(ServerPlayer player) {
        CompoundTag s = DFcraft.state(player);
        if (s.getBoolean(DfKeys.FREEDOM)) return "freedom";
        if (AbandonedWorld.inside(player)) return "grey";
        if (NazarArena.inside(player)) return "nazar";
        if (!DFcraft.hasPhone(player)) return "no_phone";
        if (!PhoneBatteryService.hasPower(player)) return "no_power";
        if (player.isCreative()) return "creative";
        if (player.isSpectator()) return "spectator";
        return null;
    }

    private static void logSkip(ServerPlayer player, String reason) {
        LAST_SKIP_REASON.put(player.getUUID(), reason);
        LOGGER.info("[MathTutor] звонок сорван: player={} reason={}",
            player.getGameProfile().getName(), reason);
    }

    /** /dfcraft_admin test mathstatus — one-line service diagnostics. */
    static String diagnostics(ServerPlayer player) {
        CompoundTag s = DFcraft.state(player);
        return "[MathTutor] active=" + s.getBoolean(DfKeys.MATH_CALL_ACTIVE)
            + " left=" + s.getInt(DfKeys.MATH_CALL_TIME_LEFT)
            + " cooldown=" + s.getInt(DfKeys.MATH_CALL_COOLDOWN)
            + " solved=" + s.getInt(DfKeys.MATH_SOLVED_TOTAL)
            + " calls=" + callsStarted
            + " spawned=" + tutorsSpawned
            + " spawnFailures=" + spawnFailures
            + " tutorOut=" + TUTOR_SPAWNED.contains(player.getUUID())
            + " phone=" + DFcraft.hasPhone(player)
            + " battery=" + PhoneBatteryService.battery(player)
            + " intervalS=" + ServerConfig.mathTutorCallIntervalSeconds()
            + " lastSkip=" + LAST_SKIP_REASON.getOrDefault(player.getUUID(), "-");
    }

    public static int handleAction(ServerPlayer player, String action, String text) {
        CompoundTag s = DFcraft.state(player);
        if (!s.getBoolean(DfKeys.MATH_CALL_ACTIVE)) return 0;
        if (action.equals("math_ignore")) {
            endCallWithPenalty(player, s, "📵 Вы сбросили звонок репика!");
            return 1;
        }
        int chosen;
        try {
            chosen = Integer.parseInt(text.strip());
        } catch (NumberFormatException e) {
            return 0;
        }
        MathTutorCatalog.Task task = MathTutorCatalog.task(s.getInt(DfKeys.MATH_QUESTION_INDEX));
        String tutorName = MathTutorCatalog.tutorName(s.getInt(DfKeys.MATH_TUTOR_INDEX));
        s.putBoolean(DfKeys.MATH_CALL_ACTIVE, false);
        s.putInt(DfKeys.MATH_CALL_TIME_LEFT, 0);

        if (chosen == task.correctIndex()) {
            YouthSystems.addHypeCoins(player, 20);
            if (!s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.DI_BARGAIN)) {
                s.putInt(DfKeys.DOPAMINE, Math.min(100, s.getInt(DfKeys.DOPAMINE) + 2));
            }
            int solved = s.getInt(DfKeys.MATH_SOLVED_TOTAL) + 1;
            s.putInt(DfKeys.MATH_SOLVED_TOTAL, solved);
            if (solved >= 3) DFcraft.grantAdvancement(player, "math_survivor");
            player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.4f);
            DFcraft.message(player, "✓ Верно! " + tutorName + " доволен (+20 HC, +2 дофамина).");
            NpcDialogGate.say(player, NPC, Component.translatable("dfcraft.auto.profmat_reshen_s_molodec_20_hc", tutorName)
                .withStyle(ChatFormatting.GREEN), false);
        } else {
            int penalty = ServerConfig.mathTutorDopaminePenalty();
            s.putInt(DfKeys.DOPAMINE, Math.max(0, s.getInt(DfKeys.DOPAMINE) - penalty));
            player.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.7f, 0.9f);
            DFcraft.message(player, "✗ Ошибка! " + tutorName + " разочарован (−" + penalty + " дофамина).");
            NpcDialogGate.say(player, NPC, Component.translatable("dfcraft.auto.s_opyat_mimo_s_takim_podhodom_10", tutorName, penalty).withStyle(ChatFormatting.RED), false);
        }
        return 1;
    }

    private static void endCallWithPenalty(ServerPlayer player, CompoundTag s, String reason) {
        String tutorName = MathTutorCatalog.tutorName(s.getInt(DfKeys.MATH_TUTOR_INDEX));
        s.putBoolean(DfKeys.MATH_CALL_ACTIVE, false);
        s.putInt(DfKeys.MATH_CALL_TIME_LEFT, 0);
        int penalty = ServerConfig.mathTutorDopaminePenalty();
        s.putInt(DfKeys.DOPAMINE, Math.max(0, s.getInt(DfKeys.DOPAMINE) - penalty));
        player.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.6f, 0.8f);
        NpcDialogGate.say(player, NPC, Component.translatable("dfcraft.auto.s_s_zhaluetsya_roditelyam_s_dofa", reason, tutorName, penalty)
            .withStyle(ChatFormatting.RED), false);
        PhoneNetwork.sync(player);
    }
}
