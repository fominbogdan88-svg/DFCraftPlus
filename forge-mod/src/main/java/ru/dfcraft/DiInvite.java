package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Приглашение Ди при ПОВТОРНОМ падении дофамина.
 *
 * <p>Первое падение работает как раньше (силуэты и принудительный перенос). Начиная со второго
 * падения Ди появляется прямо перед игроком, говорит в чате на непонятном языке (рунический шрифт
 * {@code minecraft:alt}) и зовёт с собой. В чате две кнопки — «Пойти» и «Отказаться». Отказ навсегда
 * убирает Ди из мира этого игрока.
 */
final class DiInvite {
    static final int INVITE_TICKS = 1200;

    private static final String PENDING = "diInvitePendingSec";
    private static final String LEFT = "diLeftForever";
    private static final String WAS_LOW = "diWasLow";
    private static final String CRASHES = "diCrashCount";
    private static final String INVITED_NOW = "diInvitedThisCrash";
    private static final String ENTITY = "diInviteEntity";

    private static final String[] SYLLABLES = {
        "kha", "zul", "vor", "ne", "ish", "ta", "or", "ahn", "ke", "sol", "ith", "mur", "dai", "lu", "ven", "oth",
        "sha", "ruk", "il", "nem", "tor", "ya", "gal", "esh"
    };

    private DiInvite() { }

    static boolean hasLeft(CompoundTag s) { return s.getBoolean(LEFT); }

    /** Игрок получил «Свободу»: Ди больше не приходит, приглашение и ожидание сбрасываются. */
    static void markFreed(CompoundTag s) {
        s.putBoolean(LEFT, true);
        s.putInt(PENDING, 0);
        s.putBoolean(INVITED_NOW, false);
        s.remove(ENTITY);
        s.putInt(DfKeys.DI_GLIMPSE, 0);
        s.putInt(DfKeys.DI_COUNTDOWN, 0);
        s.putInt(DfKeys.DI_APPROACH_STAGE, 0);
    }

    private static String gibberish(ServerPlayer p, int words) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words; i++) {
            if (i > 0) sb.append(' ');
            int parts = 1 + p.getRandom().nextInt(3);
            for (int j = 0; j < parts; j++) {
                sb.append(SYLLABLES[p.getRandom().nextInt(SYLLABLES.length)]);
                if (j < parts - 1 && p.getRandom().nextInt(3) == 0) sb.append('\'');
            }
        }
        return sb.toString();
    }

    private static Component line(ServerPlayer p, int words) {
        MutableComponent speech = Component.literal(gibberish(p, words)).withStyle(style -> style
            .withFont(ResourceLocation.withDefaultNamespace("alt")).withColor(ChatFormatting.GRAY));
        return Component.literal("<Ди> ").withStyle(ChatFormatting.DARK_GRAY).append(speech);
    }

    /**
     * Вызывается раз в секунду, пока игрок вне Серого мира.
     *
     * @return {@code true}, если старая логика Ди (силуэты, принудительный перенос) должна быть пропущена
     */
    static boolean tick(ServerPlayer p, CompoundTag s) {
        if (s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(LEFT)) markFreed(s); // старые сохранения
        if (s.getBoolean(LEFT)) {
            s.putInt(DfKeys.DI_GLIMPSE, 0);
            s.putInt(DfKeys.DI_COUNTDOWN, 0);
            return true;
        }
        if (!s.contains(CRASHES) && (s.getBoolean(DfKeys.FREEDOM) || s.getBoolean(DfKeys.DI_BARGAIN))) {
            // Игрок уже проходил Серый мир до этого обновления: следующее падение — повторное.
            s.putInt(CRASHES, 1);
        }
        boolean low = s.getInt(DfKeys.DOPAMINE) <= 15;
        boolean was = s.getBoolean(WAS_LOW);
        if (low != was) {
            s.putBoolean(WAS_LOW, low);
            if (low) s.putInt(CRASHES, s.getInt(CRASHES) + 1);
            else s.putBoolean(INVITED_NOW, false);
        }
        int pending = s.getInt(PENDING);
        if (pending > 0) {
            s.putInt(PENDING, pending - 1);
            if (pending == 1) expire(p, s);
            return true;
        }
        boolean repeat = s.getInt(CRASHES) >= 2;
        if (!repeat) return false;
        if (low && !s.getBoolean(INVITED_NOW) && !s.getBoolean(DfKeys.GREY_ACTIVE) && invite(p, s)) {
            s.putBoolean(INVITED_NOW, true);
        }
        // При повторных падениях никакого принудительного переноса — только приглашение.
        return true;
    }

    private static boolean invite(ServerPlayer p, CompoundTag s) {
        if (!(p.level() instanceof ServerLevel level)) return false;
        Vec3 look = p.getLookAngle();
        double len = Math.sqrt(look.x * look.x + look.z * look.z);
        double fx = len < 1.0e-4 ? 0.0 : look.x / len;
        double fz = len < 1.0e-4 ? 1.0 : look.z / len;
        for (double dist : new double[]{3.5, 3.0, 4.5, 2.5, 5.5}) {
            int x = (int) Math.floor(p.getX() + fx * dist);
            int z = (int) Math.floor(p.getZ() + fz * dist);
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos pos = new BlockPos(x, (int) Math.floor(p.getY()) + dy, z);
                if (!level.hasChunkAt(pos) || !level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())
                    || !level.getBlockState(pos.below()).blocksMotion()) continue;
                DiEntity di = ModEntities.DI.get().create(level);
                if (di == null) return false;
                di.configureInvite(p);
                float yaw = (float) (Math.atan2(p.getZ() - (z + .5), p.getX() - (x + .5)) * 180.0 / Math.PI) - 90.0f;
                di.moveTo(x + .5, pos.getY(), z + .5, yaw, 0.0f);
                if (!level.noCollision(di)) continue;
                di.setYHeadRot(yaw);
                if (!level.addFreshEntity(di)) continue;
                s.putUUID(ENTITY, di.getUUID());
                DiThunder.strike(level, p, x + .5, pos.getY(), z + .5, true);
                s.putInt(PENDING, INVITE_TICKS / 20);
                level.sendParticles(ParticleTypes.PORTAL, x + .5, pos.getY() + 1.0, z + .5, 40, 0.3, 0.8, 0.3, 0.2);
                p.playNotifySound(SoundEvents.ENDERMAN_STARE, SoundSource.AMBIENT, 0.6f, 0.6f);
                sendInvitation(p);
                return true;
            }
        }
        return false;
    }

    private static void sendInvitation(ServerPlayer p) {
        p.sendSystemMessage(line(p, 5));
        p.sendSystemMessage(line(p, 7));
        Component accept = Component.literal("[ Пойти с Ди ]").withStyle(st -> st
            .withColor(ChatFormatting.GREEN).withBold(true)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/di_invite accept"))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                Component.literal("Ди заберёт вас в Серый мир. Нужно будет решить задания."))));
        Component decline = Component.literal("[ Отказаться ]").withStyle(st -> st
            .withColor(ChatFormatting.RED).withBold(true)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/di_invite decline"))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                Component.literal("Ди уйдёт из этого мира навсегда и больше не вернётся."))));
        p.sendSystemMessage(Component.literal("  ").append(accept).append(Component.literal("   ")).append(decline));
    }

    private static DiEntity inviter(ServerPlayer p, CompoundTag s) {
        if (!s.hasUUID(ENTITY) || !(p.level() instanceof ServerLevel level)) return null;
        UUID id = s.getUUID(ENTITY);
        return level.getEntity(id) instanceof DiEntity di ? di : null;
    }

    private static void vanish(ServerPlayer p, DiEntity di) {
        if (di == null) return;
        if (di.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.PORTAL, di.getX(), di.getY() + 1.0, di.getZ(), 50, 0.3, 0.9, 0.3, 0.25);
        }
        p.playNotifySound(SoundEvents.ENDERMAN_TELEPORT, SoundSource.AMBIENT, 0.6f, 0.5f);
        di.discard();
    }

    private static void expire(ServerPlayer p, CompoundTag s) {
        vanish(p, inviter(p, s));
        s.remove(ENTITY);
        p.sendSystemMessage(Component.literal("Ди растворился, не дождавшись ответа. Он вернётся при следующем падении дофамина.")
            .withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Нажатие кнопки в чате. */
    static int respond(ServerPlayer p, boolean accept) {
        CompoundTag s = DFcraft.state(p);
        if (s.getInt(PENDING) <= 0) {
            p.sendSystemMessage(Component.literal("Ди сейчас никуда не зовёт.").withStyle(ChatFormatting.GRAY));
            return 0;
        }
        DiEntity di = inviter(p, s);
        s.putInt(PENDING, 0);
        s.remove(ENTITY);
        if (accept) {
            p.sendSystemMessage(line(p, 3));
            vanish(p, di);
            GreyWorld.enter(p, s);
            return 1;
        }
        s.putBoolean(LEFT, true);
        s.putInt(DfKeys.DI_GLIMPSE, 0);
        s.putInt(DfKeys.DI_COUNTDOWN, 0);
        s.putInt(DfKeys.DI_APPROACH_STAGE, 0);
        p.sendSystemMessage(line(p, 4));
        vanish(p, di);
        p.sendSystemMessage(Component.literal("Ди покинул этот мир навсегда.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        return 1;
    }
}
