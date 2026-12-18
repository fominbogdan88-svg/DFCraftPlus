package ru.dfcraft;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;

/** A silent, non-hostile apparition which only approaches during the final stage. */
public final class DiEntity extends PathfinderMob {
    private UUID watchedPlayer;
    private boolean approaching;
    private int lifetime = 50;
    private boolean inviting;
    private boolean summoned;

    public DiEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setNoAi(true);
        setSilent(true);
    }

    void configure(ServerPlayer player, int stage) {
        watchedPlayer = player.getUUID();
        approaching = stage >= 2;
        lifetime = stage == 0 ? 100 : stage == 1 ? 80 : 60;
        setNoAi(!approaching);
    }

    /** Di stands right in front of the player and waits for the answer to the chat invitation. */
    void configureInvite(ServerPlayer player) {
        watchedPlayer = player.getUUID();
        approaching = false;
        inviting = true;
        lifetime = DiInvite.INVITE_TICKS + 40;
        setNoAi(true);
        setPersistenceRequired();
    }

    boolean isInviting() { return inviting; }

    /** Ритуальный «гость» (DiSummon): стоит, смотрит на призвавшего, сам не уходит, пока не завершит DiSummon. */
    void configureSummon(ServerPlayer player, int lifetimeTicks) {
        watchedPlayer = player.getUUID();
        approaching = false;
        inviting = false;
        summoned = true;
        lifetime = lifetimeTicks;
        setNoAi(true);
        setPersistenceRequired();
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (summoned && source.getEntity() instanceof ServerPlayer) { DiSummon.banish(getUUID()); return true; }
        if (amount > 0 && source.getEntity() instanceof ServerPlayer player &&
            player.getUUID().equals(watchedPlayer) && AbandonedWorld.inside(player) && AbandonedWorld.strikeDi(player)) {
            discard();
            return true;
        }
        return false;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (tickCount >= lifetime) { discard(); return; }
        if (summoned) {
            if (!DiSummon.isActive(getUUID())) { discard(); return; }       // сирота после рестарта
            ServerPlayer target = watchedPlayer == null ? null : server.getServer().getPlayerList().getPlayer(watchedPlayer);
            if (target != null && target.level() == level()) {
                getLookControl().setLookAt(target, 60.0f, 60.0f);
                setYRot((float) (Math.atan2(target.getZ() - getZ(), target.getX() - getX()) * 180.0 / Math.PI) - 90.0f);
                setYHeadRot(getYRot());
            }
            return;      // никаких «исчезновений при приближении»
        }
        if (inviting) {
            ServerPlayer target = watchedPlayer == null ? null : server.getServer().getPlayerList().getPlayer(watchedPlayer);
            if (target == null || target.level() != level() || !target.isAlive()) { discard(); return; }
            getLookControl().setLookAt(target, 60.0f, 60.0f);
            setYRot((float)(Math.atan2(target.getZ() - getZ(), target.getX() - getX()) * 180.0 / Math.PI) - 90.0f);
            setYHeadRot(getYRot());
            return;
        }
        // Do not push, trap, or damage players: vanish when anyone gets too close.
        if (!level().dimension().equals(AbandonedWorld.DIMENSION)) for (ServerPlayer player : server.players()) {
            if (!player.isSpectator() && player.isAlive() && distanceToSqr(player) < 9.0) {
                player.playNotifySound(SoundEvents.ENDERMAN_TELEPORT, SoundSource.AMBIENT, 0.35f, 0.65f);
                discard();
                return;
            }
        }
        if (!approaching || watchedPlayer == null || tickCount % 10 != 0) return;
        ServerPlayer target = server.getServer().getPlayerList().getPlayer(watchedPlayer);
        if (target == null || target.level() != level() || !target.isAlive() ||
            target.isSpectator() || DFcraft.state(target).getInt(DfKeys.DOPAMINE) > 15) {
            getNavigation().stop();
            return;
        }
        getLookControl().setLookAt(target, 30.0f, 30.0f);
        if (distanceToSqr(target) <= 12.25) getNavigation().stop();
        else getNavigation().moveTo(target, 1.0);
    }
}
