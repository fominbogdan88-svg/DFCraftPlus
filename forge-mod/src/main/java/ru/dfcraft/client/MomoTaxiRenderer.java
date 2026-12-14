package ru.dfcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.MomoTaxiEntity;

public final class MomoTaxiRenderer extends MobRenderer<MomoTaxiEntity, MomoTaxiModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
        "dfcraft", "textures/entity/momo_taxi.png");

    public MomoTaxiRenderer(EntityRendererProvider.Context context) {
        super(context, new MomoTaxiModel(context.bakeLayer(MomoTaxiModel.LAYER_LOCATION)), 1.4F);
    }

    @Override protected void scale(MomoTaxiEntity entity, PoseStack stack, float partialTick) {
        // 1:1 scale so player sits cleanly inside the cabin behind the steering wheel.
    }

    @Override public ResourceLocation getTextureLocation(MomoTaxiEntity entity) { return TEXTURE; }
}
