package ru.dfcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.ModList;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Soft compatibility helper for Xaero's Minimap & Xaero's World Map without requiring compile-time dependency. */
public final class XaeroCompat {
    public record WaypointEntry(String name, int x, int z) { }

    private XaeroCompat() { }

    public static boolean isXaeroLoaded() {
        return ModList.get().isLoaded("xaerominimap") || ModList.get().isLoaded("xaeroworldmap");
    }

    /** Discovers waypoints reflectively (if Xaero is loaded) and from standard Xaero waypoint files. */
    public static List<WaypointEntry> getWaypoints() {
        List<WaypointEntry> result = new ArrayList<>();
        tryReflectiveSession(result);
        if (result.isEmpty()) {
            tryFileWaypoints(result);
        }
        return result;
    }

    private static void tryReflectiveSession(List<WaypointEntry> out) {
        if (!isXaeroLoaded()) return;
        try {
            Class<?> sessionCls = Class.forName("xaero.common.XaeroMinimapSession");
            Object session = sessionCls.getMethod("getCurrentSession").invoke(null);
            if (session == null) return;
            Object manager = sessionCls.getMethod("getWaypointsManager").invoke(session);
            if (manager == null) return;
            Object world = manager.getClass().getMethod("getCurrentWorld").invoke(manager);
            if (world == null) return;
            Object set = world.getClass().getMethod("getCurrentSet").invoke(world);
            if (set == null) return;
            @SuppressWarnings("unchecked")
            Iterable<Object> list = (Iterable<Object>) set.getClass().getMethod("getList").invoke(set);
            for (Object wp : list) {
                String name = String.valueOf(wp.getClass().getMethod("getName").invoke(wp));
                int x = (int) wp.getClass().getMethod("getX").invoke(wp);
                int z = (int) wp.getClass().getMethod("getZ").invoke(wp);
                out.add(new WaypointEntry(name, x, z));
                if (out.size() >= 8) break;
            }
        } catch (Throwable ignored) {
            // Soft dependency: gracefully fall back to waypoint file parsing
        }
    }

    private static void tryFileWaypoints(List<WaypointEntry> out) {
        Minecraft mc = Minecraft.getInstance();
        Path[] roots = {
            mc.gameDirectory.toPath().resolve("xaero").resolve("minimap"),
            mc.gameDirectory.toPath().resolve("XaeroWaypoints")
        };
        for (Path root : roots) {
            if (!Files.isDirectory(root)) continue;
            try (Stream<Path> walk = Files.walk(root, 4)) {
                walk.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".txt"))
                    .limit(6)
                    .forEach(file -> parseWaypointFile(file, out));
            } catch (Exception ignored) { }
            if (!out.isEmpty()) break;
        }
    }

    private static void parseWaypointFile(Path file, List<WaypointEntry> out) {
        try {
            for (String line : Files.readAllLines(file)) {
                if (!line.startsWith("waypoint:")) continue;
                // Format: waypoint:name:initials:x:y:z:...
                String[] parts = line.split(":");
                if (parts.length < 6) continue;
                String name = parts[1].isBlank() ? "Метка" : parts[1];
                int x = Integer.parseInt(parts[3]);
                int z = Integer.parseInt(parts[5]);
                out.add(new WaypointEntry(name, x, z));
                if (out.size() >= 8) break;
            }
        } catch (Exception ignored) { }
    }
}
