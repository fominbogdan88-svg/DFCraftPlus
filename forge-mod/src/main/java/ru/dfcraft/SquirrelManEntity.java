package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.UUID;

/** Hostile "Man in a Squirrel Suit" hallucination mini-boss spawned after drinking Vodka Husky. */
public final class SquirrelManEntity extends Monster {
    private final ServerBossEvent bossBar = new ServerBossEvent(
        Component.translatable("dfcraft.squirrel.name"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_6);

    private UUID targetOwner;
    /** Патч P5: не чаще раза в 3 с показываем «морду» (эффект Древнего стража), чтобы не мигало каждый тик. */
    private int lastScareTick = -1000;

    public SquirrelManEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCustomName(Component.translatable("entity.dfcraft.squirrel_man"));
        setCustomNameVisible(true);
    }

    /** Bosses are never dropped by a difficulty change or by distance; only a player kill ends them. */
    @Override
    public boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 110.0)
            .add(Attributes.ATTACK_DAMAGE, 7.0)
            .add(Attributes.MOVEMENT_SPEED, 0.36)
            .add(Attributes.ARMOR, 3.0)
            .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    public void setHallucinationTarget(UUID uuid) {
        targetOwner = uuid;
        getPersistentData().putUUID(DfKeys.SQUIRREL_OWNER, uuid);
    }

    /** Владелец галлюцинации; после перезагрузки мира читается из сохранённых данных. */
    private UUID owner() {
        if (targetOwner == null && getPersistentData().hasUUID(DfKeys.SQUIRREL_OWNER)) {
            targetOwner = getPersistentData().getUUID(DfKeys.SQUIRREL_OWNER);
        }
        return targetOwner;
    }

    private boolean isOwner(net.minecraft.world.entity.Entity e) {
        UUID id = owner();
        return id != null && e != null && id.equals(e.getUUID());
    }

    /**
     * Патч P5: белку видит ТОЛЬКО тот, кто выпил водку. Для остальных игроков сервер вообще не шлёт сущность
     * (Entity#broadcastToPlayer), поэтому они её не видят, не слышат и не получают урон.
     */
    @Override
    public boolean broadcastToPlayer(ServerPlayer player) {
        return isOwner(player);
    }

    /** Патч P5: «морда» — лицо Древнего стража на весь экран (+звук). Эффекты (усталость и т.п.) НЕ накладываются. */
    private void scare(ServerPlayer victim) {
        if (tickCount - lastScareTick < 60) return;
        lastScareTick = tickCount;
        victim.connection.send(new net.minecraft.network.protocol.game.ClientboundGameEventPacket(
            net.minecraft.network.protocol.game.ClientboundGameEventPacket.GUARDIAN_ELDER_EFFECT, 1.0F));
    }

    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        if (!isOwner(target)) return false; // бьёт только владельца
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof ServerPlayer victim) scare(victim);
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Чужие игроки не могут её ударить (они её не видят, но хитбокс мог бы зацепить).
        if (source.getEntity() instanceof ServerPlayer attacker && !isOwner(attacker)) return false;
        return super.hurt(source, amount);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SquirrelTrickGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.18, true));
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.9));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 20.0F));

        // Патч P5: целью может быть только владелец галлюцинации.
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, e -> isOwner(e)));
    }

    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bossBar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bossBar.removePlayer(p); }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        bossBar.setProgress(Math.clamp(getHealth() / getMaxHealth(), 0f, 1f));
        // Патч P5: галлюцинация живёт, пока жив и онлайн её владелец. Умер/вышел — исчезает. Без владельца — тоже.
        if (level() instanceof ServerLevel own) {
            ServerPlayer ownerPlayer = owner() == null ? null : own.getServer().getPlayerList().getPlayer(owner());
            if (ownerPlayer == null || !ownerPlayer.isAlive() || ownerPlayer.level() != level()) {
                discard();
                return;
            }
            // Первое сближение — сразу «морда».
            if (tickCount % 10 == 0 && distanceToSqr(ownerPlayer) < 14.0 * 14.0) scare(ownerPlayer);
        }
        if (tickCount % 6 == 0 && level() instanceof ServerLevel srv && owner() != null) {
            ServerPlayer ownerPlayer = srv.getServer().getPlayerList().getPlayer(owner());
            if (ownerPlayer != null) {
                // Патч P5: частицы видит только владелец.
                srv.sendParticles(ownerPlayer, ParticleTypes.WITCH, false, getX(), getY() + 1.1, getZ(), 2, 0.3, 0.4, 0.3, 0.02);
            }
        }
        if (tickCount > 20 * 180) { // 3 minute max lifetime if abandoned
            discard();
        }
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (!(level() instanceof ServerLevel srv)) return;
        ServerPlayer ownerOnDeath = owner() == null ? null : srv.getServer().getPlayerList().getPlayer(owner());
        if (ownerOnDeath != null) {
            srv.sendParticles(ownerOnDeath, ParticleTypes.TOTEM_OF_UNDYING, false, getX(), getY() + 1.0, getZ(), 28, 0.4, 0.5, 0.4, 0.12);
        }
        if (cause.getEntity() instanceof ServerPlayer killer && isOwner(killer)) {
            killer.removeEffect(MobEffects.CONFUSION);
            YouthSystems.addHypeCoins(killer, 250);
            ExperienceOrb.award(srv, position(), 200);
            for (ItemStack drop : new ItemStack[]{
                new ItemStack(Items.GOLDEN_CARROT, 4),
                new ItemStack(Items.DIAMOND, 2),
                new ItemStack(DFcraft.POWERBANK.get(), 1)
            }) {
                if (!killer.getInventory().add(drop)) killer.drop(drop, false);
            }
            DFcraft.grantAdvancement(killer, "caught_squirrel");
            killer.sendSystemMessage(Component.translatable("dfcraft.squirrel.defeated")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            PhoneNetwork.sync(killer);
        }
    }

    private static final class AcornBolt extends Snowball {
        private final SquirrelManEntity owner;

        AcornBolt(ServerLevel level, SquirrelManEntity owner) {
            super(level, owner);
            this.owner = owner;
        }

        /** Патч P5: жёлудь видит только владелец галлюцинации. */
        @Override
        public boolean broadcastToPlayer(ServerPlayer player) {
            return owner.isOwner(player);
        }

        @Override
        protected void onHitEntity(EntityHitResult result) {
            if (result.getEntity() instanceof LivingEntity target && target != owner && owner.isOwner(target)) {
                target.hurt(damageSources().mobProjectile(this, owner), 4.0f);
                target.knockback(0.45, owner.getX() - target.getX(), owner.getZ() - target.getZ());
            }
            discard();
        }
    }

    private static final class SquirrelTrickGoal extends Goal {
        private final SquirrelManEntity mob;
        private int cooldown = 45;
        private int cycle;

        SquirrelTrickGoal(SquirrelManEntity mob) {
            this.mob = mob;
            // Раньше тут был Flag.LOOK с приоритетом 1: он навсегда блокировал MeleeAttackGoal (приоритет 2, MOVE+LOOK),
            // поэтому белка не подходила и не била в ближнем бою. Без флагов цели работают параллельно.
            setFlags(EnumSet.noneOf(Flag.class));
        }

        @Override
        public boolean canUse() {
            return mob.getTarget() != null && mob.getTarget().isAlive();
        }

        @Override
        public void tick() {
            LivingEntity target = mob.getTarget();
            if (target == null || !(mob.level() instanceof ServerLevel srv)) return;
            mob.getLookControl().setLookAt(target, 30.0f, 30.0f);
            if (--cooldown > 0) return;
            // Вплотную — просто бьёт в ближнем бою (MeleeAttackGoal); трюки только на дистанции.
            if (mob.distanceToSqr(target) < 2.8 * 2.8) { cooldown = 10; return; }

            boolean lowHp = mob.getHealth() <= mob.getMaxHealth() * 0.5f;
            int mode = cycle++ % (lowHp ? 3 : 2);
            switch (mode) {
                case 0 -> { // Acorn projectile volley
                    Vec3 aim = target.getEyePosition().subtract(mob.getEyePosition()).normalize();
                    for (int i = -1; i <= 1; i++) {
                        AcornBolt bolt = new AcornBolt(srv, mob);
                        bolt.setPos(mob.getX(), mob.getEyeY() - 0.1, mob.getZ());
                        Vec3 dir = aim.yRot(i * 0.16f);
                        bolt.shoot(dir.x, dir.y, dir.z, 1.35f, 2.0f);
                        srv.addFreshEntity(bolt);
                    }
                    if (target instanceof ServerPlayer tp) tp.playNotifySound(SoundEvents.SNOW_GOLEM_SHOOT, SoundSource.HOSTILE, 0.9f, 1.5f);
                    cooldown = 45;
                }
                case 1 -> { // Springy squirrel leap ambush
                    Vec3 leap = target.position().subtract(mob.position()).normalize();
                    mob.setDeltaMovement(leap.x * 0.72, 0.52, leap.z * 0.72);
                    mob.hurtMarked = true;
                    if (target instanceof ServerPlayer tp) tp.playNotifySound(SoundEvents.RABBIT_JUMP, SoundSource.HOSTILE, 1.0f, 0.8f);
                    cooldown = 55;
                }
                case 2 -> { // Hallucination blink behind target
                    Vec3 behind = target.position().subtract(target.getLookAngle().normalize().scale(2.3));
                    BlockPos dest = BlockPos.containing(behind.x, target.getY(), behind.z);
                    if (srv.isEmptyBlock(dest) && srv.isEmptyBlock(dest.above())) {
                        if (target instanceof ServerPlayer tp) srv.sendParticles(tp, ParticleTypes.SMOKE, false, mob.getX(), mob.getY() + 1.0, mob.getZ(), 14, 0.3, 0.4, 0.3, 0.04);
                        mob.teleportTo(dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5);
                        if (target instanceof ServerPlayer tp) tp.playNotifySound(SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.9f, 1.6f);
                    }
                    cooldown = 50;
                }
            }
        }
    }
}
