package ru.dfcraft;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Overhauled Momo Taxi extending AbstractCarEntity with water-safe glide autopilot, smooth turning, and flagship 3D model. */
public final class MomoTaxiEntity extends AbstractCarEntity {
    private static final byte DRIVING = 0;
    private static final byte PARKED = 1;
    private static final double MAX_ROUTE_LEG = 64.0;
    private static final int MAX_PATH_RETRIES = 6;
    private static final int PARKED_TICKS = 50;
    private static final EntityDataAccessor<Byte> PHASE = SynchedEntityData.defineId(
        MomoTaxiEntity.class, EntityDataSerializers.BYTE);

    private UUID owner;
    private BlockPos destination = BlockPos.ZERO;
    private BlockPos waypoint = BlockPos.ZERO;
    private int pathRetries;
    private int parkedTicks;
    private int lastLavaNoticeTick = -10_000;
    private double navigationSpeed = 1.45;
    private double lastX, lastZ;
    private int stuckTicks;
    /** Smoothed cruise altitude. Taxi follows the terrain at a fixed clearance and never climbs without bound. */
    private double cruiseY = Double.NaN;
    private static final double CRUISE_CLEARANCE = 7.0;
    private static final double MAX_CLIMB_PER_TICK = 0.45;

    public MomoTaxiEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setCustomName(Component.translatable("entity.dfcraft.momo_taxi"));
        setCustomNameVisible(true);
    }

    @Override public boolean isTaxiVariant() { return true; }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 50.0)
            .add(Attributes.MOVEMENT_SPEED, 0.42)
            .add(Attributes.FOLLOW_RANGE, 256.0)
            .add(Attributes.STEP_HEIGHT, 1.25);
    }

    @Override protected void registerGoals() { }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, DRIVING);
    }

    public void beginTrip(ServerPlayer passenger, BlockPos target) {
        owner = passenger.getUUID();
        destination = target.immutable();
        updateRideSpeed(passenger);
        honkHorn();
        waypoint = destination;
        cruiseY = Double.NaN;
        setNoGravity(true);
        entityData.set(RADIO_TRACK, -1);
    }

    private void updateRideSpeed(ServerPlayer passenger) {
        var state = DFcraft.state(passenger);
        double dopamine = Math.clamp(state.getInt(DfKeys.DOPAMINE), 0, 100) / 100.0;
        double dopamineBoost = 1.0 + 3.0 * dopamine * dopamine;
        double potassiumPenalty = 1.0 - 0.75 * NutritionSystem.lowPotassiumSeverity(
            NutritionSystem.potassiumMg(state));
        double multiplier = dopamineBoost * potassiumPenalty;
        var movement = getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement != null) movement.setBaseValue(0.42 * multiplier);
        navigationSpeed = 1.45;
    }

    public boolean belongsTo(ServerPlayer player) {
        return owner != null && owner.equals(player.getUUID());
    }

    public boolean isDriving() { return entityData.get(PHASE) == DRIVING; }
    public BlockPos destination() { return destination; }
    UUID ownerUUID() { return owner; }
    void abandon() { dismiss(null); }

    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean isPushable() { return false; }

    /** Патч P4: в салоне два места — владелец и один попутчик (см. AbstractCarEntity.positionRider). */
    @Override
    protected boolean canAddPassenger(net.minecraft.world.entity.Entity passenger) {
        return getPassengers().size() < 2;
    }

    /**
     * Патч P4: ПКМ по такси. Владелец садится обратно, а ЛЮБОЙ другой игрок может подсесть на пассажирское место
     * к другу, пока такси в пути. Такси не получает урон и не управляется гостем: едет по маршруту владельца.
     */
    @Override
    protected net.minecraft.world.InteractionResult mobInteract(net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        if (hand != net.minecraft.world.InteractionHand.MAIN_HAND) return net.minecraft.world.InteractionResult.PASS;
        if (level().isClientSide) return net.minecraft.world.InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || !isDriving() || sp.isPassenger() || sp.isSpectator()) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        if (belongsTo(sp)) {
            sp.startRiding(this, true);
            return net.minecraft.world.InteractionResult.CONSUME;
        }
        if (getPassengers().size() >= 2) {
            ChatService.taxiReply(sp, "В такси нет свободных мест.");
            return net.minecraft.world.InteractionResult.CONSUME;
        }
        // Гостю можно сесть, только если владелец уже в машине (иначе «такси» ещё стоит пустым).
        ServerPlayer ownerPlayer = owner == null || !(level() instanceof ServerLevel lv) ? null
            : lv.getServer().getPlayerList().getPlayer(owner);
        if (ownerPlayer == null || ownerPlayer.getVehicle() != this) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        if (sp.startRiding(this, true)) {
            ChatService.taxiReply(sp, "Вы сели в такси к " + ownerPlayer.getGameProfile().getName() + ". Выйти — Shift.");
            ChatService.taxiReply(ownerPlayer, sp.getGameProfile().getName() + " подсел к вам в такси.");
            return net.minecraft.world.InteractionResult.CONSUME;
        }
        return net.minecraft.world.InteractionResult.PASS;
    }

    /** Патч P4: высадить всех, кроме владельца, в точке посадки (или на текущем месте с медленным падением). */
    private void ejectGuests(ServerLevel server, BlockPos landing) {
        for (net.minecraft.world.entity.Entity rider : new java.util.ArrayList<>(getPassengers())) {
            if (!(rider instanceof ServerPlayer guest) || (owner != null && owner.equals(guest.getUUID()))) continue;
            guest.stopRiding();
            if (landing != null) {
                guest.teleportTo(server, landing.getX() + 1.5, landing.getY(), landing.getZ() + 0.5,
                    java.util.Set.of(), guest.getYRot(), guest.getXRot());
            }
            guest.resetFallDistance();
            guest.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, true, false, false));
        }
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;

        double moved = Math.hypot(getX() - lastX, getZ() - lastZ);
        lastX = getX();
        lastZ = getZ();
        entityData.set(CAR_SPEED, (float) moved);
        entityData.set(BRAKING, entityData.get(PHASE) == PARKED);
        entityData.set(TURN_SIGNAL, entityData.get(PHASE) == PARKED ? 2 : 0);

        if (isDriving()) {
            if (tickCount % 4 == 0 && level() instanceof ServerLevel server) {
                float rad = this.yBodyRot * Mth.DEG_TO_RAD;
                double fwdX = -Mth.sin(rad);
                double fwdZ = Mth.cos(rad);
                double rightX = -Mth.cos(rad);
                double rightZ = -Mth.sin(rad);
                double ex = getX() - fwdX * 1.85;
                double ez = getZ() - fwdZ * 1.85;
                server.sendParticles(ParticleTypes.SMOKE, ex + rightX * 0.55, getY() + 0.35, ez + rightZ * 0.55, 1, 0.05, 0.05, 0.05, 0.01);
                server.sendParticles(ParticleTypes.END_ROD, ex - rightX * 0.55, getY() + 0.35, ez - rightZ * 0.55, 1, 0.04, 0.04, 0.04, 0.01);
            }
            tickDriving();
        } else if (entityData.get(PHASE) == PARKED) {
            tickParked();
        }
    }

    private void tickDriving() {
        if (!(level() instanceof ServerLevel server)) return;
        ServerPlayer passenger = owner == null ? null : server.getServer().getPlayerList().getPlayer(owner);
        if (passenger == null || !passenger.isAlive() || passenger.level() != level()) {
            dismiss("Момо такси исчезло: пассажир вышел из игры или сменил измерение.");
            return;
        }
        if (passenger.getVehicle() != this) {
            dismiss("Поездка прервана: пассажир покинул такси.");
            return;
        }
        if (tickCount % 20 == 0) {
            // Патч P4: попутчик в воздухе — подстраховка медленным падением, если он выйдет по Shift.
            for (net.minecraft.world.entity.Entity rider : getPassengers()) {
                if (rider instanceof ServerPlayer guest && !guest.getUUID().equals(owner)) {
                    guest.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, true, false, false));
                }
            }
        }
        double dx = destination.getX() + 0.5 - getX();
        double dz = destination.getZ() + 0.5 - getZ();
        double horizontal = Math.hypot(dx, dz);
        if (horizontal <= 2.5) {
            arrive(passenger);
            return;
        }

        setNoGravity(true);
        fallDistance = 0.0F;
        Vec3 dir = new Vec3(dx / horizontal, 0.0, dz / horizontal);
        float desiredYaw = (float) (Math.atan2(-dir.x, dir.z) * Mth.RAD_TO_DEG);
        setYRot(desiredYaw);
        yRotO = desiredYaw;
        yBodyRot = desiredYaw;
        yHeadRot = desiredYaw;

        // Скорость полёта. Базовая формула та же (допамин/калий), но умноженная на
        // ServerConfig.taxiFlightSpeedMultiplier: по умолчанию 1,9x — такси больше не «ползёт».
        double boost = Math.clamp(ServerConfig.taxiFlightSpeedMultiplier(), 1.0, 4.0);
        double maxClimb = MAX_CLIMB_PER_TICK * Math.min(boost, 2.0);
        double speed = Math.clamp(getAttributeValue(Attributes.MOVEMENT_SPEED) * 1.1 * boost,
            0.25 * boost, 1.6 * boost);
        // Тормозим только на подлёте к цели, иначе ускорение съедалось бы этим min().
        speed = Math.min(speed, Math.max(0.35 * boost, horizontal * 0.25 * boost));

        // Vertical: terrain-following cruise. Looks ahead so the taxi clears hills, then descends near the target.
        double ahead = Math.min(horizontal, 16.0 + speed * 10.0);
        double groundHere = surfaceY(server, getX(), getZ());
        double groundAhead = surfaceY(server, getX() + dir.x * ahead, getZ() + dir.z * ahead);
        double groundMax = Math.max(groundHere, groundAhead);
        double target;
        if (horizontal < 28.0) {
            double destGround = surfaceY(server, destination.getX() + 0.5, destination.getZ() + 0.5);
            double approach = Math.max(groundHere, destGround);
            target = approach + 2.5 + (CRUISE_CLEARANCE - 2.5) * (horizontal / 28.0);
        } else {
            target = groundMax + CRUISE_CLEARANCE;
        }
        // Never leave the dimension's real build range: no flying into space or into the Nether roof.
        double ceiling = server.dimensionType().hasCeiling()
            ? server.getMinBuildHeight() + server.dimensionType().logicalHeight() - 6.0
            : server.getMaxBuildHeight() - 12.0;
        target = Math.clamp(target, server.getMinBuildHeight() + 4.0, ceiling);
        if (Double.isNaN(cruiseY)) cruiseY = getY();
        double diff = target - cruiseY;
        // Вертикаль ускоряем вместе с горизонталью, иначе такси «клюёт» и цепляет рельеф на разгоне.
        cruiseY += Math.clamp(diff, -0.35 * Math.min(boost, 2.0), maxClimb);
        double vy = Math.clamp(cruiseY - getY(), -0.5 * Math.min(boost, 2.0), maxClimb);

        Vec3 motion = new Vec3(dir.x * speed, vy, dir.z * speed);
        setDeltaMovement(motion);
        if (horizontalCollision) cruiseY = Math.min(cruiseY + 1.0, ceiling);
        hurtMarked = true;
    }

    private static double surfaceY(ServerLevel server, double x, double z) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        server.getChunk(bx >> 4, bz >> 4);
        double y = server.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
        // Water/lava surfaces count as ground level, so the taxi flies above lakes instead of diving into them.
        return Math.max(y, server.getSeaLevel() > 0 && !server.dimensionType().hasCeiling() ? server.getSeaLevel() - 1.0 : y);
    }

    private boolean selectNextWaypoint(ServerLevel server) {
        double finalX = destination.getX() + 0.5;
        double finalZ = destination.getZ() + 0.5;
        double dx = finalX - getX();
        double dz = finalZ - getZ();
        double distance = Math.hypot(dx, dz);
        if (distance <= MAX_ROUTE_LEG) {
            waypoint = destination;
        } else {
            BlockPos selected = null;
            for (double leg = MAX_ROUTE_LEG - 8.0; leg >= 8.0; leg -= 8.0) {
                double ratio = leg / distance;
                int x = Mth.floor(getX() + dx * ratio);
                int z = Mth.floor(getZ() + dz * ratio);
                BlockPos candidate = MomoTaxiService.findSafeSurface(server, x, z, 4);
                if (candidate == null) continue;
                double fromTaxi = Math.hypot(candidate.getX() + 0.5 - getX(), candidate.getZ() + 0.5 - getZ());
                if (fromTaxi > 6.0) { selected = candidate; break; }
            }
            waypoint = selected == null ? destination : selected;
        }
        pathRetries = 0;
        return navigateToWaypoint();
    }

    private boolean navigateToWaypoint() {
        return getNavigation().moveTo(waypoint.getX() + 0.5, waypoint.getY(), waypoint.getZ() + 0.5, navigationSpeed);
    }

    private boolean atWaypoint() {
        double dx = getX() - (waypoint.getX() + 0.5);
        double dz = getZ() - (waypoint.getZ() + 0.5);
        return dx * dx + dz * dz <= 5.5 && Math.abs(getY() - waypoint.getY()) <= 3.5;
    }

    private void arrive(ServerPlayer passenger) {
        if (!(level() instanceof ServerLevel server)) return;
        BlockPos landing = MomoTaxiService.findNonLavaLanding(server, destination.getX(), destination.getZ(), 4);
        if (landing == null)
            landing = MomoTaxiService.findNonLavaLanding(server, getBlockX(), getBlockZ(), 8);
        if (landing == null) {
            notifyLavaBlocked(passenger);
            return;
        }
        getNavigation().stop();
        honkHorn();
        ejectGuests(server, landing);
        passenger.stopRiding();
        passenger.teleportTo(server, landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5,
            java.util.Set.of(), passenger.getYRot(), passenger.getXRot());
        passenger.resetFallDistance();
        passenger.sendSystemMessage(Component.translatable("dfcraft.auto.momo_taksi_besplatno_dostavilo_v", landing.getX(), landing.getZ()));
        ChatService.taxiReply(passenger, "Доставили бесплатно к X=" + landing.getX() + ", Z=" + landing.getZ() + ".");
        MomoTaxiService.forget(this);
        entityData.set(PHASE, PARKED);
        setNoGravity(false);
        parkedTicks = 0;
    }

    private void failTrip(ServerPlayer passenger, String reason) {
        if (!(level() instanceof ServerLevel server)) return;
        BlockPos landing = MomoTaxiService.findNonLavaLanding(server, getBlockX(), getBlockZ(), 8);
        if (landing == null) {
            notifyLavaBlocked(passenger);
            return;
        }
        getNavigation().stop();
        ejectGuests(server, landing);
        passenger.stopRiding();
        passenger.teleportTo(server, landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5,
            java.util.Set.of(), passenger.getYRot(), passenger.getXRot());
        passenger.resetFallDistance();
        passenger.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, true, false, false));
        ChatService.taxiReply(passenger, reason);
        dismiss(null);
    }

    private void notifyLavaBlocked(ServerPlayer passenger) {
        if (tickCount - lastLavaNoticeTick < 40) return;
        lastLavaNoticeTick = tickCount;
        ChatService.taxiReply(passenger,
            "Вокруг точки высадки лава. Момо не высадит вас туда и продолжит искать место без лавы.");
    }

    private void tickParked() {
        if (++parkedTicks >= PARKED_TICKS) dismiss(null);
    }

    public void cancelRide(ServerPlayer passenger) {
        if (!isDriving() || !belongsTo(passenger) || !(level() instanceof ServerLevel server)) return;
        BlockPos exit = MomoTaxiService.findNonLavaLanding(server, getBlockX(), getBlockZ(), 8);
        if (exit == null) {
            notifyLavaBlocked(passenger);
            return;
        }
        Vec3 momentum = getDeltaMovement();
        Vec3 forward = new Vec3(-Mth.sin(getYRot() * Mth.DEG_TO_RAD), 0.0,
            Mth.cos(getYRot() * Mth.DEG_TO_RAD));
        Vec3 horizontal = new Vec3(momentum.x, 0.0, momentum.z);
        if (horizontal.lengthSqr() < 0.01) horizontal = forward.scale(0.28);
        else horizontal = horizontal.normalize().scale(0.32);
        ejectGuests(server, exit);
        passenger.stopRiding();
        passenger.teleportTo(server, exit.getX() + 0.5, exit.getY(), exit.getZ() + 0.5,
            java.util.Set.of(), passenger.getYRot(), passenger.getXRot());
        passenger.setDeltaMovement(horizontal.add(0.0, 0.18, 0.0));
        passenger.hurtMarked = true;
        passenger.resetFallDistance();
        passenger.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, true, false, false));
        ChatService.taxiReply(passenger, "Поездка отменена. Момо такси исчезло с облаком.");
        MomoTaxiService.forget(this);
        dismiss(null);
    }

    private void dismiss(String notice) {
        if (isRemoved()) return;
        getNavigation().stop();
        if (notice != null && owner != null && level() instanceof ServerLevel server) {
            ServerPlayer passenger = server.getServer().getPlayerList().getPlayer(owner);
            if (passenger != null) ChatService.taxiReply(passenger, notice);
        }
        if (level() instanceof ServerLevel server) {
            ejectGuests(server, null); // Патч P4: попутчик не должен исчезнуть вместе с такси — слезает на месте (медленное падение)
            server.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.5, getZ(), 14, 0.3, 0.25, 0.3, 0.02);
            server.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.6, getZ(), 6, 0.25, 0.35, 0.25, 0.015);
        }
        MomoTaxiService.forget(this);
        discard();
    }
}
