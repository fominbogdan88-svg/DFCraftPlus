package ru.dfcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import ru.dfcraft.AbstractCarEntity;
import ru.dfcraft.DFcraft;

/** Flagship multi-part 3D car model with sculpted aero body, full interior, tinted glass, emissive optics & spinning/steering wheels. */
public final class FlagshipCarModel extends HierarchicalModel<AbstractCarEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
        ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "flagship_car"), "main");

    private final ModelPart root;
    private final ModelPart bodyGroup;
    private final ModelPart steeringWheel;
    private final ModelPart taxiSign;
    private final ModelPart spoilerGroup;
    private final ModelPart glassGroup;
    private final ModelPart headlightL, headlightR;
    private final ModelPart taillightL, taillightR;
    private final ModelPart turnL, turnR;
    private final ModelPart dashGlow;
    private final ModelPart taxiGlow;
    private final ModelPart wheelFL, wheelFR, wheelRL, wheelRR;

    public FlagshipCarModel(ModelPart root) {
        this.root = root;
        this.bodyGroup = root.getChild("body_group");
        this.steeringWheel = bodyGroup.getChild("steering_wheel");
        this.taxiSign = bodyGroup.getChild("taxi_sign");
        this.spoilerGroup = bodyGroup.getChild("spoiler_group");
        this.glassGroup = bodyGroup.getChild("glass_group");
        this.headlightL = bodyGroup.getChild("headlight_l");
        this.headlightR = bodyGroup.getChild("headlight_r");
        this.taillightL = bodyGroup.getChild("taillight_l");
        this.taillightR = bodyGroup.getChild("taillight_r");
        this.turnL = bodyGroup.getChild("turn_l");
        this.turnR = bodyGroup.getChild("turn_r");
        this.dashGlow = bodyGroup.getChild("dash_glow");
        this.taxiGlow = bodyGroup.getChild("taxi_glow");
        this.wheelFL = root.getChild("wheel_fl");
        this.wheelFR = root.getChild("wheel_fr");
        this.wheelRL = root.getChild("wheel_rl");
        this.wheelRR = root.getChild("wheel_rr");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Suspended body chassis pivoted at center of gravity (y=17) for realistic pitch/roll
        PartDefinition body = root.addOrReplaceChild("body_group", CubeListBuilder.create(), PartPose.offset(0.0F, 17.0F, 0.0F));

        // Underbody, splitters & bumpers
        body.addOrReplaceChild("chassis_under", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-15.5F, 0.0F, -29.0F, 31.0F, 3.0F, 58.0F), PartPose.ZERO);
        body.addOrReplaceChild("front_bumper", CubeListBuilder.create().texOffs(56, 120)
            .addBox(-16.0F, -2.5F, -32.0F, 32.0F, 5.0F, 4.0F), PartPose.ZERO);
        body.addOrReplaceChild("front_splitter", CubeListBuilder.create().texOffs(56, 120)
            .addBox(-16.5F, 2.2F, -33.2F, 33.0F, 1.0F, 4.0F), PartPose.ZERO);
        body.addOrReplaceChild("rear_bumper", CubeListBuilder.create().texOffs(56, 120)
            .addBox(-16.0F, -2.5F, 28.0F, 32.0F, 5.0F, 4.0F), PartPose.ZERO);
        body.addOrReplaceChild("rear_diffuser", CubeListBuilder.create().texOffs(56, 120)
            .addBox(-12.0F, 1.8F, 29.0F, 24.0F, 1.5F, 3.5F), PartPose.ZERO);

        // Sculpted hood + aero slope + grille
        body.addOrReplaceChild("hood", CubeListBuilder.create().texOffs(0, 64)
            .addBox(-15.0F, -5.8F, -29.0F, 30.0F, 5.0F, 20.0F),
            PartPose.offsetAndRotation(0.0F, 0.2F, 0.0F, 0.06F, 0.0F, 0.0F));
        body.addOrReplaceChild("front_grille", CubeListBuilder.create().texOffs(56, 120)
            .addBox(-9.5F, -3.5F, -32.4F, 19.0F, 4.0F, 1.0F), PartPose.ZERO);

        // Side fenders, doors, rocker skirts & aerodynamic side mirrors
        body.addOrReplaceChild("fender_fl", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-16.5F, -6.0F, -29.0F, 2.5F, 6.5F, 16.0F), PartPose.ZERO);
        body.addOrReplaceChild("fender_fr", CubeListBuilder.create().texOffs(0, 0)
            .addBox(14.0F, -6.0F, -29.0F, 2.5F, 6.5F, 16.0F), PartPose.ZERO);
        body.addOrReplaceChild("fender_rl", CubeListBuilder.create().texOffs(0, 0)
            .addBox(-16.5F, -6.5F, 11.0F, 2.5F, 7.0F, 18.0F), PartPose.ZERO);
        body.addOrReplaceChild("fender_rr", CubeListBuilder.create().texOffs(0, 0)
            .addBox(14.0F, -6.5F, 11.0F, 2.5F, 7.0F, 18.0F), PartPose.ZERO);
        body.addOrReplaceChild("door_l", CubeListBuilder.create().texOffs(0, 120)
            .addBox(-16.2F, -7.5F, -13.0F, 2.0F, 9.5F, 24.0F), PartPose.ZERO);
        body.addOrReplaceChild("door_r", CubeListBuilder.create().texOffs(0, 120)
            .addBox(14.2F, -7.5F, -13.0F, 2.0F, 9.5F, 24.0F), PartPose.ZERO);
        body.addOrReplaceChild("skirt_l", CubeListBuilder.create().texOffs(56, 120)
            .addBox(-16.6F, 1.2F, -13.0F, 1.5F, 2.0F, 24.0F), PartPose.ZERO);
        body.addOrReplaceChild("skirt_r", CubeListBuilder.create().texOffs(56, 120)
            .addBox(15.1F, 1.2F, -13.0F, 1.5F, 2.0F, 24.0F), PartPose.ZERO);
        body.addOrReplaceChild("mirror_l", CubeListBuilder.create().texOffs(56, 120)
            .addBox(-19.5F, -8.5F, -9.5F, 3.5F, 2.0F, 3.2F), PartPose.ZERO);
        body.addOrReplaceChild("mirror_r", CubeListBuilder.create().texOffs(56, 120)
            .addBox(16.0F, -8.5F, -9.5F, 3.5F, 2.0F, 3.2F), PartPose.ZERO);

        // Pillars & Aerodynamic Roof
        body.addOrReplaceChild("pillar_fl", CubeListBuilder.create().texOffs(56, 120)
            .addBox(-0.8F, -13.2F, -0.8F, 1.6F, 13.8F, 1.8F),
            PartPose.offsetAndRotation(-14.2F, -7.5F, -10.5F, -0.42F, 0.0F, 0.0F));
        body.addOrReplaceChild("pillar_fr", CubeListBuilder.create().texOffs(56, 120)
            .addBox(-0.8F, -13.2F, -0.8F, 1.6F, 13.8F, 1.8F),
            PartPose.offsetAndRotation(14.2F, -7.5F, -10.5F, -0.42F, 0.0F, 0.0F));
        body.addOrReplaceChild("pillar_rl", CubeListBuilder.create().texOffs(56, 120)
            .addBox(-0.8F, -13.0F, -0.8F, 1.6F, 13.5F, 1.8F),
            PartPose.offsetAndRotation(-14.2F, -7.5F, 14.0F, 0.34F, 0.0F, 0.0F));
        body.addOrReplaceChild("pillar_rr", CubeListBuilder.create().texOffs(56, 120)
            .addBox(-0.8F, -13.0F, -0.8F, 1.6F, 13.5F, 1.8F),
            PartPose.offsetAndRotation(14.2F, -7.5F, 14.0F, 0.34F, 0.0F, 0.0F));
        body.addOrReplaceChild("roof", CubeListBuilder.create().texOffs(0, 90)
            .addBox(-14.5F, -20.5F, -6.0F, 29.0F, 1.8F, 20.0F), PartPose.ZERO);

        // Trunk & Dual Exhausts
        body.addOrReplaceChild("trunk", CubeListBuilder.create().texOffs(104, 64)
            .addBox(-15.0F, -6.5F, 13.0F, 30.0F, 6.0F, 16.0F), PartPose.ZERO);
        body.addOrReplaceChild("exhaust_l", CubeListBuilder.create().texOffs(56, 120)
            .addBox(-11.0F, 1.0F, 31.0F, 3.0F, 2.0F, 3.0F), PartPose.ZERO);
        body.addOrReplaceChild("exhaust_r", CubeListBuilder.create().texOffs(56, 120)
            .addBox(8.0F, 1.0F, 31.0F, 3.0F, 2.0F, 3.0F), PartPose.ZERO);

        // Spoiler (GT Wing)
        PartDefinition spoiler = body.addOrReplaceChild("spoiler_group", CubeListBuilder.create(), PartPose.ZERO);
        spoiler.addOrReplaceChild("sp_strut_l", CubeListBuilder.create().texOffs(56, 120)
            .addBox(-11.0F, -10.5F, 25.0F, 1.8F, 4.2F, 2.5F), PartPose.ZERO);
        spoiler.addOrReplaceChild("sp_strut_r", CubeListBuilder.create().texOffs(56, 120)
            .addBox(9.2F, -10.5F, 25.0F, 1.8F, 4.2F, 2.5F), PartPose.ZERO);
        spoiler.addOrReplaceChild("sp_wing", CubeListBuilder.create().texOffs(56, 120)
            .addBox(-15.5F, -11.6F, 23.5F, 31.0F, 1.2F, 5.0F), PartPose.ZERO);

        // Taxi Sign (shown only on MomoTaxiEntity)
        body.addOrReplaceChild("taxi_sign", CubeListBuilder.create().texOffs(210, 0)
            .addBox(-6.5F, -24.2F, -1.0F, 13.0F, 3.7F, 5.5F), PartPose.ZERO);
        body.addOrReplaceChild("taxi_glow", CubeListBuilder.create().texOffs(210, 0)
            .addBox(-6.6F, -24.3F, -1.1F, 13.2F, 3.8F, 5.7F), PartPose.ZERO);

        // Luxury Interior: Dashboard, Center Console, Gear Shifter, Seats & Rotating Steering Wheel
        body.addOrReplaceChild("dashboard", CubeListBuilder.create().texOffs(160, 120)
            .addBox(-14.0F, -8.2F, -11.5F, 28.0F, 8.0F, 5.5F), PartPose.ZERO);
        body.addOrReplaceChild("dash_glow", CubeListBuilder.create().texOffs(190, 42)
            .addBox(-10.5F, -7.6F, -6.1F, 21.0F, 3.2F, 0.4F), PartPose.ZERO);
        body.addOrReplaceChild("center_console", CubeListBuilder.create().texOffs(160, 120)
            .addBox(-2.2F, -2.5F, -6.5F, 4.4F, 3.2F, 16.0F), PartPose.ZERO);
        body.addOrReplaceChild("gear_shifter", CubeListBuilder.create().texOffs(56, 120)
            .addBox(-0.6F, -5.8F, -2.5F, 1.2F, 3.5F, 1.2F),
            PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.15F, 0.0F, 0.0F));

        body.addOrReplaceChild("steering_wheel", CubeListBuilder.create().texOffs(160, 120)
            .addBox(-0.5F, -0.5F, -3.5F, 1.0F, 1.0F, 4.0F)
            .addBox(-3.2F, -3.2F, 0.0F, 6.4F, 1.0F, 1.0F)
            .addBox(-3.2F, 2.2F, 0.0F, 6.4F, 1.0F, 1.0F)
            .addBox(-3.2F, -2.2F, 0.0F, 1.0F, 4.4F, 1.0F)
            .addBox(2.2F, -2.2F, 0.0F, 1.0F, 4.4F, 1.0F),
            PartPose.offsetAndRotation(-5.6F, -6.8F, -5.0F, -0.38F, 0.0F, 0.0F));

        body.addOrReplaceChild("driver_seat", CubeListBuilder.create().texOffs(160, 120)
            .addBox(-11.0F, -2.5F, -2.5F, 10.0F, 3.0F, 10.0F)
            .addBox(-11.0F, -12.5F, 5.5F, 10.0F, 10.5F, 2.8F)
            .addBox(-9.0F, -15.8F, 5.5F, 6.0F, 3.2F, 2.2F), PartPose.ZERO);
        body.addOrReplaceChild("passenger_seat", CubeListBuilder.create().texOffs(160, 120)
            .addBox(1.0F, -2.5F, -2.5F, 10.0F, 3.0F, 10.0F)
            .addBox(1.0F, -12.5F, 5.5F, 10.0F, 10.5F, 2.8F)
            .addBox(3.0F, -15.8F, 5.5F, 6.0F, 3.2F, 2.2F), PartPose.ZERO);

        // Tinted semi-transparent windows (rendered in translucent pass)
        PartDefinition glass = body.addOrReplaceChild("glass_group", CubeListBuilder.create(), PartPose.ZERO);
        glass.addOrReplaceChild("windshield", CubeListBuilder.create().texOffs(0, 188)
            .addBox(-13.4F, -13.0F, -0.4F, 26.8F, 13.0F, 0.6F),
            PartPose.offsetAndRotation(0.0F, -7.2F, -10.5F, -0.42F, 0.0F, 0.0F));
        glass.addOrReplaceChild("rear_glass", CubeListBuilder.create().texOffs(0, 188)
            .addBox(-13.4F, -12.6F, -0.3F, 26.8F, 12.6F, 0.6F),
            PartPose.offsetAndRotation(0.0F, -7.2F, 14.0F, 0.34F, 0.0F, 0.0F));
        glass.addOrReplaceChild("side_win_l", CubeListBuilder.create().texOffs(0, 188)
            .addBox(-15.3F, -18.5F, -5.5F, 0.5F, 10.8F, 19.0F), PartPose.ZERO);
        glass.addOrReplaceChild("side_win_r", CubeListBuilder.create().texOffs(0, 188)
            .addBox(14.8F, -18.5F, -5.5F, 0.5F, 10.8F, 19.0F), PartPose.ZERO);

        // Emissive optics (rendered in RenderType.eyes pass)
        body.addOrReplaceChild("headlight_l", CubeListBuilder.create().texOffs(190, 0)
            .addBox(-15.0F, -4.6F, -32.2F, 5.5F, 2.5F, 0.8F), PartPose.ZERO);
        body.addOrReplaceChild("headlight_r", CubeListBuilder.create().texOffs(190, 0)
            .addBox(9.5F, -4.6F, -32.2F, 5.5F, 2.5F, 0.8F), PartPose.ZERO);
        body.addOrReplaceChild("taillight_l", CubeListBuilder.create().texOffs(190, 14)
            .addBox(-15.0F, -4.8F, 31.4F, 7.0F, 2.4F, 0.8F), PartPose.ZERO);
        body.addOrReplaceChild("taillight_r", CubeListBuilder.create().texOffs(190, 14)
            .addBox(8.0F, -4.8F, 31.4F, 7.0F, 2.4F, 0.8F), PartPose.ZERO);
        body.addOrReplaceChild("turn_l", CubeListBuilder.create().texOffs(190, 28)
            .addBox(-15.8F, -2.0F, -32.2F, 2.2F, 1.4F, 0.8F)
            .addBox(-15.8F, -2.0F, 31.4F, 2.2F, 1.4F, 0.8F), PartPose.ZERO);
        body.addOrReplaceChild("turn_r", CubeListBuilder.create().texOffs(190, 28)
            .addBox(13.6F, -2.0F, -32.2F, 2.2F, 1.4F, 0.8F)
            .addBox(13.6F, -2.0F, 31.4F, 2.2F, 1.4F, 0.8F), PartPose.ZERO);

        // Independent spoked alloy wheels + brake calipers
        CubeListBuilder wheelCube = CubeListBuilder.create().texOffs(0, 160)
            .addBox(-2.5F, -5.0F, -5.0F, 5.0F, 10.0F, 10.0F);
        root.addOrReplaceChild("wheel_fl", wheelCube, PartPose.offset(-15.2F, 19.0F, -19.0F));
        root.addOrReplaceChild("wheel_fr", wheelCube, PartPose.offset(15.2F, 19.0F, -19.0F));
        root.addOrReplaceChild("wheel_rl", wheelCube, PartPose.offset(-15.2F, 19.0F, 18.0F));
        root.addOrReplaceChild("wheel_rr", wheelCube, PartPose.offset(15.2F, 19.0F, 18.0F));

        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public void setupAnim(AbstractCarEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        boolean taxi = entity.isTaxiVariant();
        taxiSign.visible = taxi;
        spoilerGroup.visible = !taxi;

        float spin = entity.clientWheelSpin;
        wheelFL.xRot = spin;
        wheelFR.xRot = spin;
        wheelRL.xRot = spin;
        wheelRR.xRot = spin;

        float steer = entity.steerAngle();
        wheelFL.yRot = steer;
        wheelFR.yRot = steer;
        steeringWheel.zRot = -steer * 2.2F;

        bodyGroup.xRot = entity.suspensionPitch();
        bodyGroup.zRot = entity.suspensionRoll();

        // Hide glass and emissive-only overlays from opaque pass
        glassGroup.visible = false;
        dashGlow.visible = false;
        taxiGlow.visible = false;
        headlightL.visible = false;
        headlightR.visible = false;
        taillightL.visible = false;
        taillightR.visible = false;
        turnL.visible = false;
        turnR.visible = false;
    }

    public void renderGlassPass(PoseStack pose, VertexConsumer vc, int light, int overlay) {
        glassGroup.visible = true;
        bodyGroup.translateAndRotate(pose);
        glassGroup.render(pose, vc, light, overlay);
        glassGroup.visible = false;
    }

    public void renderEmissivePass(PoseStack pose, VertexConsumer vc, int light, int overlay, AbstractCarEntity entity) {
        boolean blink = (entity.tickCount / 6 & 1) == 0;
        int sig = entity.turnSignal();
        headlightL.visible = entity.headlightsOn();
        headlightR.visible = entity.headlightsOn();
        taillightL.visible = entity.headlightsOn() || entity.isBraking();
        taillightR.visible = entity.headlightsOn() || entity.isBraking();
        turnL.visible = blink && (sig == -1 || sig == 2);
        turnR.visible = blink && (sig == 1 || sig == 2);
        dashGlow.visible = entity.isVehicle();
        taxiGlow.visible = entity.isTaxiVariant();

        bodyGroup.translateAndRotate(pose);
        if (headlightL.visible) headlightL.render(pose, vc, light, overlay);
        if (headlightR.visible) headlightR.render(pose, vc, light, overlay);
        if (taillightL.visible) taillightL.render(pose, vc, light, overlay);
        if (taillightR.visible) taillightR.render(pose, vc, light, overlay);
        if (turnL.visible) turnL.render(pose, vc, light, overlay);
        if (turnR.visible) turnR.render(pose, vc, light, overlay);
        if (dashGlow.visible) dashGlow.render(pose, vc, light, overlay);
        if (taxiGlow.visible) taxiGlow.render(pose, vc, light, overlay);

        headlightL.visible = headlightR.visible = taillightL.visible = taillightR.visible = false;
        turnL.visible = turnR.visible = dashGlow.visible = taxiGlow.visible = false;
    }

    @Override public ModelPart root() { return root; }
}
