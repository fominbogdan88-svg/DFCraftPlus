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

    public int dopamine() { return Math.clamp(tag.getInt(DfKeys.DOPAMINE), 0, 100); }
    public void setDopamine(int value) { tag.putInt(DfKeys.DOPAMINE, Math.clamp(value, 0, 100)); }

    public int addiction() { return Math.clamp(tag.getInt(DfKeys.ADDICTION), 0, 100); }
    public void setAddiction(int value) { tag.putInt(DfKeys.ADDICTION, Math.clamp(value, 0, 100)); }

    public boolean freedom() { return tag.getBoolean(DfKeys.FREEDOM); }
    public boolean diBargain() { return tag.getBoolean(DfKeys.DI_BARGAIN); }
    public boolean happinessActive() { return tag.getInt(DfKeys.SUGAR_VISION_SECONDS) > 0; }
}
