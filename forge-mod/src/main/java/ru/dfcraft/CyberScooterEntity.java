package ru.dfcraft;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.Vec3;

/** Rideable neon electric drift scooter with WASD control, Sprint Turbo Boost, and Shift-RMB fold-up. */
public final class CyberScooterEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> TURBO = SynchedEntityData.defineId(
        CyberScooterEntity.class, EntityDataSerializers.INT);
    /** Сервер ставит true, пока водитель жмёт спринт-буст; клиенты берут отсюда позу гонщика. */
    private static final EntityDataAccessor<Boolean> BOOSTING = SynchedEntityData.defineId(
        CyberScooterEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int MAX_TURBO = 100;

    /** На сколько блоков опускается гонщик относительно деки: обычная стойка / стойка буста. */
    public static final float RIDER_SINK = 0.044F;
    public static final float RIDER_SINK_BOOST = 0.094F;
    /** Высота верха деки над землёй (5 px). */
    public static final float DECK_TOP = 5.0F / 16.0F;

    // ---- состояние для анимаций (считается на обеих сторонах, используется клиентским рендером) ----
    private float animPrevYaw;
    private float steer, steerO;          // -1..1, >0 = поворот вправо
    private float speedSm;                // сглаженная скорость, блоков/тик
    private float boostAmt, boostAmtO;    // 0..1
    private float airAmt, airAmtO;        // 0..1
    private int airTicks;

    public CyberScooterEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCustomName(Component.translatable("entity.dfcraft.cyber_scooter"));
    }

    @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) { return false; }
    @Override public boolean requiresCustomPersistence() { return true; }
    @Override public void checkDespawn() { }
    @Override public boolean isPickable() { return !this.isRemoved(); }
    @Override public boolean canBeCollidedWith() { return true; }
    @Override public boolean canBeLeashed() { return false; }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 20.0)
            .add(Attributes.MOVEMENT_SPEED, 0.42)
            .add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override protected void registerGoals() { }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TURBO, MAX_TURBO);
        builder.define(BOOSTING, false);
    }

    public int getTurbo() { return entityData.get(TURBO); }
    public void setTurbo(int value) { entityData.set(TURBO, Math.clamp(value, 0, MAX_TURBO)); }

    public boolean isBoosting() { return entityData.get(BOOSTING); }

    // ---- геттеры анимационного состояния (partial — долька тика для плавности) ----
    public float getSteer(float partial) { return Mth.lerp(partial, steerO, steer); }
    public float getBoostAmount(float partial) { return Mth.lerp(partial, boostAmtO, boostAmt); }
    public float getAirAmount(float partial) { return Mth.lerp(partial, airAmtO, airAmt); }
    public float getSmoothSpeed() { return speedSm; }

    private void updateAnimState() {
        float yaw = getYRot();
        float dYaw = Mth.wrapDegrees(yaw - animPrevYaw);
        animPrevYaw = yaw;
        steerO = steer;
        steer += (Mth.clamp(dYaw * 0.18F, -1.0F, 1.0F) - steer) * 0.3F;

        double dx = getX() - xo, dz = getZ() - zo;
        speedSm += ((float) Math.sqrt(dx * dx + dz * dz) - speedSm) * 0.35F;

        boostAmtO = boostAmt;
        boostAmt += ((isBoosting() ? 1.0F : 0.0F) - boostAmt) * 0.2F;

        airTicks = (onGround() || isInWater()) ? 0 : airTicks + 1;
        airAmtO = airAmt;
        airAmt += ((airTicks > 3 ? 1.0F : 0.0F) - airAmt) * 0.3F;
    }

    /** Riders stand on the deck like on a kick scooter instead of sitting. */
    @Override public boolean shouldRiderSit() { return false; }

    @Override public LivingEntity getControllingPassenger() {
        Entity first = getFirstPassenger();
        return first instanceof Player player ? player : null;
    }

    @Override protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return new Vec3(0.0, 0.34 * scale, 0.0);
    }

    @Override protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        if (!hasPassenger(passenger)) return;
        float rad = this.yBodyRot * Mth.DEG_TO_RAD;
        double fwdX = -Mth.sin(rad);
        double fwdZ = Mth.cos(rad);
        // Стопы на деке; в стойке буста гонщик присаживается ниже (ноги шире, см. ScooterRiderAnimator).
        float sink = Mth.lerp(boostAmt, RIDER_SINK, RIDER_SINK_BOOST);
        callback.accept(passenger, getX() - fwdX * 0.12, getY() + DECK_TOP - sink, getZ() - fwdZ * 0.12);
    }

    /**
     * RMB on a free scooter folds it back into the inventory, Shift+RMB rides it. A scooter with a
     * rider ignores the click (PASS) so nobody can steal it from under the driver.
     */
    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (isVehicle()) return InteractionResult.PASS;
        if (player.isShiftKeyDown()) {
            if (!player.isPassenger()) {
                player.startRiding(this, true);
                return InteractionResult.CONSUME;
            }
            return InteractionResult.PASS;
        }
        ItemStack item = new ItemStack(DFcraft.CYBER_SCOOTER_ITEM.get());
        if (!player.getInventory().add(item)) player.drop(item, false);
        level().playSound(null, blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 1.3f);
        discard();
        return InteractionResult.CONSUME;
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return false;
        if (source.getEntity() instanceof ServerPlayer sp && sp.isShiftKeyDown() && !isVehicle()) {
            ItemStack item = new ItemStack(DFcraft.CYBER_SCOOTER_ITEM.get());
            if (!sp.getInventory().add(item)) sp.drop(item, false);
            discard();
            return true;
        }
        return false;
    }

    // ---- Hover-skiing on water: same trick the Strider uses for lava. ----
    @Override public boolean canStandOnFluid(FluidState fluid) { return fluid.is(FluidTags.WATER); }
    @Override public boolean isPushedByFluid() { return false; }

    @Override public void tick() {
        super.tick();
        updateAnimState();
        if (!level().isClientSide && !isVehicle() && isBoosting()) entityData.set(BOOSTING, false);
        floatOnWater();
        if (getControllingPassenger() instanceof net.minecraft.world.entity.LivingEntity rider) rider.setYBodyRot(getYRot());
        if (level() instanceof ServerLevel server && isVehicle() && onGround()
            && level().getFluidState(blockPosition().below()).is(FluidTags.WATER) && tickCount % 2 == 0) {
            double speed = getDeltaMovement().horizontalDistance();
            if (speed > 0.05) {
                server.sendParticles(ParticleTypes.SPLASH, getX(), getY() + 0.05, getZ(), 4, 0.25, 0.02, 0.25, 0.1);
                server.sendParticles(ParticleTypes.BUBBLE_POP, getX(), getY() + 0.1, getZ(), 2, 0.2, 0.02, 0.2, 0.02);
            }
        }
    }

    private void floatOnWater() {
        if (!isInWater()) return;
        CollisionContext context = CollisionContext.of(this);
        if (context.isAbove(LiquidBlock.STABLE_SHAPE, blockPosition(), true)
            && !level().getFluidState(blockPosition().above()).is(FluidTags.WATER)) {
            setOnGround(true);
        } else {
            setDeltaMovement(getDeltaMovement().scale(0.5).add(0.0, 0.05, 0.0));
        }
    }

    @Override public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override public void travel(Vec3 travelVector) {
        if (isAlive() && getControllingPassenger() instanceof Player driver) {
            setYRot(driver.getYRot());
            yRotO = getYRot();
            setXRot(driver.getXRot() * 0.35F);
            setRot(getYRot(), getXRot());
            yBodyRot = getYRot();
            yHeadRot = getYRot();

            float strafe = driver.xxa * 0.45F;
            float forward = driver.zza;
            if (forward <= 0.0F) forward *= 0.4F;

            boolean boosting = driver.isSprinting() && forward > 0.05F && getTurbo() > 2;
            float speedMult = boosting ? 1.65F : 1.0F;
            if (!level().isClientSide) {
                if (boosting != isBoosting()) entityData.set(BOOSTING, boosting);
                if (boosting) {
                    setTurbo(getTurbo() - 2);
                    if (tickCount % 2 == 0 && level() instanceof ServerLevel server) {
                        server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.15, getZ(), 2, 0.15, 0.05, 0.15, 0.02);
                        server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.2, getZ(), 2, 0.15, 0.05, 0.15, 0.03);
                    }
                    if (driver instanceof ServerPlayer sp && tickCount % 10 == 0) {
                        YouthSystems.boostStreamOnScooter(sp);
                    }
                } else if (tickCount % 2 == 0 && getTurbo() < MAX_TURBO) {
                    setTurbo(getTurbo() + 1);
                }
            }

            setSpeed((float) getAttributeValue(Attributes.MOVEMENT_SPEED) * speedMult);
            super.travel(new Vec3(strafe, travelVector.y, forward));
            return;
        }
        super.travel(travelVector);
    }
}
