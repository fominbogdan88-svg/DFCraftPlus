package ru.dfcraft.client;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.CyberScooterEntity;
import ru.dfcraft.DFcraft;

public final class CyberScooterRenderer extends MobRenderer<CyberScooterEntity, CyberScooterModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
        DFcraft.ID, "textures/entity/cyber_scooter.png");
    private static final RenderType EMISSIVE = RenderType.eyes(ResourceLocation.fromNamespaceAndPath(
        DFcraft.ID, "textures/entity/cyber_scooter_emissive.png"));

    public CyberScooterRenderer(EntityRendererProvider.Context context) {
        super(context, new CyberScooterModel(context.bakeLayer(CyberScooterModel.LAYER_LOCATION)), 0.48F);
        this.addLayer(new EyesLayer<>(this) {
            @Override public RenderType renderType() { return EMISSIVE; }
        });
    }

    @Override public ResourceLocation getTextureLocation(CyberScooterEntity entity) { return TEXTURE; }
}
