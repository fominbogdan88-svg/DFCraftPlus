package ru.dfcraft.client;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.AbstractCarEntity;
import ru.dfcraft.DFcraft;

/** Gelik taxi: один проход entityTranslucent — кузов непрозрачный, стёкла тонированные (alpha в gelik.png). */
public final class GelikRenderer extends MobRenderer<AbstractCarEntity, GelikModel> {
    private static final ResourceLocation TEX =
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/entity/gelik.png");

    public GelikRenderer(EntityRendererProvider.Context context) {
        super(context, new GelikModel(context.bakeLayer(GelikModel.LAYER)), 1.5F);
    }

    @Override
    protected RenderType getRenderType(AbstractCarEntity entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        return bodyVisible ? RenderType.entityTranslucent(TEX) : super.getRenderType(entity, bodyVisible, translucent, glowing);
    }

    @Override
    public ResourceLocation getTextureLocation(AbstractCarEntity entity) {
        return TEX;
    }
}
