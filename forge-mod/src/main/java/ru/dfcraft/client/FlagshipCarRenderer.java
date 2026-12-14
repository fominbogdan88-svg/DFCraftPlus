package ru.dfcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.AbstractCarEntity;
import ru.dfcraft.DFcraft;

/** Renders both SportsCarEntity and MomoTaxiEntity with opaque body, translucent tinted glass, and emissive lights. */
public final class FlagshipCarRenderer extends MobRenderer<AbstractCarEntity, FlagshipCarModel> {
    private static final ResourceLocation TEX_SPORT = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/entity/car_sport.png");
    private static final ResourceLocation TEX_TAXI = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/entity/car_taxi.png");
    private static final ResourceLocation EM_SPORT = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/entity/car_sport_emissive.png");
    private static final ResourceLocation EM_TAXI = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/entity/car_taxi_emissive.png");

    public FlagshipCarRenderer(EntityRendererProvider.Context context) {
        super(context, new FlagshipCarModel(context.bakeLayer(FlagshipCarModel.LAYER_LOCATION)), 1.55F);

        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffer, int packedLight, AbstractCarEntity entity,
                               float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
                               float netHeadYaw, float headPitch) {
                pose.pushPose();
                ResourceLocation tex = getTextureLocation(entity);
                getParentModel().renderGlassPass(pose, buffer.getBuffer(RenderType.entityTranslucent(tex)),
                    packedLight, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        });

        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffer, int packedLight, AbstractCarEntity entity,
                               float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
                               float netHeadYaw, float headPitch) {
                pose.pushPose();
                ResourceLocation em = entity.isTaxiVariant() ? EM_TAXI : EM_SPORT;
                getParentModel().renderEmissivePass(pose, buffer.getBuffer(RenderType.eyes(em)),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, entity);
                pose.popPose();
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(AbstractCarEntity entity) {
        return entity.isTaxiVariant() ? TEX_TAXI : TEX_SPORT;
    }
}
