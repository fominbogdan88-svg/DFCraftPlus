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
import ru.dfcraft.AbstractCarEntity;
import ru.dfcraft.DFcraft;

/**
 * Gelik (G-Wagon style) taxi body. One 256x256 sheet split into horizontal bands:
 * 0-71 paint, 72-143 glass, 144-191 chrome, 192-215 wing feathers, 216-239 tyres, 240-255 lamps.
 */
public final class GelikModel extends HierarchicalModel<AbstractCarEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "gelik"), "main");

    private final ModelPart root;
    private final ModelPart bodyGroup;
    private final ModelPart glassGroup;
    private final ModelPart wingL;
    private final ModelPart wingR;
    private final ModelPart wheelFL;
    private final ModelPart wheelFR;
    private final ModelPart wheelRL;
    private final ModelPart wheelRR;

    public GelikModel(ModelPart root) {
        this.root = root;
        this.bodyGroup = root.getChild("body_group");
        this.glassGroup = bodyGroup.getChild("glass_group");
        this.wingL = bodyGroup.getChild("wing_l");
        this.wingR = bodyGroup.getChild("wing_r");
        this.wheelFL = root.getChild("wheel_fl");
        this.wheelFR = root.getChild("wheel_fr");
        this.wheelRL = root.getChild("wheel_rl");
        this.wheelRR = root.getChild("wheel_rr");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition body = root.addOrReplaceChild("body_group",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-14.0F, -6.0F, -30.0F, 28.0F, 12.0F, 60.0F)
                        .texOffs(0, 144).addBox(-13.0F, -3.0F, -34.0F, 26.0F, 7.0F, 3.0F)
                        .texOffs(0, 144).addBox(-13.0F, -3.0F, 30.0F, 26.0F, 7.0F, 3.0F),
                PartPose.offset(0.0F, 12.0F, 0.0F));
        body.addOrReplaceChild("glass_group",
                CubeListBuilder.create().texOffs(0, 72).addBox(-11.0F, -5.0F, -18.0F, 22.0F, 10.0F, 34.0F),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("wing_l",
                CubeListBuilder.create().texOffs(0, 192).addBox(0.0F, -5.0F, 0.0F, 5.0F, 5.0F, 16.0F),
                PartPose.offset(13.0F, 0.0F, 12.0F));
        body.addOrReplaceChild("wing_r",
                CubeListBuilder.create().texOffs(0, 192).addBox(-5.0F, -5.0F, 0.0F, 5.0F, 5.0F, 16.0F),
                PartPose.offset(-13.0F, 0.0F, 12.0F));
        body.addOrReplaceChild("lamp_l",
                CubeListBuilder.create().texOffs(0, 240).addBox(0.0F, 0.0F, 0.0F, 10.0F, 4.0F, 1.0F),
                PartPose.offset(-12.0F, -4.0F, -31.0F));
        body.addOrReplaceChild("lamp_r",
                CubeListBuilder.create().texOffs(0, 240).addBox(0.0F, 0.0F, 0.0F, 10.0F, 4.0F, 1.0F),
                PartPose.offset(2.0F, -4.0F, -31.0F));

        CubeListBuilder tyre = CubeListBuilder.create()
                .texOffs(0, 216).addBox(-2.5F, -5.0F, -5.0F, 5.0F, 10.0F, 10.0F);
        root.addOrReplaceChild("wheel_fl", tyre, PartPose.offset(-14.5F, 19.0F, -18.0F));
        root.addOrReplaceChild("wheel_fr", tyre, PartPose.offset(14.5F, 19.0F, -18.0F));
        root.addOrReplaceChild("wheel_rl", tyre, PartPose.offset(-14.5F, 19.0F, 17.0F));
        root.addOrReplaceChild("wheel_rr", tyre, PartPose.offset(14.5F, 19.0F, 17.0F));

        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(AbstractCarEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        float spin = entity.clientWheelSpin;
        wheelFL.xRot = spin;
        wheelFR.xRot = spin;
        wheelRL.xRot = spin;
        wheelRR.xRot = spin;

        float steer = entity.steerAngle();
        wheelFL.yRot = steer;
        wheelFR.yRot = steer;

        bodyGroup.xRot = entity.suspensionPitch();
        bodyGroup.zRot = entity.suspensionRoll();
        glassGroup.visible = true;
        wingL.visible = true;
        wingR.visible = true;
    }
}
