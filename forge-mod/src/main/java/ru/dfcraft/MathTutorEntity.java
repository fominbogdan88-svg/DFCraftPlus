package ru.dfcraft;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.UUID;

/** Annoying math tutor ("Репик") NPC with 9 distinct visual skins that hounds the player during calls. */
public final class MathTutorEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> TUTOR_TYPE = SynchedEntityData.defineId(
        MathTutorEntity.class, EntityDataSerializers.INT);

    private UUID targetPlayer;

    public MathTutorEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setCustomNameVisible(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 20.0)
            .add(Attributes.MOVEMENT_SPEED, 0.30)
            .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TUTOR_TYPE, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 16.0F));
    }

    public int tutorType() {
        return Math.floorMod(entityData.get(TUTOR_TYPE), MathTutorCatalog.tutorCount());
    }

    public void configure(int tutorIndex, ServerPlayer target) {
        int safe = Math.floorMod(tutorIndex, MathTutorCatalog.tutorCount());
        entityData.set(TUTOR_TYPE, safe);
        targetPlayer = target.getUUID();
        getPersistentData().putInt(DfKeys.TUTOR_TYPE, safe);
        getPersistentData().putUUID(DfKeys.TUTOR_TARGET, target.getUUID());
        setCustomName(Component.translatable("dfcraft.auto.repik_s", MathTutorCatalog.tutorName(safe)));
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!level().isClientSide && player instanceof ServerPlayer sp) {
            NpcDialogGate.begin(sp, MathTutorService.NPC);
            NpcDialogGate.sayActionBar(sp, MathTutorService.NPC,
                Component.translatable("dfcraft.auto.s_otvet_na_zvonok_v_telefone", MathTutorCatalog.tutorName(tutorType())), false);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && source.getEntity() instanceof ServerPlayer sp) {
            NpcDialogGate.sayActionBar(sp, MathTutorService.NPC, Component.translatable("dfcraft.math.chase"), false);
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (tickCount == 1 && getPersistentData().contains(DfKeys.TUTOR_TYPE)) {
            int safe = Math.floorMod(getPersistentData().getInt(DfKeys.TUTOR_TYPE), MathTutorCatalog.tutorCount());
            entityData.set(TUTOR_TYPE, safe);
            setCustomName(Component.translatable("dfcraft.auto.repik_s", MathTutorCatalog.tutorName(safe)));
        }
        if (targetPlayer == null && getPersistentData().hasUUID(DfKeys.TUTOR_TARGET)) {
            targetPlayer = getPersistentData().getUUID(DfKeys.TUTOR_TARGET);
        }
        if (tickCount > 20 * 65 || targetPlayer == null) {
            discard();
            return;
        }
        ServerPlayer target = server.getServer().getPlayerList().getPlayer(targetPlayer);
        if (target == null || !target.isAlive() || target.level() != level()
            || !DFcraft.state(target).getBoolean(DfKeys.MATH_CALL_ACTIVE)) {
            discard();
            return;
        }
        double dist = distanceToSqr(target);
        if (dist > 7.0) {
            if (tickCount % 8 == 0) getNavigation().moveTo(target, 1.15);
        } else {
            getNavigation().stop();
        }
    }
}
