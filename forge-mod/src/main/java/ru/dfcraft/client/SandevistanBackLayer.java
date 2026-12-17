package ru.dfcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.event.EntityRenderersEvent;
import ru.dfcraft.DFcraft;
import ru.dfcraft.SandevistanService;

/**
 * Рисует позвоночный Сандевистан на спине игрока (тело = body, поэтому он
 * двигается вместе с корпусом, приседанием и поворотом).
 * Два прохода: тёмный металл (с освещением мира) + светящиеся индикаторы (eyes, всегда яркие).
 * Покой — тусклый зелёный; активен — яркий бирюзовый с пульсацией.
 */
public final class SandevistanBackLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation BACK_TEX = ResourceLocation.fromNamespaceAndPath(
            DFcraft.ID, "textures/entity/sandevistan_back.png");
    private static final ResourceLocation GLOW_TEX = ResourceLocation.fromNamespaceAndPath(
            DFcraft.ID, "textures/entity/sandevistan_back_glow.png");

    private final SandevistanBackModel model;

    public SandevistanBackLayer(PlayerRenderer parent, ModelPart bakedLayer) {
        super(parent);
        this.model = new SandevistanBackModel(bakedLayer);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractClientPlayer entity,
                       float limbSwing, float limbSwingAmount, float partialTick,
                       float ageInTick, float netHeadYaw, float headPitch) {
        if (entity.isInvisible() || !SandevistanService.isInstalled(entity)) {
            return;
        }
        boolean active = SandevistanService.hasSand(entity);
        float t = entity.tickCount + partialTick;
        float pulse = active ? 0.80F + 0.20F * Mth.sin(t * 0.9F) : 0.40F + 0.10F * Mth.sin(t * 0.12F);

        int glowColor;
        if (active) { // бирюзово-белый
            glowColor = argb(255, 0.55F * pulse, 1.0F * pulse, 0.95F * pulse);
        } else {      // тусклый зелёный как у Дэвида
            glowColor = argb(255, 0.50F * pulse, 1.0F * pulse, 0.30F * pulse);
        }

        poseStack.pushPose();
        getParentModel().body.translateAndRotate(poseStack); // следуем за торсом
        poseStack.scale(0.5F, 0.5F, 0.5F);                   // модель в удвоенных единицах

        VertexConsumer base = buffer.getBuffer(RenderType.entityCutoutNoCull(BACK_TEX));
        model.render(poseStack, base, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);

        VertexConsumer glow = buffer.getBuffer(RenderType.eyes(GLOW_TEX));
        model.render(poseStack, glow, 0xF000F0, OverlayTexture.NO_OVERLAY, glowColor);
        poseStack.popPose();
    }

    private static int argb(int a, float r, float g, float b) {
        int ri = Mth.clamp((int) (r * 255.0F), 0, 255);
        int gi = Mth.clamp((int) (g * 255.0F), 0, 255);
        int bi = Mth.clamp((int) (b * 255.0F), 0, 255);
        return (a << 24) | (ri << 16) | (gi << 8) | bi;
    }

    /** Вызывается из EntityRenderersEvent.AddLayers: добавляет слой к обоим скинам (default/slim). */
    public static void addToSkins(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            EntityRenderer<?> renderer = event.getPlayerSkin(skin);
            if (renderer instanceof PlayerRenderer playerRenderer) {
                playerRenderer.addLayer(new SandevistanBackLayer(
                        playerRenderer, event.getEntityModels().bakeLayer(SandevistanBackModel.LAYER)));
            }
        }
    }
}
