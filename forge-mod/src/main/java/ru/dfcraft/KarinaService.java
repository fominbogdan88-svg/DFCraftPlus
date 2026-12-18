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

        // Патч P1: Карина идёт за игроком, за которым НЕ идёт Момо (если игроков больше одного).
        ServerPlayer target = pickTargetAvoidingOther(server.getPlayerList().getPlayers(), false, null);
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

    /** Патч P1: новый игрок зашёл — если Карина и Момо шли за одним, а теперь есть второй, разводим их. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public void rebalanceOnLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer joining && joining.getServer() != null) rebalance(joining.getServer());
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

    // ---------------------------------------------------------------- Патч P1: «Момо за одним, Карина за другим»

    /** UUID игроков, за которыми сейчас идёт живой компаньон данного вида (momo=true — Момо, false — Карина). */
    static java.util.Set<java.util.UUID> followTargetsOfKind(MinecraftServer server, boolean momo) {
        java.util.Set<java.util.UUID> ids = new java.util.HashSet<>();
        for (ServerLevel level : server.getAllLevels()) {
            for (net.minecraft.world.entity.Entity e : level.getAllEntities()) {
                if (e instanceof KarinaEntity k && k.isAlive() && (k instanceof MomoEntity) == momo && k.followTarget() != null) {
                    ids.add(k.followTarget());
                }
            }
        }
        return ids;
    }

    /**
     * Выбирает, за кем пойдёт компаньон вида forMomo. Свободные игроки — те, за кем не идёт компаньон ДРУГОГО вида.
     * Если свободных нет (игрок один) — возвращаем preferred или случайного: тогда оба идут за единственным.
     */
    static ServerPlayer pickTargetAvoidingOther(java.util.Collection<ServerPlayer> candidates, boolean forMomo, ServerPlayer preferred) {
        MinecraftServer server = null;
        List<ServerPlayer> alive = new ArrayList<>();
        for (ServerPlayer p : candidates) {
            if (p.isAlive() && !p.isSpectator()) {
                alive.add(p);
                if (server == null) server = p.getServer();
            }
        }
        if (alive.isEmpty() || server == null) return null;
        java.util.Set<java.util.UUID> taken = followTargetsOfKind(server, !forMomo);
        List<ServerPlayer> free = new ArrayList<>();
        for (ServerPlayer p : alive) if (!taken.contains(p.getUUID())) free.add(p);
        if (free.isEmpty()) {
            return preferred != null && alive.contains(preferred) ? preferred : alive.get(server.overworld().getRandom().nextInt(alive.size()));
        }
        if (preferred != null && free.contains(preferred)) return preferred;
        return free.get(server.overworld().getRandom().nextInt(free.size()));
    }

    /** Карина (обычная) и Момо живы и идут за одним игроке, а игроков >1 — Карина переключается на другого. */
    static void rebalance(MinecraftServer server) {
        KarinaEntity karina = null;
        MomoEntity momo = null;
        for (ServerLevel level : server.getAllLevels()) {
            for (net.minecraft.world.entity.Entity e : level.getAllEntities()) {
                if (!(e instanceof KarinaEntity k) || !k.isAlive()) continue;
                if (k instanceof MomoEntity m) { if (momo == null) momo = m; }
                else if (karina == null) karina = k;
            }
        }
        if (karina == null || momo == null || momo.followTarget() == null || !momo.followTarget().equals(karina.followTarget())) return;
        List<ServerPlayer> others = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.isAlive() && !p.isSpectator() && !p.getUUID().equals(momo.followTarget())) others.add(p);
        }
        if (others.isEmpty()) return;
        karina.setFollowTarget(others.get(server.overworld().getRandom().nextInt(others.size())).getUUID());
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
