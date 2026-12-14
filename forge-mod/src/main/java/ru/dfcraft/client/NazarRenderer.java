package ru.dfcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import ru.dfcraft.DFcraft;
import ru.dfcraft.NazarEntity;

public final class NazarRenderer extends HumanoidMobRenderer<NazarEntity, BatyokBossModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/entity/batyok_boss.png");
    private static final RenderType EMISSIVE = RenderType.eyes(ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/entity/batyok_boss_emissive.png"));

    public NazarRenderer(EntityRendererProvider.Context context) {
        super(context, new BatyokBossModel(context.bakeLayer(BatyokBossModel.LAYER_LOCATION)), 1.0f);
        this.addLayer(new EyesLayer<>(this) {
            @Override public RenderType renderType() { return EMISSIVE; }
        });
    }

    @Override
    protected void scale(NazarEntity entity, PoseStack stack, float partialTick) {
        if (entity.isDecoy()) {
            stack.scale(1.1f, 1.1f, 1.1f);
            return;
        }
        float base = 1.95f;
        if (entity.isOverclocked() || entity.isTelegraphing()) {
            float pulse = 0.08f * Mth.sin((entity.tickCount + partialTick) * 0.45f);
            base += pulse;
        }
        stack.scale(base, base, base);
    }

    @Override public ResourceLocation getTextureLocation(NazarEntity entity) { return TEXTURE; }
}
