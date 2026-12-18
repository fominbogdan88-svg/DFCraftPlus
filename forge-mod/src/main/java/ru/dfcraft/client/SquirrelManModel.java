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

/**
 * Человек в костюме белки: уши, мордочка с носом и пушистый хвост из трёх сегментов (S-изгиб, виляет).
 * UV совпадают с tools/gen_assets.py (squirrel_man.png): уши (0,48), морда (0,55), нос (48,48),
 * хвост (0,32) / (20,32) / (44,32).
 */
public final class SquirrelManModel extends HumanoidModel<SquirrelManEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
        ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "squirrel_man"), "main");

    private final ModelPart earL, earR, tail1, tail2, tail3;

    public SquirrelManModel(ModelPart root) {
        super(root);
        ModelPart head = root.getChild("head");
        this.earL = head.getChild("ear_l");
        this.earR = head.getChild("ear_r");
        this.tail1 = root.getChild("body").getChild("tail_1");
        this.tail2 = tail1.getChild("tail_2");
        this.tail3 = tail2.getChild("tail_3");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition head = mesh.getRoot().getChild("head");
        head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(0, 48)
            .addBox(0.0F, -5.0F, -1.0F, 3.0F, 5.0F, 2.0F), PartPose.offsetAndRotation(1.0F, -7.5F, 0.0F, 0.0F, 0.0F, 0.18F));
        head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(0, 48)
            .addBox(-3.0F, -5.0F, -1.0F, 3.0F, 5.0F, 2.0F), PartPose.offsetAndRotation(-1.0F, -7.5F, 0.0F, 0.0F, 0.0F, -0.18F));
        head.addOrReplaceChild("snout", CubeListBuilder.create().texOffs(0, 55)
            .addBox(-2.0F, -3.0F, -7.0F, 4.0F, 3.0F, 3.0F), PartPose.ZERO);
        head.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(48, 48)
            .addBox(-1.0F, -3.5F, -7.5F, 2.0F, 1.0F, 1.0F), PartPose.ZERO);

        PartDefinition body = mesh.getRoot().getChild("body");
        PartDefinition t1 = body.addOrReplaceChild("tail_1", CubeListBuilder.create().texOffs(0, 32)
            .addBox(-2.5F, -8.0F, -2.5F, 5.0F, 8.0F, 5.0F),
            PartPose.offsetAndRotation(0.0F, 11.0F, 4.0F, -0.55F, 0.0F, 0.0F));
        PartDefinition t2 = t1.addOrReplaceChild("tail_2", CubeListBuilder.create().texOffs(20, 32)
            .addBox(-3.0F, -8.0F, -3.0F, 6.0F, 8.0F, 6.0F),
            PartPose.offsetAndRotation(0.0F, -7.0F, 0.0F, 0.55F, 0.0F, 0.0F));
        t2.addOrReplaceChild("tail_3", CubeListBuilder.create().texOffs(44, 32)
            .addBox(-2.5F, -7.0F, -2.5F, 5.0F, 7.0F, 5.0F),
            PartPose.offsetAndRotation(0.0F, -7.0F, 0.0F, 0.75F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(SquirrelManEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        float sway = Mth.sin(ageInTicks * 0.18F);
        tail1.xRot = -0.55F + Mth.cos(ageInTicks * 0.12F) * 0.06F;
        tail1.zRot = sway * 0.10F;
        tail2.zRot = sway * 0.16F;
        tail3.zRot = sway * 0.24F;
        earL.zRot = 0.18F + Mth.sin(ageInTicks * 0.31F) * 0.05F;
        earR.zRot = -0.18F - Mth.sin(ageInTicks * 0.31F + 1.0F) * 0.05F;
    }
}
