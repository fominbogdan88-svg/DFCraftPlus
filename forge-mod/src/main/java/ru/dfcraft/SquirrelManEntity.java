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

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SquirrelTrickGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.18, true));
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.9));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 20.0F));

        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, e -> true));
    }

    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bossBar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bossBar.removePlayer(p); }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        bossBar.setProgress(Math.clamp(getHealth() / getMaxHealth(), 0f, 1f));
        if (tickCount % 6 == 0 && level() instanceof ServerLevel srv) {
            srv.sendParticles(ParticleTypes.WITCH, getX(), getY() + 1.1, getZ(), 2, 0.3, 0.4, 0.3, 0.02);
        }
        if (tickCount > 20 * 180) { // 3 minute max lifetime if abandoned
            discard();
        }
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (!(level() instanceof ServerLevel srv)) return;
        srv.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, getX(), getY() + 1.0, getZ(), 28, 0.4, 0.5, 0.4, 0.12);
        if (cause.getEntity() instanceof ServerPlayer killer) {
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

        @Override
        protected void onHitEntity(EntityHitResult result) {
            if (result.getEntity() instanceof LivingEntity target && target != owner) {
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
                    srv.playSound(null, mob.blockPosition(), SoundEvents.SNOW_GOLEM_SHOOT, SoundSource.HOSTILE, 0.9f, 1.5f);
                    cooldown = 45;
                }
                case 1 -> { // Springy squirrel leap ambush
                    Vec3 leap = target.position().subtract(mob.position()).normalize();
                    mob.setDeltaMovement(leap.x * 0.72, 0.52, leap.z * 0.72);
                    mob.hurtMarked = true;
                    srv.playSound(null, mob.blockPosition(), SoundEvents.RABBIT_JUMP, SoundSource.HOSTILE, 1.0f, 0.8f);
                    cooldown = 55;
                }
                case 2 -> { // Hallucination blink behind target
                    Vec3 behind = target.position().subtract(target.getLookAngle().normalize().scale(2.3));
                    BlockPos dest = BlockPos.containing(behind.x, target.getY(), behind.z);
                    if (srv.isEmptyBlock(dest) && srv.isEmptyBlock(dest.above())) {
                        srv.sendParticles(ParticleTypes.SMOKE, mob.getX(), mob.getY() + 1.0, mob.getZ(), 14, 0.3, 0.4, 0.3, 0.04);
                        mob.teleportTo(dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5);
                        srv.playSound(null, mob.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.9f, 1.6f);
                    }
                    cooldown = 50;
                }
            }
        }
    }
}
