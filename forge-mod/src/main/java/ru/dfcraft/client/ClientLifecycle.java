package ru.dfcraft.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import ru.dfcraft.DFcraft;

/** Stops client-side video/audio work when the player leaves a world. */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class ClientLifecycle {
    private ClientLifecycle() {
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        // Threads, ffmpeg processes, OpenAL sources and DynamicTextures used to survive a disconnect
        // until the JVM exited; free them with the world.
        VideoFeed.closeAllForAftermath();
        DotaVideoPlayer.stop();
    }
}
