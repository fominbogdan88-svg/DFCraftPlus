package ru.dfcraft.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.DFcraft;
import ru.dfcraft.MathTutorCatalog;
import ru.dfcraft.MathTutorEntity;

/** Репики используют три готовых скина: repik_a / repik_b / repik_c (textures/entity). */
public final class MathTutorRenderer extends HumanoidMobRenderer<MathTutorEntity, MathTutorModel> {
    private static final String[] SKINS = {"repik_a", "repik_b", "repik_c"};
    /**
     * Какой скин у какого репика (индекс = MathTutorCatalog.TUTORS):
     * мужчины (Виктор, Аркадий, Борис, Игорь, Дмитрий) — a/b, женщины (Галина, Елена, Тамара, Зинаида) — c.
     */
    private static final int[] SKIN_OF_TUTOR = {0, 2, 1, 2, 0, 2, 0, 2, 1};
    private static final ResourceLocation[] TEXTURES = new ResourceLocation[MathTutorCatalog.tutorCount()];

    static {
        for (int i = 0; i < TEXTURES.length; i++) {
            String skin = SKINS[SKIN_OF_TUTOR[i % SKIN_OF_TUTOR.length]];
            TEXTURES[i] = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/entity/" + skin + ".png");
        }
    }

    public MathTutorRenderer(EntityRendererProvider.Context context) {
        super(context, new MathTutorModel(context.bakeLayer(MathTutorModel.LAYER_LOCATION)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(MathTutorEntity entity) {
        return TEXTURES[Math.floorMod(entity.tutorType(), TEXTURES.length)];
    }
}
