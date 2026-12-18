package ru.dfcraft;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Shared base for flagship 3D vehicles (SportsCarEntity & MomoTaxiEntity) with persistence, hitbox, lights, steering, suspension & cabin seating. */
public abstract class AbstractCarEntity extends PathfinderMob {
    protected static final EntityDataAccessor<Float> CAR_SPEED = SynchedEntityData.defineId(AbstractCarEntity.class, EntityDataSerializers.FLOAT);
    protected static final EntityDataAccessor<Float> STEER_ANGLE = SynchedEntityData.defineId(AbstractCarEntity.class, EntityDataSerializers.FLOAT);
    protected static final EntityDataAccessor<Float> SUSP_PITCH = SynchedEntityData.defineId(AbstractCarEntity.class, EntityDataSerializers.FLOAT);
    protected static final EntityDataAccessor<Float> SUSP_ROLL = SynchedEntityData.defineId(AbstractCarEntity.class, EntityDataSerializers.FLOAT);
    protected static final EntityDataAccessor<Boolean> HEADLIGHTS = SynchedEntityData.defineId(AbstractCarEntity.class, EntityDataSerializers.BOOLEAN);
    protected static final EntityDataAccessor<Boolean> BRAKING = SynchedEntityData.defineId(AbstractCarEntity.class, EntityDataSerializers.BOOLEAN);
    protected static final EntityDataAccessor<Boolean> DRIFTING = SynchedEntityData.defineId(AbstractCarEntity.class, EntityDataSerializers.BOOLEAN);
    protected static final EntityDataAccessor<Integer> TURN_SIGNAL = SynchedEntityData.defineId(AbstractCarEntity.class, EntityDataSerializers.INT);
    protected static final EntityDataAccessor<Integer> RADIO_TRACK = SynchedEntityData.defineId(AbstractCarEntity.class, EntityDataSerializers.INT);

    public float clientWheelSpin;
    public float clientPrevWheelSpin;
    public float localSpeed;
    public float localSteer;
    public float localPitch;
    public float localRoll;
    protected boolean localActive;
    protected int hornCooldownTicks;

    protected AbstractCarEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CAR_SPEED, 0.0F);
        builder.define(STEER_ANGLE, 0.0F);
        builder.define(SUSP_PITCH, 0.0F);
        builder.define(SUSP_ROLL, 0.0F);
        builder.define(HEADLIGHTS, true);
        builder.define(BRAKING, false);
        builder.define(DRIFTING, false);
        builder.define(TURN_SIGNAL, 0);
        builder.define(RADIO_TRACK, -1);
    }

    @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) { return false; }
    @Override public boolean requiresCustomPersistence() { return true; }
    @Override public void checkDespawn() { }
    @Override public boolean isPickable() { return !this.isRemoved(); }
    @Override public float getPickRadius() { return 0.25F; }
    @Override public boolean canBeCollidedWith() { return true; }
    @Override public boolean canBeLeashed() { return false; }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity entity) {
        return super.getAddEntityPacket(entity);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean(DfKeys.CAR_HEADLIGHTS, headlightsOn());
        tag.putInt(DfKeys.CAR_RADIO_TRACK, radioTrack());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setPersistenceRequired();
        if (tag.contains(DfKeys.CAR_HEADLIGHTS)) entityData.set(HEADLIGHTS, tag.getBoolean(DfKeys.CAR_HEADLIGHTS));
        if (tag.contains(DfKeys.CAR_RADIO_TRACK)) entityData.set(RADIO_TRACK, tag.getInt(DfKeys.CAR_RADIO_TRACK));
    }

    public boolean isTaxiVariant() { return false; }
    public float carSpeed() { return (level().isClientSide && localActive) ? localSpeed : entityData.get(CAR_SPEED); }
    public float steerAngle() { return (level().isClientSide && localActive) ? localSteer : entityData.get(STEER_ANGLE); }
    public float suspensionPitch() { return (level().isClientSide && localActive) ? localPitch : entityData.get(SUSP_PITCH); }
    public float suspensionRoll() { return (level().isClientSide && localActive) ? localRoll : entityData.get(SUSP_ROLL); }
    public boolean headlightsOn() { return entityData.get(HEADLIGHTS); }
    public boolean isBraking() { return entityData.get(BRAKING); }
    public boolean isDrifting() { return entityData.get(DRIFTING); }
    public int turnSignal() { return entityData.get(TURN_SIGNAL); }
    public int radioTrack() { return entityData.get(RADIO_TRACK); }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        return new Vec3(0.0, 0.28 * scale, 0.0);
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        if (!hasPassenger(passenger)) return;
        int seatIdx = getPassengers().indexOf(passenger);
        double side = seatIdx == 0 ? -0.35 : 0.35;
        float rad = this.yBodyRot * Mth.DEG_TO_RAD;
        double fwdX = -Mth.sin(rad);
        double fwdZ = Mth.cos(rad);
        double rightX = -Mth.cos(rad);
        double rightZ = -Mth.sin(rad);
        // Deep interior bucket seat alignment behind steering wheel
        double seatX = getX() + fwdX * 0.04 + rightX * side;
        double seatY = getY() + (isTaxiVariant() ? 0.06 : 0.24);
        double seatZ = getZ() + fwdZ * 0.04 + rightZ * side;
        callback.accept(passenger, seatX, seatY, seatZ);
        passenger.setYBodyRot(this.yBodyRot);
    }

    @Override
    public void tick() {
        super.tick();
        if (hornCooldownTicks > 0) hornCooldownTicks--;
        if (!level().isClientSide) tickRadio();
        if (level().isClientSide) {
            clientPrevWheelSpin = clientWheelSpin;
            clientWheelSpin += carSpeed() * 1.65F;
        }
    }


    // ---- In-car radio: note-block melodies, audible to everyone nearby while there is a passenger. ----
    private static final int[][] RADIO_MELODIES = {
        {12, -1, 15, -1, 19, 15, 12, -1, 10, -1, 14, -1, 17, 14, 10, -1},
        {7, 7, 14, 7, 12, 7, 10, 7, 5, 5, 12, 5, 10, 5, 9, 5},
        {19, 17, 15, 12, 15, 17, 19, 22, 24, 22, 19, 17, 15, 12, 10, 12},
        {0, -1, 0, 12, -1, 0, 7, -1, 3, -1, 3, 15, -1, 3, 10, -1}
    };

    private void tickRadio() {
        int track = radioTrack();
        if (true) return; // radio removed from vehicles
        if (track < 0 || !isVehicle() || tickCount % 4 != 0) return;
        int[] melody = RADIO_MELODIES[Math.floorMod(track, RADIO_MELODIES.length)];
        int note = melody[(tickCount / 4) % melody.length];
        if (note < 0) return;
        float pitch = (float) Math.pow(2.0, (note - 12) / 12.0);
        var sound = track % 2 == 0 ? SoundEvents.NOTE_BLOCK_BIT.value() : SoundEvents.NOTE_BLOCK_PLING.value();
        level().playSound(null, blockPosition(), sound, SoundSource.RECORDS, 0.55f, pitch);
        if ((tickCount / 4) % melody.length % 4 == 0) {
            level().playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.RECORDS, 0.5f, 0.9f);
        }
    }

    public void honkHorn() {
        if (hornCooldownTicks > 0) return;
        hornCooldownTicks = 12;
        level().playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_IRON_XYLOPHONE.value(), SoundSource.NEUTRAL, 1.0f, 0.72f);
        level().playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_IRON_XYLOPHONE.value(), SoundSource.NEUTRAL, 1.0f, 0.90f);
    }

    public static void handleDriverPacket(ServerPlayer player, PhoneNetwork.CarInputPacket msg) {
        Entity target = player.level().getEntity(msg.entityId());
        if (!(target instanceof AbstractCarEntity car) || !car.hasPassenger(player)) return;
        boolean driver = car.getControllingPassenger() == player;
        if (driver) {
            car.entityData.set(DRIFTING, msg.handbrake());
            if (msg.horn()) car.honkHorn();
            if (msg.toggleLights()) {
                car.entityData.set(HEADLIGHTS, !car.headlightsOn());
                player.level().playSound(null, car.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.6f, 1.3f);
            }
        }
        // Any passenger (not only the driver) can tune the radio, so the autopilot Momo Taxi has one too.
        if (false && msg.toggleRadio()) {
            int next = (car.radioTrack() + 2) % 5 - 1; // cycles -1 (off), 0, 1, 2, 3
            car.entityData.set(RADIO_TRACK, next);
            Component radio = next < 0
                ? Component.translatable("dfcraft.auto.radio_off")
                : Component.translatable("dfcraft.auto.radio_station", next + 1);
            player.displayClientMessage(radio, true);
        }
        if (driver && msg.turnSignal() >= -1 && msg.turnSignal() <= 2) {
            car.entityData.set(TURN_SIGNAL, msg.turnSignal());
        }
    }
}
