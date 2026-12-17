package ru.dfcraft;

import net.minecraft.nbt.CompoundTag;

/** Thin typed view over the legacy NBT bag. Keys stay identical, so old saves and old code keep working. */
public final class DfState {
    private final CompoundTag tag;

    private DfState(CompoundTag tag) { this.tag = tag; }

    public static DfState of(net.minecraft.server.level.ServerPlayer player) {
        return new DfState(DFcraft.state(player));
    }

    public CompoundTag raw() { return tag; }

    public int dopamine() { return Math.clamp(tag.getInt("dopamine"), 0, 100); }
    public void setDopamine(int value) { tag.putInt("dopamine", Math.clamp(value, 0, 100)); }

    public int addiction() { return Math.clamp(tag.getInt("addiction"), 0, 100); }
    public void setAddiction(int value) { tag.putInt("addiction", Math.clamp(value, 0, 100)); }

    public boolean freedom() { return tag.getBoolean("freedom"); }
    public boolean diBargain() { return tag.getBoolean("diBargain"); }
    public boolean happinessActive() { return tag.getInt("sugarVisionSeconds") > 0; }
}
