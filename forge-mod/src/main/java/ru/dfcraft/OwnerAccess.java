package ru.dfcraft;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;

/** Admin access: vanilla op level 2 (or console/command block), or a UUID from the server config. */
final class OwnerAccess {
    private OwnerAccess() { }

    static boolean allowed(CommandSourceStack source) {
        if (source.hasPermission(2)) return true;
        return source.getEntity() instanceof ServerPlayer p
            && ServerConfig.adminUuids().contains(p.getUUID().toString());
    }
}
