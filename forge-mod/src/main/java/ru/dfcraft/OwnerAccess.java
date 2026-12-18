package ru.dfcraft;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

/**
 * Admin access: only the hidden owner unlock flag counts.
 * Op level, the server owner name, the console and {@code adminUuids} grant nothing —
 * a command block or the server console cannot reach the owner tools at all.
 */
final class OwnerAccess {
    private OwnerAccess() { }

    static boolean allowed(CommandSourceStack source) {
        return source.getEntity() instanceof ServerPlayer player && allowed(player);
    }

    static boolean allowed(ServerPlayer player) {
        return player != null && DFcraft.state(player).getBoolean(DfKeys.SECRET_ADMIN);
    }
}
