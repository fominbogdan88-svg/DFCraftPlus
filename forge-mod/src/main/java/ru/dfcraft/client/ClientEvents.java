package ru.dfcraft.client;

import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.ForgeLayeredDraw;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;

@Mod.EventBusSubscriber(modid = DFcraft.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() { }

    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(DFcraft.DI.get(), DiRenderer::new);
        event.registerEntityRenderer(DFcraft.NAZAR.get(), NazarRenderer::new);
        event.registerEntityRenderer(DFcraft.MOMO_TAXI.get(), GelikRenderer::new);
        event.registerEntityRenderer(DFcraft.SPORTS_CAR.get(), FlagshipCarRenderer::new);
        event.registerEntityRenderer(DFcraft.KARINA.get(), KarinaRenderer::new);
        event.registerEntityRenderer(DFcraft.MOMO.get(), MomoRenderer::new);
        event.registerEntityRenderer(DFcraft.SON.get(), SonRenderer::new);
        event.registerEntityRenderer(DFcraft.MAMO.get(), MamoRenderer::new);
        event.registerEntityRenderer(DFcraft.CYBER_SCOOTER.get(), CyberScooterRenderer::new);
        event.registerEntityRenderer(DFcraft.MATH_TUTOR.get(), MathTutorRenderer::new);
        event.registerEntityRenderer(DFcraft.DANILA.get(), DanilaRenderer::new);
        event.registerEntityRenderer(DFcraft.SQUIRREL_MAN.get(), SquirrelManRenderer::new);
    }

    @SubscribeEvent public static void layerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(FlagshipCarModel.LAYER_LOCATION, FlagshipCarModel::createBodyLayer);
        event.registerLayerDefinition(CyberScooterModel.LAYER_LOCATION, CyberScooterModel::createBodyLayer);
        event.registerLayerDefinition(BatyokBossModel.LAYER_LOCATION, BatyokBossModel::createBodyLayer);
        event.registerLayerDefinition(MathTutorModel.LAYER_LOCATION, MathTutorModel::createBodyLayer);
        event.registerLayerDefinition(SquirrelManModel.LAYER_LOCATION, SquirrelManModel::createBodyLayer);
        event.registerLayerDefinition(BellyLayer.LAYER, BellyLayer::createBodyLayer);
        event.registerLayerDefinition(BellyLayer.ARMOR_LAYER, BellyLayer::createArmorLayer);
        event.registerLayerDefinition(GelikModel.LAYER, GelikModel::createBodyLayer);
    }

    @SubscribeEvent public static void addLayers(EntityRenderersEvent.AddLayers event) {
        // Fat mode belly: attach it to both player skin variants (default and slim).
        for (PlayerSkin.Model skin : event.getSkins()) {
            PlayerRenderer renderer = event.getPlayerSkin(skin);
            if (renderer != null) {
                renderer.addLayer(new BellyLayer(renderer,
                        event.getEntityModels().bakeLayer(BellyLayer.LAYER),
                        event.getEntityModels().bakeLayer(BellyLayer.ARMOR_LAYER)));
            }
        }
    }

    @SubscribeEvent public static void keyMappings(RegisterKeyMappingsEvent event) {
        event.register(VideoFeed.CLOSE_KEY);
        event.register(VideoFeed.SKIP_KEY);
        event.register(KarinaSignalClient.SIGNAL_KEY);
        event.register(CarClientController.HORN_KEY);
        event.register(CarClientController.LIGHTS_KEY);
        event.register(CarClientController.PHONE_KEY);
    }

    @SubscribeEvent public static void guiLayers(AddGuiOverlayLayersEvent event) {
        event.getLayeredDraw().add(ForgeLayeredDraw.VANILLA_ROOT,
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "dota_replay_video"),
            (graphics, deltaTracker) -> DotaVideoPlayer.render(graphics));
        event.getLayeredDraw().add(ForgeLayeredDraw.VANILLA_ROOT,
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "video_feed_windows"),
            (graphics, deltaTracker) -> VideoFeed.render(graphics));
        event.getLayeredDraw().add(ForgeLayeredDraw.VANILLA_ROOT,
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "lipstick_domain_alert"),
            (graphics, deltaTracker) -> LipstickAlert.render(graphics));
        event.getLayeredDraw().add(ForgeLayeredDraw.VANILLA_ROOT,
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "grey_hallucinations"),
            (graphics, deltaTracker) -> GreyWorldHallucinations.render(graphics));
        event.getLayeredDraw().add(ForgeLayeredDraw.VANILLA_ROOT,
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "nutrition_meters"),
            (graphics, deltaTracker) -> NutritionHud.render(graphics));
        event.getLayeredDraw().add(ForgeLayeredDraw.VANILLA_ROOT,
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "youth_hud"),
            (graphics, deltaTracker) -> YouthHud.render(graphics));
        event.getLayeredDraw().add(ForgeLayeredDraw.VANILLA_ROOT,
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "di_aftermath"),
            (graphics, deltaTracker) -> DiAftermath.render(graphics));
    }
}
