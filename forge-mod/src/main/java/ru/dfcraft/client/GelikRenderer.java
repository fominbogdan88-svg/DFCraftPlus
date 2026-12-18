package ru.dfcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.AbstractCarEntity;
import ru.dfcraft.DFcraft;

/**
 * Gelik: кузов непрозрачный, стёкла тонированные (alpha в gelik.png) — один проход entityTranslucent.
 * Поверх рисуются «светящиеся» слои (фары, стопы, поворотники) через RenderType.eyes: они не зависят
 * от освещения мира, поэтому ночью фары действительно горят.
 */
public final class GelikRenderer extends MobRenderer<AbstractCarEntity, GelikModel> {
    private static final ResourceLocation TEX = tex("gelik");
    private static final ResourceLocation GLOW_HEAD = tex("gelik_glow_head");
    private static final ResourceLocation GLOW_TAIL = tex("gelik_glow_tail");
    private static final ResourceLocation GLOW_AMBER_L = tex("gelik_glow_amber_l");
    private static final ResourceLocation GLOW_AMBER_R = tex("gelik_glow_amber_r");

    private static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/entity/" + name + ".png");
    }

    public GelikRenderer(EntityRendererProvider.Context context) {
        super(context, new GelikModel(context.bakeLayer(GelikModel.LAYER)), 2.0F);
        addLayer(new GlowLayer(this));
    }

    /** Модель нарисована в 1/32 блока — возвращаем нормальный размер. */
    @Override
    protected void scale(AbstractCarEntity entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(GelikModel.MODEL_SCALE, GelikModel.MODEL_SCALE, GelikModel.MODEL_SCALE);
    }

    @Override
    protected RenderType getRenderType(AbstractCarEntity entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        return bodyVisible ? RenderType.entityTranslucent(TEX) : super.getRenderType(entity, bodyVisible, translucent, glowing);
    }

    @Override
    public ResourceLocation getTextureLocation(AbstractCarEntity entity) {
        return TEX;
    }

    private static final class GlowLayer extends RenderLayer<AbstractCarEntity, GelikModel> {
        GlowLayer(RenderLayerParent<AbstractCarEntity, GelikModel> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractCarEntity car,
                           float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                           float netHeadYaw, float headPitch) {
            if (car.isInvisible()) return;
            boolean lights = car.headlightsOn();
            if (lights) glow(poseStack, buffer, GLOW_HEAD, 255);
            if (car.isBraking()) glow(poseStack, buffer, GLOW_TAIL, 255);
            else if (lights) glow(poseStack, buffer, GLOW_TAIL, 110);

            // поворотники: -1 левый, 1 правый, 2 аварийка (по значению TURN_SIGNAL в AbstractCarEntity)
            int sig = car.turnSignal();
            if (sig != 0 && (car.tickCount / 8) % 2 == 0) {
                if (sig == -1 || sig == 2) glow(poseStack, buffer, GLOW_AMBER_L, 255);
                if (sig == 1 || sig == 2) glow(poseStack, buffer, GLOW_AMBER_R, 255);
            }
        }

        private void glow(PoseStack poseStack, MultiBufferSource buffer, ResourceLocation tex, int v) {
            int argb = 0xFF000000 | (v << 16) | (v << 8) | v;
            getParentModel().renderToBuffer(poseStack, buffer.getBuffer(RenderType.eyes(tex)),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, argb);
        }
    }
}
