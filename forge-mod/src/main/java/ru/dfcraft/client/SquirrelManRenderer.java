package ru.dfcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.DFcraft;
import ru.dfcraft.SquirrelManEntity;

public final class SquirrelManRenderer extends HumanoidMobRenderer<SquirrelManEntity, SquirrelManModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
        DFcraft.ID, "textures/entity/squirrel_man.png");

    public SquirrelManRenderer(EntityRendererProvider.Context context) {
        super(context, new SquirrelManModel(context.bakeLayer(SquirrelManModel.LAYER_LOCATION)), 0.55F);
    }

    @Override
    protected void scale(SquirrelManEntity entity, PoseStack stack, float partialTick) {
        stack.scale(1.18F, 1.18F, 1.18F);
    }

    @Override
    public ResourceLocation getTextureLocation(SquirrelManEntity entity) {
        return TEXTURE;
    }
}
