package ru.dfcraft.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.CyberScooterEntity;
import ru.dfcraft.DFcraft;

/** Рендер трюкового самоката «PRO 2025» (текстура: textures/entity/stunt_scooter.png). */
public final class StuntScooterRenderer extends MobRenderer<CyberScooterEntity, StuntScooterModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
        DFcraft.ID, "textures/entity/stunt_scooter.png");

    public StuntScooterRenderer(EntityRendererProvider.Context context) {
        super(context, new StuntScooterModel(context.bakeLayer(StuntScooterModel.LAYER_LOCATION)), 0.42F);
    }

    @Override public ResourceLocation getTextureLocation(CyberScooterEntity entity) { return TEXTURE; }
}
