package ru.dfcraft.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.DFcraft;
import ru.dfcraft.MathTutorCatalog;
import ru.dfcraft.MathTutorEntity;

public final class MathTutorRenderer extends HumanoidMobRenderer<MathTutorEntity, MathTutorModel> {
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[MathTutorCatalog.tutorCount()];

    static {
        for (int i = 0; i < TEXTURES.length; i++) {
            TEXTURES[i] = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/entity/tutor_" + i + ".png");
        }
    }

    public MathTutorRenderer(EntityRendererProvider.Context context) {
        super(context, new MathTutorModel(context.bakeLayer(MathTutorModel.LAYER_LOCATION)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(MathTutorEntity entity) {
        return TEXTURES[entity.tutorType()];
    }
}
