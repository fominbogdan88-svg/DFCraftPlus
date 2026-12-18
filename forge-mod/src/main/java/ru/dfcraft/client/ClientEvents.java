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
import ru.dfcraft.ModEntities;

@Mod.EventBusSubscriber(modid = DFcraft.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() { }

    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.DI.get(), DiRenderer::new);
        event.registerEntityRenderer(ModEntities.NAZAR.get(), NazarRenderer::new);
        event.registerEntityRenderer(ModEntities.MOMO_TAXI.get(), GelikRenderer::new);
        event.registerEntityRenderer(ModEntities.KARINA.get(), KarinaRenderer::new);
        event.registerEntityRenderer(ModEntities.MOMO.get(), MomoRenderer::new);
        event.registerEntityRenderer(ModEntities.SON.get(), SonRenderer::new);
        event.registerEntityRenderer(ModEntities.MAMO.get(), MamoRenderer::new);
        event.registerEntityRenderer(ModEntities.CYBER_SCOOTER.get(), StuntScooterRenderer::new);
        event.registerEntityRenderer(ModEntities.MATH_TUTOR.get(), MathTutorRenderer::new);
        event.registerEntityRenderer(ModEntities.DANILA.get(), DanilaRenderer::new);
        event.registerEntityRenderer(ModEntities.SQUIRREL_MAN.get(), SquirrelManRenderer::new);
    }

    @SubscribeEvent public static void layerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(StuntScooterModel.LAYER_LOCATION, StuntScooterModel::createBodyLayer);
        event.registerLayerDefinition(BatyokBearModel.LAYER_LOCATION, BatyokBearModel::createBodyLayer);
        event.registerLayerDefinition(MathTutorModel.LAYER_LOCATION, MathTutorModel::createBodyLayer);
        event.registerLayerDefinition(SquirrelManModel.LAYER_LOCATION, SquirrelManModel::createBodyLayer);
        event.registerLayerDefinition(BellyLayer.LAYER, BellyLayer::createBodyLayer);
        event.registerLayerDefinition(BellyLayer.ARMOR_LAYER, BellyLayer::createArmorLayer);
        event.registerLayerDefinition(GelikModel.LAYER, GelikModel::createBodyLayer);
        event.registerLayerDefinition(SneakerArmorModel.LAYER, SneakerArmorModel::createBodyLayer);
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
        event.getLayeredDraw().add(ForgeLayeredDraw.VANILLA_ROOT,
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "drug_trip"),
            (graphics, deltaTracker) -> DrugTripFx.render(graphics));
        event.getLayeredDraw().add(ForgeLayeredDraw.VANILLA_ROOT,
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "fish_camera"),
            (graphics, deltaTracker) -> FishCamera.render(graphics));
        event.getLayeredDraw().add(ForgeLayeredDraw.VANILLA_ROOT,
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "black_flight"),
            (graphics, deltaTracker) -> BlackFlight.render(graphics));
    }
}
