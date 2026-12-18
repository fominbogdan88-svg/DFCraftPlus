package ru.dfcraft;

import net.minecraft.server.level.ServerPlayer;

/**
 * Server side of the hidden admin pages in the phone. Every single call re-checks the owner unlock:
 * the bit in the phone payload only picks which page the client draws, it never grants anything.
 */
final class AdminCheats {
    private AdminCheats() { }

    static int handle(ServerPlayer player, String action) {
        if (!OwnerAccess.allowed(player)) {
            DFcraft.message(player, "Нет доступа к управлению.");
            return 0;
        }
        switch (action) {
            case "admin_reset":
                return TestCommands.resetTimers(player.createCommandSourceStack(), player);
            case "admin_kit":
                return TestCommands.testKit(player.createCommandSourceStack(), player);
            case "admin_danila":
                return DanilaService.summonNow(player) ? 1 : 0;
            case "admin_mamo_boss":
                return MamoService.adminForceBoss(player);
            case "admin_mamo_reset":
                return MamoService.adminReset(player);
            case "admin_arena":
                return NazarArena.startForTesting(player);
            case "admin_charge":
                PhoneBatteryService.charge(player, 100);
                PhoneNetwork.sync(player);
                DFcraft.message(player, "Телефон заряжен на 100%.");
                return 1;
            default:
                break;
        }
        String key = action.startsWith("admin_dopamine_") ? "dopamine"
                : action.startsWith("admin_addiction_") ? "addiction"
                : action.startsWith("admin_views_") ? "views"
                : "";
        if (!key.isEmpty() && (action.endsWith("_up") || action.endsWith("_down"))) {
            return TestCommands.value(player.createCommandSourceStack(), player, key,
                    action.endsWith("_up") ? 10 : -10, true);
        }
        return 0;
    }
}
