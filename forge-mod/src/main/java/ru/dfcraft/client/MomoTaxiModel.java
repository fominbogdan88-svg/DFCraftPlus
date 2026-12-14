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
import ru.dfcraft.DFcraft;
import ru.dfcraft.MomoTaxiEntity;

/** Detailed open-window coupe taxi model with cabin seats, steering wheel, spoiler, lights, and spinning wheels. */
public final class MomoTaxiModel extends HierarchicalModel<MomoTaxiEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
        ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "momo_taxi"), "main");

    private final ModelPart root;
    private final ModelPart wheelFL;
    private final ModelPart wheelFR;
    private final ModelPart wheelRL;
    private final ModelPart wheelRR;
    private final ModelPart steeringWheel;

    public MomoTaxiModel(ModelPart root) {
        this.root = root;
        this.wheelFL = root.getChild("wheel_fl");
        this.wheelFR = root.getChild("wheel_fr");
        this.wheelRL = root.getChild("wheel_rl");
        this.wheelRR = root.getChild("wheel_rr");
        this.steeringWheel = root.getChild("steering_wheel");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Chassis & Bumpers
        root.addOrReplaceChild("chassis_floor", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-15.0F, 17.0F, -28.0F, 30.0F, 3.0F, 56.0F), PartPose.ZERO);
        root.addOrReplaceChild("front_bumper", CubeListBuilder.create().texOffs(92, 99)
            .addBox(-16.0F, 16.0F, -31.0F, 32.0F, 4.0F, 4.0F), PartPose.ZERO);
        root.addOrReplaceChild("rear_bumper", CubeListBuilder.create().texOffs(92, 99)
            .addBox(-16.0F, 16.0F, 27.0F, 32.0F, 4.0F, 4.0F), PartPose.ZERO);

        // Front hood, grille & headlights
        root.addOrReplaceChild("hood", CubeListBuilder.create().texOffs(0, 60)
            .addBox(-15.0F, 11.0F, -28.0F, 30.0F, 6.0F, 18.0F), PartPose.ZERO);
        root.addOrReplaceChild("front_grille", CubeListBuilder.create().texOffs(92, 114)
            .addBox(-10.0F, 13.0F, -29.0F, 20.0F, 4.0F, 1.0F), PartPose.ZERO);
        root.addOrReplaceChild("headlight_l", CubeListBuilder.create().texOffs(136, 114)
            .addBox(-14.0F, 12.0F, -29.0F, 5.0F, 3.0F, 1.0F), PartPose.ZERO);
        root.addOrReplaceChild("headlight_r", CubeListBuilder.create().texOffs(136, 114)
            .addBox(9.0F, 12.0F, -29.0F, 5.0F, 3.0F, 1.0F), PartPose.ZERO);

        // Doors & Side mirrors
        root.addOrReplaceChild("cabin_left_door", CubeListBuilder.create().texOffs(173, 0)
            .addBox(-16.0F, 9.0F, -10.0F, 2.0F, 9.0F, 24.0F), PartPose.ZERO);
        root.addOrReplaceChild("cabin_right_door", CubeListBuilder.create().texOffs(173, 0)
            .addBox(14.0F, 9.0F, -10.0F, 2.0F, 9.0F, 24.0F), PartPose.ZERO);
        root.addOrReplaceChild("mirror_l", CubeListBuilder.create().texOffs(226, 25)
            .addBox(-19.0F, 9.0F, -8.0F, 3.0F, 2.0F, 3.0F), PartPose.ZERO);
        root.addOrReplaceChild("mirror_r", CubeListBuilder.create().texOffs(226, 25)
            .addBox(16.0F, 9.0F, -8.0F, 3.0F, 2.0F, 3.0F), PartPose.ZERO);

        // Interior: dashboard, driver/passenger bucket seats & steering wheel
        root.addOrReplaceChild("dashboard", CubeListBuilder.create().texOffs(92, 85)
            .addBox(-14.0F, 9.0F, -11.0F, 28.0F, 8.0F, 5.0F), PartPose.ZERO);

        PartDefinition steering = root.addOrReplaceChild("steering_wheel", CubeListBuilder.create().texOffs(226, 16)
            .addBox(-0.5F, -0.5F, -3.5F, 1.0F, 1.0F, 4.0F)
            .addBox(-3.0F, -3.0F, 0.0F, 6.0F, 1.0F, 1.0F)
            .addBox(-3.0F, 2.0F, 0.0F, 6.0F, 1.0F, 1.0F)
            .addBox(-3.0F, -2.0F, 0.0F, 1.0F, 4.0F, 1.0F)
            .addBox(2.0F, -2.0F, 0.0F, 1.0F, 4.0F, 1.0F),
            PartPose.offsetAndRotation(-5.5F, 10.5F, -5.0F, -0.35F, 0.0F, 0.0F));

        root.addOrReplaceChild("driver_seat_base", CubeListBuilder.create().texOffs(160, 85)
            .addBox(-11.0F, 14.0F, -2.0F, 10.0F, 3.0F, 10.0F), PartPose.ZERO);
        root.addOrReplaceChild("driver_seat_back", CubeListBuilder.create().texOffs(165, 99)
            .addBox(-11.0F, 4.0F, 6.0F, 10.0F, 11.0F, 3.0F), PartPose.ZERO);
        root.addOrReplaceChild("driver_headrest", CubeListBuilder.create().texOffs(192, 99)
            .addBox(-9.0F, 1.0F, 6.0F, 6.0F, 3.0F, 2.0F), PartPose.ZERO);

        root.addOrReplaceChild("passenger_seat_base", CubeListBuilder.create().texOffs(160, 85)
            .addBox(1.0F, 14.0F, -2.0F, 10.0F, 3.0F, 10.0F), PartPose.ZERO);
        root.addOrReplaceChild("passenger_seat_back", CubeListBuilder.create().texOffs(165, 99)
            .addBox(1.0F, 4.0F, 6.0F, 10.0F, 11.0F, 3.0F), PartPose.ZERO);
        root.addOrReplaceChild("passenger_headrest", CubeListBuilder.create().texOffs(192, 99)
            .addBox(3.0F, 1.0F, 6.0F, 6.0F, 3.0F, 2.0F), PartPose.ZERO);

        // Pillars, Roof & Taxi Sign
        root.addOrReplaceChild("windshield_pillar_l", CubeListBuilder.create().texOffs(226, 0)
            .addBox(-1.0F, -12.0F, -1.0F, 2.0F, 13.0F, 2.0F),
            PartPose.offsetAndRotation(-14.0F, 9.0F, -10.0F, -0.25F, 0.0F, 0.0F));
        root.addOrReplaceChild("windshield_pillar_r", CubeListBuilder.create().texOffs(226, 0)
            .addBox(-1.0F, -12.0F, -1.0F, 2.0F, 13.0F, 2.0F),
            PartPose.offsetAndRotation(14.0F, 9.0F, -10.0F, -0.25F, 0.0F, 0.0F));
        root.addOrReplaceChild("rear_pillar_l", CubeListBuilder.create().texOffs(226, 0)
            .addBox(-15.0F, -3.0F, 11.0F, 2.0F, 13.0F, 2.0F), PartPose.ZERO);
        root.addOrReplaceChild("rear_pillar_r", CubeListBuilder.create().texOffs(226, 0)
            .addBox(13.0F, -3.0F, 11.0F, 2.0F, 13.0F, 2.0F), PartPose.ZERO);

        root.addOrReplaceChild("roof_frame", CubeListBuilder.create().texOffs(96, 60)
            .addBox(-15.0F, -5.0F, -8.0F, 30.0F, 2.0F, 22.0F), PartPose.ZERO);
        root.addOrReplaceChild("taxi_sign", CubeListBuilder.create().texOffs(201, 60)
            .addBox(-7.0F, -9.0F, -2.0F, 14.0F, 4.0F, 6.0F), PartPose.ZERO);

        // Trunk, Spoiler, Taillights & Exhaust
        root.addOrReplaceChild("trunk", CubeListBuilder.create().texOffs(0, 85)
            .addBox(-15.0F, 10.0F, 13.0F, 30.0F, 7.0F, 15.0F), PartPose.ZERO);
        root.addOrReplaceChild("spoiler_l", CubeListBuilder.create().texOffs(226, 0)
            .addBox(-13.0F, 7.0F, 25.0F, 2.0F, 3.0F, 2.0F), PartPose.ZERO);
        root.addOrReplaceChild("spoiler_r", CubeListBuilder.create().texOffs(226, 0)
            .addBox(11.0F, 7.0F, 25.0F, 2.0F, 3.0F, 2.0F), PartPose.ZERO);
        root.addOrReplaceChild("spoiler_wing", CubeListBuilder.create().texOffs(92, 108)
            .addBox(-15.0F, 6.0F, 24.0F, 30.0F, 1.0F, 4.0F), PartPose.ZERO);
        root.addOrReplaceChild("taillight_l", CubeListBuilder.create().texOffs(150, 114)
            .addBox(-14.0F, 12.0F, 28.0F, 6.0F, 3.0F, 1.0F), PartPose.ZERO);
        root.addOrReplaceChild("taillight_r", CubeListBuilder.create().texOffs(150, 114)
            .addBox(8.0F, 12.0F, 28.0F, 6.0F, 3.0F, 1.0F), PartPose.ZERO);
        root.addOrReplaceChild("exhaust_l", CubeListBuilder.create().texOffs(226, 31)
            .addBox(-10.0F, 18.0F, 28.0F, 3.0F, 2.0F, 3.0F), PartPose.ZERO);
        root.addOrReplaceChild("exhaust_r", CubeListBuilder.create().texOffs(226, 31)
            .addBox(7.0F, 18.0F, 28.0F, 3.0F, 2.0F, 3.0F), PartPose.ZERO);

        // Pivoted wheels
        CubeListBuilder wheelCube = CubeListBuilder.create().texOffs(201, 72)
            .addBox(-2.5F, -4.5F, -4.5F, 5.0F, 9.0F, 9.0F);
        root.addOrReplaceChild("wheel_fl", wheelCube, PartPose.offset(-15.5F, 19.5F, -18.0F));
        root.addOrReplaceChild("wheel_fr", wheelCube, PartPose.offset(15.5F, 19.5F, -18.0F));
        root.addOrReplaceChild("wheel_rl", wheelCube, PartPose.offset(-15.5F, 19.5F, 17.0F));
        root.addOrReplaceChild("wheel_rr", wheelCube, PartPose.offset(15.5F, 19.5F, 17.0F));

        return LayerDefinition.create(mesh, 256, 128);
    }

    @Override
    public void setupAnim(MomoTaxiEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        float wheelSpin = limbSwing * 1.4F;
        wheelFL.xRot = wheelSpin;
        wheelFR.xRot = wheelSpin;
        wheelRL.xRot = wheelSpin;
        wheelRR.xRot = wheelSpin;

        float steer = Mth.clamp(netHeadYaw * Mth.DEG_TO_RAD * 0.35F, -0.35F, 0.35F);
        wheelFL.yRot = steer;
        wheelFR.yRot = steer;
        steeringWheel.zRot = -steer * 1.8F;
    }

    @Override public ModelPart root() { return root; }
}
