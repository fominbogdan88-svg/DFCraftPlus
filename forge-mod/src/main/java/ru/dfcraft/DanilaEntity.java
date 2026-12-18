package ru.dfcraft;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class DanilaEntity extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> DATA_BREWING = SynchedEntityData.defineId(DanilaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_LIFE = SynchedEntityData.defineId(DanilaEntity.class, EntityDataSerializers.INT);
    private static final int LIFETIME_TICKS = 15 * 60 * 20;

    private Vec3 lastPos = Vec3.ZERO;
    private int stuckTicks;
    /** -1 = stays; >= 0 = ticks left until Danila waves goodbye and vanishes (server only). */
    private int leaveTicks = -1;

    public DanilaEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.noPhysics = true;
    }

    public static AttributeSupplier.Builder attributes() {
        // ВЫЛЕТ ПРИ ВЫЗОВЕ ДАНИЛА: раньше тут был пустой AttributeSupplier.builder() без FOLLOW_RANGE.
        // PathfinderMob при создании навигации читает generic.follow_range и падает с
        // IllegalArgumentException("Can't find attribute minecraft:generic.follow_range").
        // Mob.createMobAttributes() добавляет follow_range и остальные базовые атрибуты мобов.
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BREWING, false);
        builder.define(DATA_LIFE, 0);
    }

    @Override
    protected void registerGoals() {
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return;
        }
        int life = getLife();
        setLife(life + 1);
        if (life > LIFETIME_TICKS) {
            discard();
            return;
        }
        if (leaveTicks > 0) {
            leaveTicks--;
        } else if (leaveTicks == 0) {
            vanishSoftly();
            return;
        }
        Entity vehicle = getVehicle();
        if (vehicle == null) {
            return;
        }
        for (Entity passenger : getPassengers()) {
            if (passenger instanceof Player) {
                ((ServerLevel) level()).sendParticles(ParticleTypes.FIREWORK, getX(), getY() + 2.0, getZ(), 2, 0.3, 0.2, 0.3, 0.02);
                return;
            }
        }
        int stuck = Math.max(0, stuckTicks - 1);
        Vec3 pos = position();
        if (lastPos.distanceToSqr(pos) < 1e-4) {
            stuck++;
        } else {
            stuck = 0;
        }
        stuckTicks = stuck;
        if (stuck > 100) {
            float yaw = getYRot();
            Vec3 dir = Vec3.directionFromRotation(0.0F, yaw).normalize();
            double tx = getX() + dir.x * 3.0;
            double tz = getZ() + dir.z * 3.0;
            if (vehicle instanceof Boat boat) {
                boat.setPos(tx, vehicle.getY(), tz);
                vehicle.setYRot(yaw);
                vehicle.setYBodyRot(yaw);
                vehicle.setYHeadRot(yaw);
            } else {
                vehicle.teleportTo(tx, vehicle.getY(), tz);
            }
            vehicle.setDeltaMovement(0.0, vehicle.getDeltaMovement().y, 0.0);
            stuckTicks = 0;
        }
        lastPos = position();
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        // Only the main hand talks to Danila. Without this the off-hand packet re-ran the trade and
        // spammed "your pod is still active" right after a successful deal.
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (level().isClientSide()) {
            return InteractionResult.SUCCESS; // swallow the click on the client, the server decides
        }
        if (player instanceof ServerPlayer sp) {
            DanilaService.talk((ServerLevel) level(), sp, this, position());
        }
        return InteractionResult.CONSUME;
    }

    /** Danila says goodbye: after {@code ticks} he disappears in a friendly puff of smoke. */
    public void startLeaving(int ticks) {
        if (leaveTicks < 0) {
            leaveTicks = Math.max(1, ticks);
        }
    }

    public boolean isLeaving() {
        return leaveTicks >= 0;
    }

    private void vanishSoftly() {
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1.0, getZ(), 18, 0.35, 0.6, 0.35, 0.02);
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 1.6, getZ(), 6, 0.4, 0.4, 0.4, 0.0);
            server.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.6F, 1.5F);
        }
        discard();
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return false;
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public void rideTick() {
        super.rideTick();
        if (level().isClientSide()) {
            return;
        }
        Entity vehicle = getVehicle();
        if (vehicle == null) {
            return;
        }
        setPosRaw(vehicle.getX(), vehicle.getY(), vehicle.getZ());
        if (vehicle instanceof Boat) {
            setYRot(vehicle.getYRot());
            setYBodyRot(vehicle.getYRot());
            setYHeadRot(vehicle.getYRot());
            setDeltaMovement(0.0, vehicle.getDeltaMovement().y, 0.0);
        }
        for (Entity passenger : getPassengers()) {
            if (passenger instanceof Player) {
                passenger.setPosRaw(vehicle.getX(), vehicle.getY(), vehicle.getZ());
                if (vehicle instanceof Boat) {
                    passenger.setYRot(vehicle.getYRot());
                    passenger.setYBodyRot(vehicle.getYRot());
                    passenger.setYHeadRot(vehicle.getYRot());
                }
            }
        }
    }

    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        return super.startRiding(vehicle, force) && !level().isClientSide();
    }

    public void setBrewing(boolean brewing) {
        if (getEntityData().get(DATA_BREWING) != brewing) {
            getEntityData().set(DATA_BREWING, brewing);
        }
    }

    public boolean isBrewing() {
        return getEntityData().get(DATA_BREWING);
    }

    public void setLife(int life) {
        getEntityData().set(DATA_LIFE, life);
    }

    public int getLife() {
        return getEntityData().get(DATA_LIFE);
    }
}
