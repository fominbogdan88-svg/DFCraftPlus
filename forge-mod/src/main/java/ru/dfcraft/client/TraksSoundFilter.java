package ru.dfcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;
import ru.dfcraft.TraksGuard;

import java.util.Set;

/** В траках глушим жуткие и хоррор-звуки (эмбиент, шёпоты, скримеры, голоса Ди). */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class TraksSoundFilter {
    private static final Set<String> SCARY_PATHS = Set.of(
            "entity.enderman.stare", "entity.enderman.scream", "entity.enderman.teleport",
            "ambient.cave", "entity.warden.nearby_close", "entity.warden.heartbeat", "entity.ghast.scream",
            "entity.lightning_bolt.thunder", "block.bell.use", "block.bell.resonate");

    private TraksSoundFilter() { }

    @SubscribeEvent
    public static void onSound(PlaySoundEvent e) {
        if (e.getSound() == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !TraksGuard.inside(mc.player)) return;
        var id = e.getSound().getLocation();
        boolean ours = id.getNamespace().equals(DFcraft.ID);
        String path = id.getPath();
        boolean scary = SCARY_PATHS.contains(path)
                || (ours && (path.startsWith("di") || path.contains("whisper") || path.contains("scream")
                        || path.contains("horror") || path.contains("jumpscare") || path.contains("ambient")));
        if (scary) e.setSound(null);
    }
}
