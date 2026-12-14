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

/** Detailed 3D electric scooter model with neon deck rail, angled stem, T-bar handlebars, and spinning wheels. */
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

        // Standing deck + neon underglow strip
        root.addOrReplaceChild("deck", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-3.0F, 19.5F, -7.0F, 6.0F, 1.5F, 15.0F), PartPose.ZERO);
        root.addOrReplaceChild("underglow", CubeListBuilder.create().texOffs(0, 18)
            .addBox(-3.2F, 20.6F, -6.5F, 6.4F, 0.8F, 14.0F), PartPose.ZERO);
        root.addOrReplaceChild("rear_fender", CubeListBuilder.create().texOffs(28, 0)
            .addBox(-1.8F, 17.5F, 6.5F, 3.6F, 1.5F, 4.0F), PartPose.ZERO);

        // Angled steering stem + T-bar handlebars + LED headlight
        PartDefinition stem = root.addOrReplaceChild("stem_group", CubeListBuilder.create().texOffs(44, 0)
            .addBox(-1.0F, -14.0F, -1.0F, 2.0F, 14.0F, 2.0F)
            .addBox(-5.5F, -15.0F, -1.0F, 11.0F, 1.5F, 2.0F)
            .addBox(-1.5F, -13.5F, -2.0F, 3.0F, 2.0F, 1.5F),
            PartPose.offsetAndRotation(0.0F, 19.5F, -7.0F, 0.18F, 0.0F, 0.0F));
        stem.addOrReplaceChild("grip_l", CubeListBuilder.create().texOffs(44, 18)
            .addBox(-6.5F, -15.2F, -1.2F, 2.0F, 2.0F, 2.4F), PartPose.ZERO);
        stem.addOrReplaceChild("grip_r", CubeListBuilder.create().texOffs(44, 18)
            .addBox(4.5F, -15.2F, -1.2F, 2.0F, 2.0F, 2.4F), PartPose.ZERO);

        // Front & Rear wheels
        CubeListBuilder wheelBox = CubeListBuilder.create().texOffs(0, 34)
            .addBox(-1.2F, -2.5F, -2.5F, 2.4F, 5.0F, 5.0F);
        root.addOrReplaceChild("front_wheel", wheelBox, PartPose.offset(0.0F, 21.5F, -8.5F));
        root.addOrReplaceChild("rear_wheel", wheelBox, PartPose.offset(0.0F, 21.5F, 8.5F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(CyberScooterEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        float spin = limbSwing * 2.0F;
        frontWheel.xRot = spin;
        rearWheel.xRot = spin;
        float steer = Mth.clamp(netHeadYaw * Mth.DEG_TO_RAD * 0.4F, -0.35F, 0.35F);
        stemGroup.yRot = steer;
        frontWheel.yRot = steer;
    }

    @Override public ModelPart root() { return root; }
}
