package ru.dfcraft.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.DFcraft;
import ru.dfcraft.MathTutorEntity;

/**
 * Обычная гуманоидная модель 64x64. Раньше сюда добавлялись кубы «очки» и «учебник» с чужими UV —
 * они брали случайные пиксели скина и портили внешний вид; на готовых скинах они не нужны.
 */
public final class MathTutorModel extends HumanoidModel<MathTutorEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
        ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "math_tutor"), "main");

    public MathTutorModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        return LayerDefinition.create(mesh, 64, 64);
    }
}
