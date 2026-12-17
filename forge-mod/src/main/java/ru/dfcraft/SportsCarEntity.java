package ru.dfcraft;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Flagship player-drivable sports coupe with realistic acceleration, suspension tilt, handbrake drift, headlights & radio. */
public final class SportsCarEntity extends AbstractCarEntity {
    private static final DustParticleOptions TIRE_SMOKE = new DustParticleOptions(new Vector3f(0.82f, 0.84f, 0.88f), 1.4f);

    private float velocity;
    private float lateralDrift;
    private float prevSpeed;

    public SportsCarEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setCustomName(Component.translatable("entity.dfcraft.sports_car"));
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 60.0)
            .add(Attributes.MOVEMENT_SPEED, 0.45)
            .add(Attributes.STEP_HEIGHT, 1.2);
    }

    @Override protected void registerGoals() { }
    @Override public boolean isPushable() { return false; }
    @Override public boolean causeFallDamage(float dist, float mult, DamageSource src) { return false; }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < 2;
    }

    @Override
    public LivingEntity getControllingPassenger() {
        Entity first = getFirstPassenger();
        return first instanceof Player p ? p : null;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown() && !isVehicle()) {
            ItemStack item = new ItemStack(DFcraft.SPORTS_CAR_ITEM.get());
            if (!player.getInventory().add(item)) player.drop(item, false);
            level().playSound(null, blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.7f, 1.1f);
            discard();
            return InteractionResult.CONSUME;
        }
        if (!player.isPassenger() && canAddPassenger(player)) {
            player.startRiding(this, true);
            if (player instanceof ServerPlayer sp) {
                DFcraft.grantAdvancement(sp, "car_driver");
                sp.displayClientMessage(Component.literal("🚗 WASD: Езда | Space: Дрифт | H: Сигнал | L: Фары | R: Радио"), true);
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return false;
        if (source.getEntity() instanceof ServerPlayer sp && sp.isShiftKeyDown() && !isVehicle()) {
            ItemStack item = new ItemStack(DFcraft.SPORTS_CAR_ITEM.get());
            if (!sp.getInventory().add(item)) sp.drop(item, false);
            discard();
            return true;
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;

        // Subwoofer / in-car radio effects & multiplayer craving pulse
        if (false && radioTrack() >= 0 && isVehicle() && level() instanceof ServerLevel srv) {
            if (tickCount % 12 == 0) {
                srv.sendParticles(ParticleTypes.NOTE, getX(), getY() + 1.5, getZ(), 2, 0.5, 0.2, 0.5, 0.4);
                entityData.set(SUSP_PITCH, (tickCount % 24 == 0 ? 0.03f : -0.02f));
            }
            if (tickCount % 40 == 0) {
                MultiplayerVibeService.pulseCravingAround(srv, position(), getControllingPassenger(), "автомагнитола");
            }
        }
    }

    @Override
    public void travel(Vec3 travelVector) {
        LivingEntity driver = getControllingPassenger();
        if (isAlive() && driver instanceof Player p) {
            float throttle = p.zza;   // W = +1, S = -1
            float steerInput = p.xxa; // A = +1, D = -1
            boolean handbrake = isDrifting();

            float targetSteer = Mth.clamp(-steerInput * 0.42F, -0.42F, 0.42F);
            float currentSteer = Mth.lerp(0.28F, steerAngle(), targetSteer);

            boolean braking = (throttle < -0.05F && velocity > 0.05F) || handbrake;

            if (handbrake) {
                velocity *= 0.965F;
            } else if (throttle > 0.05F) {
                velocity = Mth.clamp(velocity + 0.045F * throttle, -0.35F, 0.96F);
            } else if (throttle < -0.05F) {
                float decel = velocity > 0.05F ? 0.08F : 0.03F;
                velocity = Mth.clamp(velocity + decel * throttle, -0.32F, 0.96F);
            } else {
                velocity *= 0.94F;
                if (Math.abs(velocity) < 0.008F) velocity = 0.0F;
            }

            float speedFactor = Math.min(1.0F, Math.abs(velocity) * 2.4F);
            float turnGain = (handbrake ? 7.2F : 4.8F) * speedFactor * (velocity >= 0 ? 1.0F : -1.0F);
            float yawDelta = -steerInput * turnGain;
            setYRot(getYRot() + yawDelta);
            yRotO = getYRot();
            yBodyRot = getYRot();
            yHeadRot = getYRot();

            if (handbrake && Math.abs(velocity) > 0.22F) {
                lateralDrift = Mth.clamp(lateralDrift + (-steerInput) * 0.07F, -0.38F, 0.38F);
            } else {
                lateralDrift *= 0.82F;
            }

            float accel = velocity - prevSpeed;
            prevSpeed = velocity;
            float pitch = Mth.lerp(0.35F, suspensionPitch(), Mth.clamp(-accel * 1.4F, -0.09F, 0.09F));
            float roll = Mth.lerp(0.35F, suspensionRoll(), Mth.clamp(yawDelta * 0.015F, -0.11F, 0.11F));
            localActive = true;
            localSpeed = velocity;
            localSteer = currentSteer;
            localPitch = pitch;
            localRoll = roll;
            if (!level().isClientSide) {
                entityData.set(STEER_ANGLE, currentSteer);
                entityData.set(BRAKING, braking);
                entityData.set(SUSP_PITCH, pitch);
                entityData.set(SUSP_ROLL, roll);
                entityData.set(CAR_SPEED, velocity);
                entityData.set(TURN_SIGNAL, Math.abs(steerInput) > 0.2F ? (steerInput > 0 ? -1 : 1) : 0);
            }

            float rad = getYRot() * Mth.DEG_TO_RAD;
            double fwdX = -Mth.sin(rad);
            double fwdZ = Mth.cos(rad);
            double rightX = -Mth.cos(rad);
            double rightZ = -Mth.sin(rad);

            double vx = fwdX * velocity + rightX * lateralDrift;
            double vz = fwdZ * velocity + rightZ * lateralDrift;
            double vy = onGround() ? -0.04 : Math.max(-0.8, getDeltaMovement().y - 0.06);
            setDeltaMovement(vx, vy, vz);
            move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());

            if (!level().isClientSide && level() instanceof ServerLevel srv) {
                if (handbrake && Math.abs(velocity) > 0.25F && tickCount % 2 == 0) {
                    double ex = getX() - fwdX * 1.65;
                    double ez = getZ() - fwdZ * 1.65;
                    srv.sendParticles(TIRE_SMOKE, ex + rightX * 0.85, getY() + 0.15, ez + rightZ * 0.85, 2, 0.12, 0.04, 0.12, 0.02);
                    srv.sendParticles(TIRE_SMOKE, ex - rightX * 0.85, getY() + 0.15, ez - rightZ * 0.85, 2, 0.12, 0.04, 0.12, 0.02);
                    if (tickCount % 8 == 0) {
                        srv.sendParticles(ParticleTypes.FLAME, ex - rightX * 0.55, getY() + 0.30, ez - rightZ * 0.55, 2, 0.04, 0.04, 0.04, 0.01);
                        srv.playSound(null, blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.NEUTRAL, 0.35f, 0.65f);
                    }
                } else if (Math.abs(velocity) > 0.45F && tickCount % 5 == 0) {
                    double ex = getX() - fwdX * 1.85;
                    double ez = getZ() - fwdZ * 1.85;
                    srv.sendParticles(ParticleTypes.SMOKE, ex - rightX * 0.55, getY() + 0.28, ez - rightZ * 0.55, 1, 0.04, 0.03, 0.04, 0.01);
                }
            }
            return;
        }

        velocity = 0.0F;
        lateralDrift = 0.0F;
        localActive = false;
        localSpeed = 0.0F;
        if (!level().isClientSide) {
            entityData.set(CAR_SPEED, 0.0F);
            entityData.set(BRAKING, false);
        }
        super.travel(travelVector);
    }
}
