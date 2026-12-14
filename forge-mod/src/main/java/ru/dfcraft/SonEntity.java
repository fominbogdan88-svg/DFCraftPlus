package ru.dfcraft;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** Short-lived child born from the shawarma story interaction: 80% chance to die, 20% chance to survive. */
public final class SonEntity extends PathfinderMob {
    static final String PARENT_KEY = "dfcraftSonParent";
    private static final String EXPIRES_AT_KEY = "dfcraftSonExpiresAt";
    private static final String FATE_ROLLED_KEY = "dfcraftSonFateRolled";
    private static final String SURVIVED_KEY = "dfcraftSonSurvived";
    private static final int LIFETIME_TICKS = 30 * 20;
    private static final float DEATH_CHANCE = 0.80F;

    public SonEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCustomName(Component.translatable("entity.dfcraft.son"));
        setCustomNameVisible(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 6.0)
            .add(Attributes.MOVEMENT_SPEED, 0.22)
            .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override protected void registerGoals() { }

    void setParent(KarinaEntity parent) {
        getPersistentData().putUUID(PARENT_KEY, parent.getUUID());
        getPersistentData().putLong(EXPIRES_AT_KEY, level().getGameTime() + LIFETIME_TICKS);
    }

    UUID parentUUID() {
        CompoundTag data = getPersistentData();
        return data.hasUUID(PARENT_KEY) ? data.getUUID(PARENT_KEY) : null;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;

        CompoundTag data = getPersistentData();
        long expiresAt = data.getLong(EXPIRES_AT_KEY);
        if (expiresAt <= 0L) {
            expiresAt = server.getGameTime() + LIFETIME_TICKS;
            data.putLong(EXPIRES_AT_KEY, expiresAt);
        }

        if (data.getBoolean(SURVIVED_KEY)) {
            if (tickCount % 60 == 0) {
                server.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.85, getZ(), 1, 0.15, 0.15, 0.15, 0.0);
            }
        } else if (!data.getBoolean(FATE_ROLLED_KEY) && server.getGameTime() >= expiresAt) {
            data.putBoolean(FATE_ROLLED_KEY, true);
            if (server.getRandom().nextFloat() < DEATH_CHANCE) {
                server.sendParticles(ParticleTypes.SOUL, getX(), getY() + 0.4, getZ(), 12, 0.25, 0.3, 0.25, 0.02);
                server.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.4, getZ(), 10, 0.2, 0.2, 0.2, 0.02);
                server.playSound(null, blockPosition(), SoundEvents.ALLAY_DEATH, SoundSource.NEUTRAL, 0.9f, 0.85f);
                DamageSource cause = server.damageSources().generic();
                if (hurt(cause, getMaxHealth() + 1.0f)) return;
                FamilyService.sonDied(this);
                discard();
                return;
            } else {
                data.putBoolean(SURVIVED_KEY, true);
                AttributeInstance maxHp = getAttribute(Attributes.MAX_HEALTH);
                if (maxHp != null) maxHp.setBaseValue(16.0);
                setHealth(16.0f);
                setCustomName(Component.translatable("entity.dfcraft.son_survived"));
                server.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, getX(), getY() + 0.6, getZ(), 28, 0.35, 0.45, 0.35, 0.08);
                server.sendParticles(ParticleTypes.HEART, getX(), getY() + 0.9, getZ(), 10, 0.3, 0.3, 0.3, 0.02);
                server.playSound(null, blockPosition(), SoundEvents.TOTEM_USE, SoundSource.NEUTRAL, 0.6f, 1.25f);
                server.playSound(null, blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.NEUTRAL, 0.7f, 1.3f);
                FamilyService.sonSurvived(this);
            }
        }

        UUID parentId = parentUUID();
        Entity parent = parentId == null ? null : server.getEntity(parentId);
        if (parent instanceof KarinaEntity companion && companion.isAlive() && companion.level() == level()) {
            double distance = distanceToSqr(companion);
            if (distance > 9.0) {
                if (tickCount % 10 == 0 || getNavigation().isDone()) getNavigation().moveTo(companion, 0.95);
            } else getNavigation().stop();
        } else {
            ServerPlayer nearest = KarinaService.randomPlayer(server);
            if (nearest != null && nearest.level() == level() && distanceToSqr(nearest) > 12.0) {
                if (tickCount % 15 == 0 || getNavigation().isDone()) getNavigation().moveTo(nearest, 0.9);
            }
        }
    }
}
