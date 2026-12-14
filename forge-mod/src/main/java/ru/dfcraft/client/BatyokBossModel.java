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
import ru.dfcraft.NazarEntity;

/** Muscular Dad ("Батёк") boss model with tracksuit shoulders, belt buckle, cyber visor, and dynamic swing animation. */
public final class BatyokBossModel extends HumanoidModel<NazarEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
        ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "batyok_boss"), "main");

    public BatyokBossModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(0.25F), 0.0F);
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.getChild("head");
        // Cyber visor ridge
        head.addOrReplaceChild("cyber_visor", CubeListBuilder.create().texOffs(24, 0)
            .addBox(-4.2F, -5.2F, -4.4F, 8.4F, 2.0F, 0.8F), PartPose.ZERO);

        PartDefinition body = root.getChild("body");
        // Gold chain / heavy belt buckle detail
        body.addOrReplaceChild("belt_buckle", CubeListBuilder.create().texOffs(20, 28)
            .addBox(-2.0F, 9.0F, -2.5F, 4.0F, 2.2F, 0.6F), PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(NazarEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        if (entity.isTelegraphing()) {
            float raise = -1.65F + 0.15F * Mth.sin(ageInTicks * 0.6F);
            rightArm.xRot = raise;
            leftArm.xRot = raise;
        }
    }
}
