package ru.dfcraft.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.AbstractCarEntity;
import ru.dfcraft.DFcraft;

/** Gelik taxi: single opaque pass over the banded 256x256 sheet. */
public final class GelikRenderer extends MobRenderer<AbstractCarEntity, GelikModel> {
    private static final ResourceLocation TEX =
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/entity/gelik.png");

    public GelikRenderer(EntityRendererProvider.Context context) {
        super(context, new GelikModel(context.bakeLayer(GelikModel.LAYER)), 1.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(AbstractCarEntity entity) {
        return TEX;
    }
}
