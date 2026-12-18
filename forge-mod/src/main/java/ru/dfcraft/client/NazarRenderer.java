package ru.dfcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import ru.dfcraft.DFcraft;
import ru.dfcraft.NazarEntity;

/**
 * Батёк — кибер-медведь (не гуманоид), поэтому {@link MobRenderer} вместо HumanoidMobRenderer:
 * без брони и предметов в руках. Приманки-«медвежата» уменьшаются через атрибут SCALE,
 * ванильный рендерер применяет его сам.
 */
public final class NazarRenderer extends MobRenderer<NazarEntity, BatyokBearModel> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/entity/batyok_bear.png");
    private static final RenderType EMISSIVE = RenderType.eyes(ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/entity/batyok_bear_emissive.png"));

    public NazarRenderer(EntityRendererProvider.Context context) {
        super(context, new BatyokBearModel(context.bakeLayer(BatyokBearModel.LAYER_LOCATION)), 1.3f);
        this.addLayer(new EyesLayer<>(this) {
            @Override public RenderType renderType() { return EMISSIVE; }
        });
        // Позвоночный Сандевистан на спине — тот же, что у игрока (у Батька такой же чип).
        // Спина медведя шире человеческой, поэтому имплант отодвинут ещё на полпикселя и крепится к торсу.
        this.addLayer(new SandevistanBackLayer<NazarEntity, BatyokBearModel>(
            this, context.bakeLayer(SandevistanBackModel.LAYER), 0.5F / 16.0F, BatyokBearModel::torso));
    }

    @Override
    protected void scale(NazarEntity entity, PoseStack stack, float partialTick) {
        // в перегрузке и во время подготовки атаки Батёк «дышит» тяжелее
        if (entity.isOverclocked() || entity.isTelegraphing()) {
            float pulse = 1.0f + 0.025f * Mth.sin((entity.tickCount + partialTick) * 0.45f);
            stack.scale(pulse, pulse, pulse);
        }
    }

    @Override public ResourceLocation getTextureLocation(NazarEntity entity) { return TEXTURE; }
}
