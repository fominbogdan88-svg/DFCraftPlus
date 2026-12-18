package ru.dfcraft;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

/** Creates one persistent Karina companion for the world and records permanent death. */
public final class KarinaService {
    @SubscribeEvent public void playerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer joining)) return;
        MinecraftServer server = joining.getServer();
        KarinaData data = KarinaData.of(server);
        if (data.spawned() || data.dead()) return;

        ServerPlayer target = randomPlayer(server);
        if (target == null && joining.isAlive() && !joining.isSpectator()) target = joining;
        if (target == null) return;
        ServerLevel level = (ServerLevel)target.level();
        BlockPos spawn = findSafePosition(level, target);
        if (spawn == null) return;

        KarinaEntity karina = ModEntities.KARINA.get().create(level);
        if (karina == null) return;
        karina.setFollowTarget(target.getUUID());
        karina.moveTo(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, target.getYRot(), 0.0f);
        if (!level.noCollision(karina)) {
            karina.discard();
            return;
        }
        if (level.addFreshEntity(karina)) data.markSpawned();
        else karina.discard();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void death(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof KarinaEntity karina) || karina instanceof MomoEntity ||
            !(karina.level() instanceof ServerLevel level)) return;
        KarinaData.of(level.getServer()).markDead();
    }

    /** Telegram "call": приводит Карину к игроку (из любого измерения) или создаёт заново, если она потерялась. */
    public static int callTo(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return 0;
        }
        MinecraftServer server = level.getServer();
        KarinaData data = KarinaData.of(server);
        if (data.dead()) {
            DFcraft.message(player, "Карины больше нет.");
            return 0;
        }
        BlockPos safe = findSafePosition(level, player);
        if (safe == null) {
            DFcraft.message(player, "Нет места, чтобы Карина подошла.");
            return 0;
        }
        KarinaEntity karina = null;
        search:
        for (ServerLevel other : server.getAllLevels()) {
            for (net.minecraft.world.entity.Entity e : other.getAllEntities()) {
                // MomoEntity extends KarinaEntity — её звонок Карине трогать не должен.
                if (e instanceof KarinaEntity k && !(k instanceof MomoEntity) && k.isAlive()) {
                    karina = k;
                    break search;
                }
            }
        }
        double x = safe.getX() + 0.5, y = safe.getY(), z = safe.getZ() + 0.5;
        if (karina == null) {
            karina = ModEntities.KARINA.get().create(level);
            if (karina == null) {
                DFcraft.message(player, "Карина не отвечает.");
                return 0;
            }
            karina.setFollowTarget(player.getUUID());
            karina.moveTo(x, y, z, player.getYRot(), 0.0f);
            if (!level.addFreshEntity(karina)) {
                karina.discard();
                DFcraft.message(player, "Карина не смогла подойти — освободите место.");
                return 0;
            }
            data.markSpawned();
        } else {
            karina.setFollowTarget(player.getUUID());
            if (karina.level() == level) {
                karina.moveTo(x, y, z, player.getYRot(), 0.0f);
            } else {
                karina.teleportTo(level, x, y, z, java.util.Set.of(), player.getYRot(), 0.0f);
            }
        }
        DFcraft.message(player, "Карина уже идёт к вам.");
        player.playNotifySound(net.minecraft.sounds.SoundEvents.VILLAGER_YES,
                net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.2F);
        return 1;
    }

    /** Uniformly selects a living, non-spectator player from all dimensions. */
    static ServerPlayer randomPlayer(MinecraftServer server) {
        List<ServerPlayer> candidates = new ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isAlive() && !player.isSpectator()) candidates.add(player);
        }
        return candidates.isEmpty()
            ? null
            : candidates.get(server.overworld().getRandom().nextInt(candidates.size()));
    }

    /** Re-targets among players in Karina's current dimension if her target leaves it. */
    static ServerPlayer randomPlayer(ServerLevel level) {
        List<ServerPlayer> candidates = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (player.isAlive() && !player.isSpectator()) candidates.add(player);
        }
        return candidates.isEmpty() ? null : candidates.get(level.getRandom().nextInt(candidates.size()));
    }

    static BlockPos findSafePosition(ServerLevel level, Player target) {
        BlockPos origin = target.blockPosition();
        int[] verticalOffsets = {0, 1, -1, 2, -2};
        for (int radius = 1; radius <= 4; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    for (int dy : verticalOffsets) {
                        BlockPos pos = origin.offset(dx, dy, dz);
                        if (pos.getY() <= level.getMinBuildHeight() || pos.getY() + 1 >= level.getMaxBuildHeight() ||
                            !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos) ||
                            !level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above()) ||
                            !level.getFluidState(pos).isEmpty() || !level.getFluidState(pos.above()).isEmpty() ||
                            !level.getBlockState(pos.below()).blocksMotion()) continue;
                        return pos.immutable();
                    }
                }
            }
        }
        return null;
    }
}
