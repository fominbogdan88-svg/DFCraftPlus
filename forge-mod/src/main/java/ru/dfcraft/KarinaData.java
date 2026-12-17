package ru.dfcraft;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** World-persistent one-time spawn/death latch: Karina never respawns after death. */
public final class KarinaData extends SavedData {
    private boolean spawned;
    private boolean dead;

    private static KarinaData load(CompoundTag tag, HolderLookup.Provider registries) {
        KarinaData data = new KarinaData();
        data.spawned = tag.getBoolean(DfKeys.SPAWNED);
        data.dead = tag.getBoolean(DfKeys.DEAD);
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean(DfKeys.SPAWNED, spawned);
        tag.putBoolean(DfKeys.DEAD, dead);
        return tag;
    }

    static KarinaData of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(KarinaData::new, KarinaData::load, null), "dfcraft_karina");
    }

    boolean spawned() { return spawned; }
    boolean dead() { return dead; }

    void markSpawned() {
        if (!spawned) {
            spawned = true;
            setDirty();
        }
    }

    void markDead() {
        boolean changed = !dead || !spawned;
        spawned = true;
        dead = true;
        if (changed) setDirty();
    }
}
