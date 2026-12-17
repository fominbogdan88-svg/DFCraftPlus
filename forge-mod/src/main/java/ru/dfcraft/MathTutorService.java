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
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<UUID, String> LAST_SKIP_REASON = new ConcurrentHashMap<>();
    private static int callsStarted;
    private static int tutorsSpawned;

    public MathTutorService() { }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent.Post event) {
        if (!(event.player instanceof ServerPlayer player) || player.tickCount % 20 != 0) return;
        CompoundTag s = DFcraft.state(player);
        String reason = skipReason(player);
        if (reason != null) {
            if (s.getBoolean("mathCallActive")) {
                logSkip(player, reason);
                s.putBoolean("mathCallActive", false);
                s.putInt("mathCallTimeLeft", 0);
            }
            return;
        }
        if (s.getBoolean("freedom") || GreyWorld.inside(player) || NazarArena.inside(player)
            || !DFcraft.hasPhone(player) || !PhoneBatteryService.hasPower(player)
            || player.isCreative() || player.isSpectator()) {
            return;
        }

        if (s.getBoolean("mathCallActive")) {
            int left = s.getInt("mathCallTimeLeft") - 1;
            s.putInt("mathCallTimeLeft", Math.max(0, left));
            if (left % 5 == 0 && left > 0) {
                PhoneAppsService.playRingtone(player, s, 1.15f);
            }
            if (left <= 0) {
                endCallWithPenalty(player, s, "⏰ Вы не успели ответить репику!");
            }
            return;
        }

        int timer = s.getInt("mathCallCooldown");
        if (timer <= 0) {
            if (s.contains("mathCallCooldown")) {
                startCall(player, player.getRandom().nextInt(MathTutorCatalog.tutorCount()));
            }
            int base = ServerConfig.mathTutorCallIntervalSeconds();
            s.putInt("mathCallCooldown", base + player.getRandom().nextInt(60));
        } else {
            s.putInt("mathCallCooldown", timer - 1);
        }
    }

    public static void startCall(ServerPlayer player, int tutorIndex) {
        CompoundTag s = DFcraft.state(player);
        if (s.getBoolean("mathCallActive")) return;
        int safeTutor = Math.floorMod(tutorIndex, MathTutorCatalog.tutorCount());
        int questionIdx = player.getRandom().nextInt(MathTutorCatalog.TASKS.length);
        s.putBoolean("mathCallActive", true);
        s.putInt("mathTutorIndex", safeTutor);
        s.putInt("mathQuestionIndex", questionIdx);
        s.putInt("mathCallTimeLeft", 35);

        // Receiving an annoying tutor call immediately drains a small amount of dopamine
        s.putInt("dopamine", Math.max(0, s.getInt("dopamine") - 3));
        PhoneAppsService.playRingtone(player, s, 1.25f);
        player.sendSystemMessage(Component.literal("📞 Звонит репик " + MathTutorCatalog.tutorName(safeTutor) +
            ": «" + MathTutorCatalog.catchphrase(safeTutor) + "» (−3 дофамина. Откройте телефон!)")
            .withStyle(ChatFormatting.YELLOW));

        callsStarted++;
        LOGGER.info("[MathTutor] звонок #{}: player={} tutor={} question={}",
            callsStarted, player.getGameProfile().getName(), safeTutor, questionIdx);
        spawnTutorNearby(player, safeTutor);
        PhoneNetwork.sync(player);
    }

    private static void spawnTutorNearby(ServerPlayer player, int tutorIndex) {
        if (!(player.level() instanceof ServerLevel srv)) return;
        BlockPos center = player.blockPosition();
        BlockPos pos = null;
        int[] radii = {3, 2, 4, 5, 6};
        int[] dys = {0, 1, -1, 2, -2, 3, -3};
        outer:
        for (int r : radii) {
            for (int dy : dys) {
                for (int a = 0; a < 16; a++) {
                    double ang = a * Math.PI * 2.0 / 16.0;
                    BlockPos cand = new BlockPos(
                        center.getX() + (int) Math.round(Math.cos(ang) * r),
                        center.getY() + dy,
                        center.getZ() + (int) Math.round(Math.sin(ang) * r));
                    if (standable(srv, cand)) {
                        pos = cand;
                        break outer;
                    }
                }
            }
        }
        MathTutorEntity npc = DFcraft.MATH_TUTOR.get().create(srv);
        if (npc == null) return;
        npc.configure(tutorIndex, player);
        if (pos != null) {
            npc.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot() + 180f, 0.0f);
        } else {
            // Fallback: 0.8 blocks away from the player, any surface.
            npc.moveTo(player.getX() + 0.8, player.getY(), player.getZ(), player.getYRot() + 180f, 0.0f);
        }
        if (!srv.noCollision(npc) || !srv.addFreshEntity(npc)) {
            npc.discard();
            LOGGER.info("[MathTutor] spawn blocked at {} (player={})", npc.blockPosition(), player.getGameProfile().getName());
            return;
        }
        tutorsSpawned++;
        LOGGER.info("[MathTutor] entity #{} spawned at {} (player={})",
            tutorsSpawned, npc.blockPosition(), player.getGameProfile().getName());
    }

    private static boolean standable(ServerLevel srv, BlockPos p) {
        return srv.getBlockState(p.below()).isSolidRender(srv, p.below())
            && srv.getBlockState(p).getCollisionShape(srv, p).isEmpty()
            && srv.getBlockState(p.above()).getCollisionShape(srv, p.above()).isEmpty();
    }

    /** Why the current tick cannot start/continue a call (null = allowed). */
    static String skipReason(ServerPlayer player) {
        CompoundTag s = DFcraft.state(player);
        if (s.getBoolean("freedom")) return "freedom";
        if (GreyWorld.inside(player)) return "grey";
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
        return "[MathTutor] active=" + s.getBoolean("mathCallActive")
            + " left=" + s.getInt("mathCallTimeLeft")
            + " cooldown=" + s.getInt("mathCallCooldown")
            + " solved=" + s.getInt("mathSolvedTotal")
            + " calls=" + callsStarted
            + " spawned=" + tutorsSpawned
            + " lastSkip=" + LAST_SKIP_REASON.getOrDefault(player.getUUID(), "-");
    }

    public static int handleAction(ServerPlayer player, String action, String text) {
        CompoundTag s = DFcraft.state(player);
        if (!s.getBoolean("mathCallActive")) return 0;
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
        MathTutorCatalog.Task task = MathTutorCatalog.task(s.getInt("mathQuestionIndex"));
        String tutorName = MathTutorCatalog.tutorName(s.getInt("mathTutorIndex"));
        s.putBoolean("mathCallActive", false);
        s.putInt("mathCallTimeLeft", 0);

        if (chosen == task.correctIndex()) {
            YouthSystems.addHypeCoins(player, 20);
            if (!s.getBoolean("freedom") && !s.getBoolean("diBargain")) {
                s.putInt("dopamine", Math.min(100, s.getInt("dopamine") + 2));
            }
            int solved = s.getInt("mathSolvedTotal") + 1;
            s.putInt("mathSolvedTotal", solved);
            if (solved >= 3) DFcraft.grantAdvancement(player, "math_survivor");
            player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5f, 1.4f);
            DFcraft.message(player, "✓ Верно! " + tutorName + " доволен (+20 HC, +2 дофамина).");
            player.sendSystemMessage(Component.literal("✓ Профмат решён! " + tutorName + ": «Молодец, +20 HC!»")
                .withStyle(ChatFormatting.GREEN));
        } else {
            int penalty = ServerConfig.mathTutorDopaminePenalty();
            s.putInt("dopamine", Math.max(0, s.getInt("dopamine") - penalty));
            player.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.7f, 0.9f);
            DFcraft.message(player, "✗ Ошибка! " + tutorName + " разочарован (−" + penalty + " дофамина).");
            player.sendSystemMessage(Component.literal("✗ " + tutorName + ": «Опять мимо! С таким подходом 100 баллов не будет! (−" +
                penalty + " дофамина)»").withStyle(ChatFormatting.RED));
        }
        return 1;
    }

    private static void endCallWithPenalty(ServerPlayer player, CompoundTag s, String reason) {
        String tutorName = MathTutorCatalog.tutorName(s.getInt("mathTutorIndex"));
        s.putBoolean("mathCallActive", false);
        s.putInt("mathCallTimeLeft", 0);
        int penalty = ServerConfig.mathTutorDopaminePenalty();
        s.putInt("dopamine", Math.max(0, s.getInt("dopamine") - penalty));
        player.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.6f, 0.8f);
        player.sendSystemMessage(Component.literal(reason + " " + tutorName + " жалуется родителям (−" + penalty + " дофамина).")
            .withStyle(ChatFormatting.RED));
        PhoneNetwork.sync(player);
    }
}
