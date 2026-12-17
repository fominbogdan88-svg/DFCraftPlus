package ru.dfcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.DFcraft;

/**
 * Позвоночный Сандевистан на спине игрока (как у Дэвида Мартинеса):
 * шейная пластина, 4 сегмента-позвонка с «крыльями» и болтами, соединители и шар в основании.
 *
 * ВАЖНО: все размеры заданы в УДВОЕННЫХ единицах (1 единица = 1/32 блока), поэтому слой
 * рендерится с poseStack.scale(0.5F) — см. SandevistanBackLayer. Это даёт текстуру вдвое
 * детальнее, чем у скина игрока. Координаты — от точки вращения части body (верх торса).
 * Тело игрока в этих единицах: x -8..8, y 0..24, z -4..4; спина — это z = +4.
 *
 * Раскладка текстуры 64x64 (u,v) — должна совпадать с scripts/gen-textures.mjs:
 *   шея 8x3x2 @(0,0)   позвонок 6x4x3 @(0,6)   соединитель 3x1x2 @(0,14)
 *   крылья 12x2x2 @(0,18)   болт 2x2x1 @(0,23)   шар 3x2x3 @(0,27)
 */
public final class SandevistanBackModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "sandevistan_back"), "main");

    public static final int SEGMENTS = 4;
    private final ModelPart back;

    public SandevistanBackModel(ModelPart root) {
        this.back = root.getChild("back");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        CubeListBuilder cubes = CubeListBuilder.create();
        // Шейная пластина (под затылком).
        cubes.texOffs(0, 0).addBox(-4.0F, 0.0F, 4.0F, 8.0F, 3.0F, 2.0F);
        for (int i = 0; i < SEGMENTS; i++) {
            float y = 3.0F + i * 5.0F;
            // «Крылья» кольца позвонка.
            cubes.texOffs(0, 18).addBox(-6.0F, y + 1.0F, 4.0F, 12.0F, 2.0F, 2.0F);
            // Сам позвонок.
            cubes.texOffs(0, 6).addBox(-3.0F, y, 4.0F, 6.0F, 4.0F, 3.0F);
            // Болты по бокам (торчат наружу).
            cubes.texOffs(0, 23).addBox(-6.0F, y + 1.0F, 6.0F, 2.0F, 2.0F, 1.0F);
            cubes.texOffs(0, 23).addBox(4.0F, y + 1.0F, 6.0F, 2.0F, 2.0F, 1.0F);
            // Соединитель к следующему позвонку.
            if (i < SEGMENTS - 1) {
                cubes.texOffs(0, 14).addBox(-1.5F, y + 4.0F, 4.0F, 3.0F, 1.0F, 2.0F);
            }
        }
        // Шар в основании позвоночника.
        cubes.texOffs(0, 27).addBox(-1.5F, 22.0F, 4.0F, 3.0F, 2.0F, 3.0F);

        // Смещение +0.6 по Z: чтобы не «тонуть» во втором слое куртки (он на z = 4.5 в этих единицах).
        root.addOrReplaceChild("back", cubes, PartPose.offset(0.0F, 0.0F, 0.6F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public void render(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        back.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
