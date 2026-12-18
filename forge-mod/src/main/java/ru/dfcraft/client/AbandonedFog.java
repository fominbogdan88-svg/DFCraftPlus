package ru.dfcraft.client;

import com.mojang.blaze3d.shaders.FogShape;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;

/** Пыльный закатный туман с ограниченной дальностью — только в Заброшенном мире. */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class AbandonedFog {
    private static final ResourceLocation WORLD = ResourceLocation.fromNamespaceAndPath("dfcraft", "abandoned_world");
    private AbandonedFog() { }
    private static boolean active() {
        var level = Minecraft.getInstance().level;
        return level != null && level.dimension().location().equals(WORLD);
    }
    @SubscribeEvent public static void color(ViewportEvent.ComputeFogColor e) {
        if (!active() || e.getCamera().getFluidInCamera() != FogType.NONE) return;
        e.setRed(0.42f); e.setGreen(0.36f); e.setBlue(0.32f);
    }
    @SubscribeEvent public static void fog(ViewportEvent.RenderFog e) {
        if (!active() || e.getType() != FogType.NONE) return;
        e.setNearPlaneDistance(6f);
        e.setFarPlaneDistance(Math.min(e.getFarPlaneDistance(), 72f));
        e.setFogShape(FogShape.SPHERE);
        e.setCanceled(true);
    }
}
