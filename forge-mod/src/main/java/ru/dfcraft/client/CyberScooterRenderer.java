package ru.dfcraft.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.CyberScooterEntity;
import ru.dfcraft.DFcraft;

public final class CyberScooterRenderer extends MobRenderer<CyberScooterEntity, CyberScooterModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
        DFcraft.ID, "textures/entity/cyber_scooter.png");

    public CyberScooterRenderer(EntityRendererProvider.Context context) {
        super(context, new CyberScooterModel(context.bakeLayer(CyberScooterModel.LAYER_LOCATION)), 0.45F);
    }

    @Override public ResourceLocation getTextureLocation(CyberScooterEntity entity) { return TEXTURE; }
}
