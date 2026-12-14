package ru.dfcraft.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.DFcraft;
import ru.dfcraft.MathTutorEntity;

/** Humanoid math tutor model with glasses rim and math textbook accessory. */
public final class MathTutorModel extends HumanoidModel<MathTutorEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
        ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "math_tutor"), "main");

    public MathTutorModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition head = mesh.getRoot().getChild("head");
        // 3D glasses frame on face
        head.addOrReplaceChild("glasses_bridge", CubeListBuilder.create().texOffs(24, 0)
            .addBox(-3.5F, -4.5F, -4.35F, 7.0F, 1.5F, 0.5F), PartPose.ZERO);
        // Math book held in right arm
        PartDefinition rArm = mesh.getRoot().getChild("right_arm");
        rArm.addOrReplaceChild("textbook", CubeListBuilder.create().texOffs(28, 32)
            .addBox(-2.0F, 8.0F, -4.5F, 4.0F, 5.0F, 1.2F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }
}
