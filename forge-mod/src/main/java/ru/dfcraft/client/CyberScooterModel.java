package ru.dfcraft.client;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import ru.dfcraft.CyberScooterEntity;
import ru.dfcraft.DFcraft;

/** High-detail cyber electric scooter with twin suspension fork, brake discs, digital speedo pod, and neon rails. */
public final class CyberScooterModel extends HierarchicalModel<CyberScooterEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
        ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "cyber_scooter"), "main");

    private final ModelPart root;
    private final ModelPart frontWheel;
    private final ModelPart rearWheel;
    private final ModelPart stemGroup;

    public CyberScooterModel(ModelPart root) {
        this.root = root;
        this.frontWheel = root.getChild("front_wheel");
        this.rearWheel = root.getChild("rear_wheel");
        this.stemGroup = root.getChild("stem_group");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Grip-tape standing deck + beveled side rails + glowing neon underglow
        root.addOrReplaceChild("deck", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-3.4F, 19.2F, -7.5F, 6.8F, 1.6F, 16.0F), PartPose.ZERO);
        root.addOrReplaceChild("underglow", CubeListBuilder.create().texOffs(0, 18)
            .addBox(-3.6F, 20.6F, -7.0F, 7.2F, 0.7F, 15.0F), PartPose.ZERO);
        root.addOrReplaceChild("neck_gusset", CubeListBuilder.create().texOffs(44, 0)
            .addBox(-1.4F, 17.4F, -9.2F, 2.8F, 2.2F, 3.5F),
            PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.35F, 0.0F, 0.0F));
        root.addOrReplaceChild("rear_fender", CubeListBuilder.create().texOffs(28, 0)
            .addBox(-1.8F, 17.3F, 6.6F, 3.6F, 1.4F, 4.4F), PartPose.ZERO);
        root.addOrReplaceChild("rear_taillight", CubeListBuilder.create().texOffs(0, 54)
            .addBox(-1.2F, 17.6F, 10.8F, 2.4F, 0.9F, 0.5F), PartPose.ZERO);

        // Angled steering column, twin fork struts, T-bar handlebars, grips & digital speedo pod
        PartDefinition stem = root.addOrReplaceChild("stem_group", CubeListBuilder.create().texOffs(44, 0)
            .addBox(-1.0F, -14.2F, -1.0F, 2.0F, 14.5F, 2.0F)
            .addBox(-2.0F, -2.5F, -1.2F, 0.7F, 4.8F, 2.4F)
            .addBox(1.3F, -2.5F, -1.2F, 0.7F, 4.8F, 2.4F)
            .addBox(-5.8F, -15.0F, -0.9F, 11.6F, 1.4F, 1.8F),
            PartPose.offsetAndRotation(0.0F, 19.3F, -7.2F, 0.19F, 0.0F, 0.0F));
        stem.addOrReplaceChild("speedo_pod", CubeListBuilder.create().texOffs(0, 54)
            .addBox(-1.8F, -15.6F, -2.0F, 3.6F, 1.4F, 2.2F), PartPose.ZERO);
        stem.addOrReplaceChild("headlight", CubeListBuilder.create().texOffs(0, 54)
            .addBox(-1.4F, -13.4F, -2.1F, 2.8F, 1.6F, 1.2F), PartPose.ZERO);
        stem.addOrReplaceChild("grip_l", CubeListBuilder.create().texOffs(44, 18)
            .addBox(-7.4F, -15.2F, -1.1F, 2.2F, 1.8F, 2.2F), PartPose.ZERO);
        stem.addOrReplaceChild("grip_r", CubeListBuilder.create().texOffs(44, 18)
            .addBox(5.2F, -15.2F, -1.1F, 2.2F, 1.8F, 2.2F), PartPose.ZERO);

        // Front & Rear tires with cyan rim hubs
        CubeListBuilder wheelBox = CubeListBuilder.create().texOffs(0, 34)
            .addBox(-1.2F, -2.6F, -2.6F, 2.4F, 5.2F, 5.2F);
        root.addOrReplaceChild("front_wheel", wheelBox, PartPose.offset(0.0F, 21.4F, -8.8F));
        root.addOrReplaceChild("rear_wheel", wheelBox, PartPose.offset(0.0F, 21.4F, 8.6F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(CyberScooterEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        float spin = limbSwing * 2.1F;
        frontWheel.xRot = spin;
        rearWheel.xRot = spin;
        float steer = Mth.clamp(netHeadYaw * Mth.DEG_TO_RAD * 0.42F, -0.38F, 0.38F);
        stemGroup.yRot = steer;
        frontWheel.yRot = steer;
    }

    @Override public ModelPart root() { return root; }
}
