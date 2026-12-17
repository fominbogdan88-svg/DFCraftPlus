package ru.dfcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;
import ru.dfcraft.SandevistanService;

import java.util.HashSet;
import java.util.Set;

/**
 * Slows down every playing sound while the Sandevistan runs (pitch x0.55) and
 * restores the untouched instances once the boost is over.
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class SandevistanSlowAudio {
    private static final float SLOW_PITCH = 0.55F;
    private static final Set<SoundInstance> TOUCHED = new HashSet<>();

    private SandevistanSlowAudio() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        boolean slow = SandevistanService.hasSand(mc.player);
        var channels = mc.getSoundManager().soundEngine.instanceToChannel;
        if (!slow) {
            if (TOUCHED.isEmpty()) {
                return;
            }
            for (SoundInstance instance : TOUCHED) {
                var handle = channels.get(instance);
                if (handle != null && !handle.isStopped()) {
                    handle.execute(channel -> channel.setPitch(1.0F));
                }
            }
            TOUCHED.clear();
            return;
        }
        for (var entry : channels.entrySet()) {
            var handle = entry.getValue();
            if (handle == null || handle.isStopped()) {
                continue;
            }
            handle.execute(channel -> channel.setPitch(SLOW_PITCH));
            TOUCHED.add(entry.getKey());
        }
    }
}
