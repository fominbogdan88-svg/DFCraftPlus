package ru.dfcraft;

import net.minecraft.nbt.CompoundTag;

/**
 * Version stamp for the player state NBT ({@code DFcraftState}).
 *
 * <p>The state is one tag with hundreds of string keys. Nothing can be renamed without a migration, so
 * every future change of a key or of its meaning must bump {@link #CURRENT} and add a step here. Tags
 * written before the stamp existed are treated as version 0 and migrated in order.
 */
public final class StateSchema {
    /** 1: added the stamp itself (no key was renamed yet). */
    public static final int CURRENT = 1;
    public static final String VERSION_KEY = "schemaVersion";

    private StateSchema() {
    }

    /** Returns the version the tag had before migration, and brings it up to {@link #CURRENT}. */
    public static int ensure(CompoundTag state) {
        int version = state.getInt(VERSION_KEY);
        if (version > CURRENT) {
            // A newer build wrote this save; do not downgrade or rewrite anything.
            return version;
        }
        if (version < 1) {
            // 0 -> 1: nothing to move, the stamp is the only change.
            version = 1;
        }
        if (version != state.getInt(VERSION_KEY)) {
            state.putInt(VERSION_KEY, version);
        }
        return version;
    }
}
