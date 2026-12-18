package ru.dfcraft;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Unlocks one persistent Momo companion after the first successful Batyok victory. */
public final class MomoService {
    static void unlockAfterVictory(ServerPlayer player) {
        DFcraft.state(player).putBoolean(DfKeys.MOMO_UNLOCKED, true);
        spawnIfReady(player);
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent.Post event) {
        if (!(event.player instanceof ServerPlayer player) || player.tickCount % 20 != 0 ||
            !DFcraft.state(player).getBoolean(DfKeys.MOMO_UNLOCKED)) return;
        spawnIfReady(player);
    }

    private static void spawnIfReady(ServerPlayer player) {
        if (!player.isAlive() || player.isCreative() || player.isSpectator() || AbandonedWorld.inside(player) ||
            NazarArena.inside(player) || !(player.level() instanceof ServerLevel level)) return;
        MomoData data = MomoData.of(level.getServer());
        if (data.spawned() || data.dead()) return;

        BlockPos spawn = KarinaService.findSafePosition(level, player);
        if (spawn == null) return;
        MomoEntity momo = ModEntities.MOMO.get().create(level);
        if (momo == null) return;
        // Патч P1: Момо идёт за победителем Батька; Карина (если шла за ним же) переключается на другого игрока.
        momo.setFollowTarget(player.getUUID());
        momo.moveTo(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, player.getYRot(), 0.0f);
        if (!level.noCollision(momo)) {
            momo.discard();
            return;
        }
        if (!level.addFreshEntity(momo)) {
            momo.discard();
            return;
        }
        data.markSpawned();
        KarinaService.rebalance(level.getServer());
        player.sendSystemMessage(Component.translatable("dfcraft.auto.posle_pobedy_nad_batekom_k_vam_p"));
    }

    @SubscribeEvent
    public void death(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof MomoEntity) ||
            !(event.getEntity().level() instanceof ServerLevel level)) return;
        MomoData.of(level.getServer()).markDead();
    }
}
