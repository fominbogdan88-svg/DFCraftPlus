package ru.dfcraft;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Mod.EventBusSubscriber(modid = DFcraft.ID)
public final class LandsSpawn {
    private static final String SPAWNED = "dfLandsSpawned";
    private static final Map<UUID, Vec3> DEATH_POS = new ConcurrentHashMap<>();

    private LandsSpawn() { }

    /** Въезд в деревню: 24 блока к северу от центра, на поверхности. */
    public static BlockPos entrance(ServerLevel ow, AbandonedLands.Village v) {
        int x = v.cx(), z = v.cz() - 24;
        return new BlockPos(x, ow.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    private static void send(ServerPlayer p, AbandonedLands.Village v) {
        ServerLevel ow = p.getServer().overworld();
        BlockPos e = entrance(ow, v);
        p.teleportTo(ow, e.getX() + .5, e.getY(), e.getZ() + .5, Set.of(), 0f, 0f);       // yaw 0 = лицом к югу, в деревню
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        CompoundTag data = p.getPersistentData();
        if (data.getBoolean(SPAWNED)) return;
        data.putBoolean(SPAWNED, true);
        send(p, AbandonedLands.VYSELKI);                                                     // первый вход -> Выселки
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) DEATH_POS.put(p.getUUID(), p.position());
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.isEndConquered()) return;
        Vec3 died = DEATH_POS.remove(p.getUUID());
        if (p.getRespawnPosition() != null) return;                                          // есть кровать/якорь — не трогаем
        AbandonedLands.Village v = died == null ? AbandonedLands.VYSELKI : AbandonedLands.nearestVillage(died.x, died.z);
        send(p, v);                                                                          // иначе ближайшая деревня (или Выселки)
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e) { DEATH_POS.remove(e.getEntity().getUUID()); }
}
