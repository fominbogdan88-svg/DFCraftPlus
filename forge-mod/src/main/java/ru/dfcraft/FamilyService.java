package ru.dfcraft;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Shawarma pairing and the short-lived child birth event. */
public final class FamilyService {
    private static final String PENDING_PLAYER_KEY = "dfcraftFamilyPendingPlayer";
    private static final String PENDING_EXPIRES_KEY = "dfcraftFamilyPendingExpiresAt";
    private static final String BIRTH_DUE_KEY = "dfcraftFamilyBirthDueAt";
    private static final String PARTNER_PLAYER_KEY = "dfcraftFamilyPartnerPlayer";
    private static final String ACTIVE_SON_KEY = "dfcraftFamilyActiveSon";
    private static final String BIRTH_WAITING_NOTICE_KEY = "dfcraftFamilyBirthWaitingNotice";
    private static final String DEATH_HANDLED_KEY = "dfcraftSonDeathHandled";
    private static final int PAIRING_WINDOW_TICKS = 60 * 20;
    private static final int BIRTH_DELAY_TICKS = 5 * 20;

    public FamilyService() { }

    static void companionFedShawarma(KarinaEntity companion, ServerPlayer player) {
        if (player.isSpectator() || AbandonedWorld.inside(player) ||
            NazarArena.inside(player) || !(companion.level() instanceof ServerLevel level)) return;

        CompoundTag data = companion.getPersistentData();
        long now = level.getGameTime();
        if (data.hasUUID(ACTIVE_SON_KEY) || data.getLong(BIRTH_DUE_KEY) > now) {
            player.displayClientMessage(Component.translatable("dfcraft.auto.s_seychas_zanyata_zabotoy_o_syne", companion.companionName()), true);
            return;
        }
        if (data.hasUUID(PENDING_PLAYER_KEY) && data.getLong(PENDING_EXPIRES_KEY) > now) {
            player.displayClientMessage(Component.translatable("dfcraft.auto.s_uzhe_zhdet_poka_ee_partner_ses", companion.companionName()), true);
            return;
        }

        data.putUUID(PENDING_PLAYER_KEY, player.getUUID());
        data.putLong(PENDING_EXPIRES_KEY, now + PAIRING_WINDOW_TICKS);
        companion.setFollowTarget(player.getUUID());
        player.displayClientMessage(Component.translatable("dfcraft.auto.vy_ugostili_s_shaurmoy_seshte_es", companion.companionName()), true);
    }

    /** Called only after Minecraft confirms the player has actually eaten the shawarma. */
    static void playerAteShawarma(ServerPlayer player) {
        if (player.isSpectator() || AbandonedWorld.inside(player) ||
            NazarArena.inside(player) || !(player.level() instanceof ServerLevel level)) return;

        long now = level.getGameTime();
        KarinaEntity selected = null;
        double nearest = Double.MAX_VALUE;
        for (KarinaEntity companion : level.getEntitiesOfClass(KarinaEntity.class,
                player.getBoundingBox().inflate(64.0))) {
            CompoundTag data = companion.getPersistentData();
            if (!data.hasUUID(PENDING_PLAYER_KEY) ||
                !data.getUUID(PENDING_PLAYER_KEY).equals(player.getUUID())) continue;
            long expiresAt = data.getLong(PENDING_EXPIRES_KEY);
            if (expiresAt <= now || data.getLong(BIRTH_DUE_KEY) > now || data.hasUUID(ACTIVE_SON_KEY)) continue;
            double distance = player.distanceToSqr(companion);
            if (distance < nearest) {
                nearest = distance;
                selected = companion;
            }
        }
        if (selected == null) {
            player.displayClientMessage(Component.translatable("dfcraft.auto.snachala_ugostite_sputnicu_shaur"), true);
            return;
        }

        CompoundTag data = selected.getPersistentData();
        data.remove(PENDING_PLAYER_KEY);
        data.remove(PENDING_EXPIRES_KEY);
        data.putUUID(PARTNER_PLAYER_KEY, player.getUUID());
        data.putLong(BIRTH_DUE_KEY, now + BIRTH_DELAY_TICKS);
        data.remove(BIRTH_WAITING_NOTICE_KEY);
        player.displayClientMessage(Component.translatable("dfcraft.auto.shaurma_prinyata_cherez_neskolko", selected.companionName()), true);
        darkness(player, 20 * 12);
        player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.AMBIENT_CAVE.value(),
            net.minecraft.sounds.SoundSource.AMBIENT, 0.8f, 0.6f);
    }

    /** Server-ticked from the shared Karina/Momo companion base class. */
    static void tickCompanion(KarinaEntity companion) {
        if (!(companion.level() instanceof ServerLevel level)) return;
        CompoundTag data = companion.getPersistentData();
        long now = level.getGameTime();

        long pendingExpires = data.getLong(PENDING_EXPIRES_KEY);
        if (pendingExpires > 0L && pendingExpires <= now && data.hasUUID(PENDING_PLAYER_KEY)) {
            UUID playerId = data.getUUID(PENDING_PLAYER_KEY);
            data.remove(PENDING_PLAYER_KEY);
            data.remove(PENDING_EXPIRES_KEY);
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(playerId);
            if (player != null) player.displayClientMessage(Component.translatable("dfcraft.auto.vremya_dlya_shaurmy_isteklo_popr", companion.companionName()), true);
        }

        long birthDue = data.getLong(BIRTH_DUE_KEY);
        if (birthDue > 0L && birthDue <= now) {
            if (data.hasUUID(ACTIVE_SON_KEY)) {
                data.remove(BIRTH_DUE_KEY);
            } else if (!spawnSon(companion, level)) {
                data.putLong(BIRTH_DUE_KEY, now + 20L);
                notifyBirthWaiting(companion, level, data);
            }
        }
    }

    private static void notifyBirthWaiting(KarinaEntity parent, ServerLevel level, CompoundTag data) {
        if (data.getBoolean(BIRTH_WAITING_NOTICE_KEY)) return;
        UUID playerId = data.hasUUID(PARTNER_PLAYER_KEY) ? data.getUUID(PARTNER_PLAYER_KEY) : null;
        ServerPlayer player = playerId == null ? null : level.getServer().getPlayerList().getPlayer(playerId);
        if (player == null) return;
        data.putBoolean(BIRTH_WAITING_NOTICE_KEY, true);
        player.displayClientMessage(Component.translatable("dfcraft.auto.rozhdenie_zaderzhivaetsya_ryadom", parent.companionName()), true);
    }

    /** Эффект «затемнения» вокруг зачатия и рождения ребёнка (ванильная Тьма + короткая слепота-виньетка). */
    private static void darkness(ServerPlayer player, int ticks) {
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, ticks, 0, false, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false, false));
    }

    private static boolean spawnSon(KarinaEntity parent, ServerLevel level) {
        SonEntity son = ModEntities.SON.get().create(level);
        if (son == null) return false;
        son.setParent(parent);
        if (findChildSpawn(level, parent.blockPosition(), son, parent.getYRot()) == null ||
            !level.addFreshEntity(son)) {
            son.discard();
            return false;
        }

        CompoundTag data = parent.getPersistentData();
        UUID parentPlayer = data.hasUUID(PARTNER_PLAYER_KEY) ? data.getUUID(PARTNER_PLAYER_KEY) : null;
        data.putUUID(ACTIVE_SON_KEY, son.getUUID());
        data.remove(BIRTH_DUE_KEY);
        data.remove(BIRTH_WAITING_NOTICE_KEY);
        if (parentPlayer != null) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(parentPlayer);
            if (player != null) {
                DFcraft.state(player).putBoolean(DfKeys.SON_BORN, true);
                darkness(player, 20 * 6);
                player.displayClientMessage(Component.translatable("dfcraft.auto.u_s_rodilsya_malenkiy_syn_on_ost", parent.companionName()), false);
            }
        }
        level.playSound(null, son.blockPosition(), net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP,
            net.minecraft.sounds.SoundSource.NEUTRAL, 0.45f, 1.3f);
        return true;
    }

    private static BlockPos findChildSpawn(ServerLevel level, BlockPos origin, SonEntity son, float yaw) {
        int[] verticalOffsets = {0, 1, -1, 2, -2, 3, -3, 4, -4};
        for (int radius = 1; radius <= 8; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    for (int dy : verticalOffsets) {
                        BlockPos pos = origin.offset(dx, dy, dz);
                        if (!isOpenChildSpace(level, pos) || !level.getBlockState(pos.below()).blocksMotion()) continue;
                        if (canPlaceSonAt(level, son, pos, yaw)) return pos.immutable();
                    }
                }
            }
        }

        // Do not suppress a completed birth just because the companion is in a cave,
        // on a ledge, or above a non-solid floor. If needed, use an open nearby cell.
        // Check each candidate for entity collisions so one occupied spot cannot block retries.
        for (int radius = 1; radius <= 4; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    for (int dy : verticalOffsets) {
                        BlockPos pos = origin.offset(dx, dy, dz);
                        if (isOpenChildSpace(level, pos) && canPlaceSonAt(level, son, pos, yaw))
                            return pos.immutable();
                    }
                }
            }
        }
        return null;
    }

    private static boolean canPlaceSonAt(ServerLevel level, SonEntity son, BlockPos pos, float yaw) {
        son.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0f);
        return level.noCollision(son);
    }

    private static boolean isOpenChildSpace(ServerLevel level, BlockPos pos) {
        return pos.getY() > level.getMinBuildHeight() && pos.getY() + 1 < level.getMaxBuildHeight() &&
            level.hasChunkAt(pos) && level.getWorldBorder().isWithinBounds(pos) &&
            level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above()) &&
            level.getFluidState(pos).isEmpty() && level.getFluidState(pos.above()).isEmpty();
    }

    @SubscribeEvent
    public void sonDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof SonEntity son) sonDied(son);
    }

    static void sonDied(SonEntity son) {
        CompoundTag childData = son.getPersistentData();
        if (childData.getBoolean(DEATH_HANDLED_KEY)) return;
        childData.putBoolean(DEATH_HANDLED_KEY, true);
        UUID parentId = son.parentUUID();
        if (parentId == null || !(son.level() instanceof ServerLevel level)) return;
        Entity entity = level.getEntity(parentId);
        if (!(entity instanceof KarinaEntity parent)) return;

        CompoundTag data = parent.getPersistentData();
        if (data.hasUUID(ACTIVE_SON_KEY) && data.getUUID(ACTIVE_SON_KEY).equals(son.getUUID()))
            data.remove(ACTIVE_SON_KEY);
        data.remove(BIRTH_DUE_KEY);
        UUID partnerId = data.hasUUID(PARTNER_PLAYER_KEY) ? data.getUUID(PARTNER_PLAYER_KEY) : null;
        data.remove(PARTNER_PLAYER_KEY);
        if (partnerId != null) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(partnerId);
            if (player != null) player.displayClientMessage(Component.translatable("dfcraft.auto.s_poteryala_syna", parent.companionName()), false);
        }
    }

    static void sonSurvived(SonEntity son) {
        UUID parentId = son.parentUUID();
        if (parentId == null || !(son.level() instanceof ServerLevel level)) return;
        Entity entity = level.getEntity(parentId);
        if (!(entity instanceof KarinaEntity parent)) return;

        CompoundTag data = parent.getPersistentData();
        if (data.hasUUID(ACTIVE_SON_KEY) && data.getUUID(ACTIVE_SON_KEY).equals(son.getUUID()))
            data.remove(ACTIVE_SON_KEY);
        data.remove(BIRTH_DUE_KEY);
        UUID partnerId = data.hasUUID(PARTNER_PLAYER_KEY) ? data.getUUID(PARTNER_PLAYER_KEY) : null;
        data.remove(PARTNER_PLAYER_KEY);
        if (partnerId != null) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(partnerId);
            if (player != null) {
                player.displayClientMessage(Component.translatable("dfcraft.auto.chudo_syn_s_vyzhil_shans_20_i_os", parent.companionName()), false);
                net.minecraft.world.entity.ExperienceOrb.award(level, player.position(), 100);
                DFcraft.naturalReward(player, 12);
                YouthSystems.addHypeCoins(player, 50);
                PhoneNetwork.sync(player);
            }
        }
    }
}
