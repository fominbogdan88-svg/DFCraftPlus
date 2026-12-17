package ru.dfcraft.client;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.DFcraft;
import ru.dfcraft.DanilaEntity;

public final class DanilaRenderer extends HumanoidMobRenderer<DanilaEntity, PlayerModel<DanilaEntity>> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/entity/danila.png");

    public DanilaRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(DanilaEntity entity) {
        return TEXTURE;
    }
}
