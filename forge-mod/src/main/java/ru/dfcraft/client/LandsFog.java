package ru.dfcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.AbandonedLands;
import ru.dfcraft.DFcraft;

@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class LandsFog {
    private LandsFog() { }

    /** 0..1: насколько игрок «в землях» (плавно нарастает в 110 блоках от деревни). */
    static float factor() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !mc.level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) return 0f;
        double d = AbandonedLands.nearest(mc.player.getX(), mc.player.getZ());
        return (float) Math.max(0, Math.min(1, (110 - d) / 60.0));
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.RenderFog e) {
        float f = factor();
        if (f <= 0 || FishCamera.active()) return;
        float far = 120f - 92f * f;                                                   // до ~28 блоков в самой деревне
        e.setNearPlaneDistance(0f);
        e.setFarPlaneDistance(Math.min(e.getFarPlaneDistance(), far));
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void color(ViewportEvent.ComputeFogColor e) {
        float f = factor();
        if (f <= 0 || FishCamera.active()) return;
        e.setRed(e.getRed() * (1 - 0.8f * f) + 0.10f * 0.8f * f);                      // тёмно-серый, чуть зеленоватый
        e.setGreen(e.getGreen() * (1 - 0.8f * f) + 0.11f * 0.8f * f);
        e.setBlue(e.getBlue() * (1 - 0.8f * f) + 0.10f * 0.8f * f);
    }
}
