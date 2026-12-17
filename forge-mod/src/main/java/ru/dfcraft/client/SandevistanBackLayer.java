package ru.dfcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.EntityRenderersEvent;
import ru.dfcraft.DFcraft;
import ru.dfcraft.SandevistanService;

/** Renders the Sandevistan shell on the back of every player skin that has it installed. */
public final class SandevistanBackLayer extends net.minecraft.client.renderer.entity.layers.RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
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
        if (!SandevistanService.isInstalled(entity)) {
            return;
        }
        poseStack.pushPose();
        ModelPart body = getParentModel().body;
        body.translateAndRotate(poseStack);
        VertexConsumer base = buffer.getBuffer(RenderType.entityTranslucent(BACK_TEX));
        model.render(poseStack, base, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        VertexConsumer glow = buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW_TEX));
        model.render(poseStack, glow, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        poseStack.popPose();
    }

    /** Register on {@link EntityRenderersEvent.AddLayers} for every skin. */
    public static void addToSkins(EntityRenderersEvent.AddLayers event) {
        for (net.minecraft.client.resources.PlayerSkin.Model skin : event.getSkins()) {
            if (event.getPlayerSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new SandevistanBackLayer(renderer, event.getContext().bakeLayer(SandevistanBackModel.LAYER)));
            }
        }
    }
}
