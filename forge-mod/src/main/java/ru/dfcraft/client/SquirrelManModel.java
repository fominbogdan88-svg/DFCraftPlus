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
import net.minecraft.util.Mth;
import ru.dfcraft.DFcraft;
import ru.dfcraft.SquirrelManEntity;

/** Man in a Squirrel Mascot Suit model with oversized head, ears, snout, and articulated bushy tail. */
public final class SquirrelManModel extends HumanoidModel<SquirrelManEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
        ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "squirrel_man"), "main");

    private final ModelPart tailBase;
    private final ModelPart tailTip;

    public SquirrelManModel(ModelPart root) {
        super(root);
        ModelPart body = root.getChild("body");
        this.tailBase = body.getChild("tail_base");
        this.tailTip = tailBase.getChild("tail_tip");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition head = mesh.getRoot().getChild("head");
        head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(48, 32)
            .addBox(-4.2F, -11.5F, -1.0F, 2.5F, 4.0F, 2.0F), PartPose.ZERO);
        head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(48, 32)
            .addBox(1.7F, -11.5F, -1.0F, 2.5F, 4.0F, 2.0F), PartPose.ZERO);
        head.addOrReplaceChild("snout", CubeListBuilder.create().texOffs(20, 20)
            .addBox(-2.0F, -3.0F, -5.5F, 4.0F, 2.6F, 2.0F), PartPose.ZERO);

        PartDefinition body = mesh.getRoot().getChild("body");
        PartDefinition tailBase = body.addOrReplaceChild("tail_base", CubeListBuilder.create().texOffs(48, 32)
            .addBox(-2.8F, -9.0F, 1.5F, 5.6F, 11.0F, 5.2F),
            PartPose.offsetAndRotation(0.0F, 9.5F, 2.2F, -0.45F, 0.0F, 0.0F));
        tailBase.addOrReplaceChild("tail_tip", CubeListBuilder.create().texOffs(48, 32)
            .addBox(-3.2F, -8.0F, -0.5F, 6.4F, 8.0F, 6.0F),
            PartPose.offsetAndRotation(0.0F, -9.0F, 1.2F, 0.35F, 0.0F, 0.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(SquirrelManEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        tailBase.yRot = Mth.sin(ageInTicks * 0.28F) * 0.28F;
        tailTip.xRot = 0.35F + Mth.cos(ageInTicks * 0.25F) * 0.18F;
    }
}
