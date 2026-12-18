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
import ru.dfcraft.AbstractCarEntity;
import ru.dfcraft.DFcraft;

/**
 * Mercedes G-Class («Гелик») с крыльями. ФАЙЛ СГЕНЕРИРОВАН tools/gen_assets.py: не правьте кубы руками,
 * правьте генератор (gelik.png и UV строятся оттуда же). Крылья на крыше машут, пока в машине кто-то
 * сидит или она едет, и лениво шевелятся на стоянке.
 */
public final class GelikModel extends HierarchicalModel<AbstractCarEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "gelik"), "main");

    private final ModelPart root;
    private final ModelPart bodyGroup;
    private final ModelPart wingL, wingLTip, wingR, wingRTip;
    private final ModelPart wheelFL, wheelFR, wheelRL, wheelRR;

    public GelikModel(ModelPart root) {
        this.root = root;
        this.bodyGroup = root.getChild("body_group");
        this.wingL = bodyGroup.getChild("wing_l");
        this.wingLTip = wingL.getChild("wing_l_tip");
        this.wingR = bodyGroup.getChild("wing_r");
        this.wingRTip = wingR.getChild("wing_r_tip");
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
                .texOffs(0, 0).addBox(-14.0F, -4.0F, -29.0F, 28.0F, 10.0F, 58.0F)
                .texOffs(156, 173).addBox(-13.0F, -6.0F, -29.0F, 26.0F, 2.0F, 15.0F)
                .texOffs(0, 68).addBox(-13.0F, -19.0F, -16.0F, 26.0F, 2.0F, 43.0F)
                .texOffs(168, 191).addBox(-13.0F, -17.0F, -16.0F, 2.0F, 11.0F, 2.0F)
                .texOffs(176, 191).addBox(-13.0F, -17.0F, 24.0F, 2.0F, 11.0F, 2.0F)
                .texOffs(184, 191).addBox(11.0F, -17.0F, -16.0F, 2.0F, 11.0F, 2.0F)
                .texOffs(192, 191).addBox(11.0F, -17.0F, 24.0F, 2.0F, 11.0F, 2.0F)
                .texOffs(200, 191).addBox(-13.0F, -17.0F, 3.0F, 1.0F, 11.0F, 2.0F)
                .texOffs(206, 191).addBox(12.0F, -17.0F, 3.0F, 1.0F, 11.0F, 2.0F)
                .texOffs(0, 207).addBox(-11.0F, -17.0F, -15.0F, 22.0F, 11.0F, 1.0F)
                .texOffs(134, 207).addBox(-11.0F, -17.0F, 26.0F, 22.0F, 9.0F, 1.0F)
                .texOffs(140, 219).addBox(-13.0F, -8.0F, 25.0F, 26.0F, 4.0F, 4.0F)
                .texOffs(180, 207).addBox(-8.0F, -6.0F, -2.0F, 6.0F, 2.0F, 8.0F)
                .texOffs(102, 207).addBox(-8.0F, -15.0F, 6.0F, 6.0F, 9.0F, 2.0F)
                .texOffs(208, 207).addBox(2.0F, -6.0F, -2.0F, 6.0F, 2.0F, 8.0F)
                .texOffs(118, 207).addBox(2.0F, -15.0F, 6.0F, 6.0F, 9.0F, 2.0F)
                .texOffs(0, 219).addBox(-10.0F, -6.0F, 14.0F, 20.0F, 2.0F, 8.0F)
                .texOffs(56, 219).addBox(-10.0F, -14.0F, 22.0F, 20.0F, 8.0F, 2.0F)
                .texOffs(200, 219).addBox(-11.0F, -9.0F, -14.0F, 22.0F, 3.0F, 5.0F)
                .texOffs(160, 229).addBox(-8.0F, -13.0F, -8.0F, 5.0F, 5.0F, 1.0F)
                .texOffs(0, 229).addBox(-15.0F, 2.0F, -32.0F, 30.0F, 4.0F, 3.0F)
                .texOffs(0, 245).addBox(-10.0F, 6.0F, -31.0F, 20.0F, 1.0F, 2.0F)
                .texOffs(66, 229).addBox(-15.0F, 2.0F, 29.0F, 30.0F, 4.0F, 3.0F)
                .texOffs(172, 229).addBox(-8.0F, -3.0F, -30.0F, 16.0F, 5.0F, 1.0F)
                .texOffs(206, 229).addBox(-13.0F, -3.0F, -30.0F, 4.0F, 4.0F, 1.0F)
                .texOffs(216, 229).addBox(-13.0F, -3.0F, 29.0F, 4.0F, 4.0F, 1.0F)
                .texOffs(226, 229).addBox(9.0F, -3.0F, -30.0F, 4.0F, 4.0F, 1.0F)
                .texOffs(236, 229).addBox(9.0F, -3.0F, 29.0F, 4.0F, 4.0F, 1.0F)
                .texOffs(44, 245).addBox(-15.0F, 3.0F, -32.0F, 3.0F, 2.0F, 1.0F)
                .texOffs(52, 245).addBox(12.0F, 3.0F, -32.0F, 3.0F, 2.0F, 1.0F)
                .texOffs(72, 191).addBox(-17.0F, -1.0F, -26.0F, 4.0F, 2.0F, 13.0F)
                .texOffs(0, 191).addBox(-17.0F, -1.0F, 12.0F, 4.0F, 2.0F, 14.0F)
                .texOffs(106, 191).addBox(13.0F, -1.0F, -26.0F, 4.0F, 2.0F, 13.0F)
                .texOffs(36, 191).addBox(13.0F, -1.0F, 12.0F, 4.0F, 2.0F, 14.0F)
                .texOffs(0, 150).addBox(-16.0F, 5.0F, -9.0F, 2.0F, 1.0F, 22.0F)
                .texOffs(48, 150).addBox(14.0F, 5.0F, -9.0F, 2.0F, 1.0F, 22.0F)
                .texOffs(132, 229).addBox(-17.0F, -13.0F, -17.0F, 3.0F, 4.0F, 3.0F)
                .texOffs(144, 229).addBox(14.0F, -13.0F, -17.0F, 3.0F, 4.0F, 3.0F)
                .texOffs(246, 229).addBox(-15.0F, -2.0F, -5.0F, 1.0F, 1.0F, 4.0F)
                .texOffs(0, 236).addBox(-15.0F, -2.0F, 13.0F, 1.0F, 1.0F, 4.0F)
                .texOffs(138, 68).addBox(-15.0F, -5.0F, -12.0F, 1.0F, 1.0F, 36.0F)
                .texOffs(10, 236).addBox(14.0F, -2.0F, -5.0F, 1.0F, 1.0F, 4.0F)
                .texOffs(20, 236).addBox(14.0F, -2.0F, 13.0F, 1.0F, 1.0F, 4.0F)
                .texOffs(0, 113).addBox(14.0F, -5.0F, -12.0F, 1.0F, 1.0F, 36.0F)
                .texOffs(74, 113).addBox(-9.0F, -20.0F, -12.0F, 1.0F, 1.0F, 36.0F)
                .texOffs(148, 113).addBox(8.0F, -20.0F, -12.0F, 1.0F, 1.0F, 36.0F)
                .texOffs(60, 245).addBox(-9.0F, -20.0F, -4.0F, 18.0F, 1.0F, 1.0F)
                .texOffs(98, 245).addBox(-9.0F, -20.0F, 6.0F, 18.0F, 1.0F, 1.0F)
                .texOffs(136, 245).addBox(-9.0F, -20.0F, 16.0F, 18.0F, 1.0F, 1.0F)
                .texOffs(100, 219).addBox(-8.0F, -25.0F, 3.0F, 16.0F, 5.0F, 4.0F)
                .texOffs(156, 229).addBox(-11.0F, -25.0F, 20.0F, 1.0F, 6.0F, 1.0F)
                .texOffs(140, 191).addBox(-5.0F, -9.0F, 29.0F, 10.0F, 10.0F, 4.0F),
                PartPose.offset(0.0F, 12.0F, 0.0F));

        PartDefinition wl = body.addOrReplaceChild("wing_l", CubeListBuilder.create()
                        .texOffs(30, 236).addBox(0.0F, 0.0F, -8.0F, 12.0F, 1.0F, 3.0F)
                        .texOffs(60, 236).addBox(0.0F, 0.0F, -5.0F, 12.0F, 1.0F, 3.0F)
                        .texOffs(90, 236).addBox(0.0F, 0.0F, -2.0F, 12.0F, 1.0F, 3.0F)
                        .texOffs(120, 236).addBox(0.0F, 0.0F, 1.0F, 12.0F, 1.0F, 3.0F)
                        .texOffs(150, 236).addBox(0.0F, 0.0F, 4.0F, 12.0F, 1.0F, 3.0F),
                PartPose.offset(13.0F, -18.0F, 5.0F));
        wl.addOrReplaceChild("wing_l_tip", CubeListBuilder.create()
                        .texOffs(180, 236).addBox(0.0F, 0.0F, -8.0F, 7.0F, 1.0F, 3.0F)
                        .texOffs(200, 236).addBox(0.0F, 0.0F, -5.0F, 6.0F, 1.0F, 3.0F)
                        .texOffs(218, 236).addBox(0.0F, 0.0F, -2.0F, 5.0F, 1.0F, 3.0F)
                        .texOffs(234, 236).addBox(0.0F, 0.0F, 1.0F, 4.0F, 1.0F, 3.0F)
                        .texOffs(0, 241).addBox(0.0F, 0.0F, 4.0F, 3.0F, 1.0F, 3.0F),
                PartPose.offset(12.0F, 0.0F, 0.0F));
        PartDefinition wr = body.addOrReplaceChild("wing_r", CubeListBuilder.create()
                        .texOffs(12, 241).addBox(-12.0F, 0.0F, -8.0F, 12.0F, 1.0F, 3.0F)
                        .texOffs(42, 241).addBox(-12.0F, 0.0F, -5.0F, 12.0F, 1.0F, 3.0F)
                        .texOffs(72, 241).addBox(-12.0F, 0.0F, -2.0F, 12.0F, 1.0F, 3.0F)
                        .texOffs(102, 241).addBox(-12.0F, 0.0F, 1.0F, 12.0F, 1.0F, 3.0F)
                        .texOffs(132, 241).addBox(-12.0F, 0.0F, 4.0F, 12.0F, 1.0F, 3.0F),
                PartPose.offset(-13.0F, -18.0F, 5.0F));
        wr.addOrReplaceChild("wing_r_tip", CubeListBuilder.create()
                        .texOffs(162, 241).addBox(-7.0F, 0.0F, -8.0F, 7.0F, 1.0F, 3.0F)
                        .texOffs(182, 241).addBox(-6.0F, 0.0F, -5.0F, 6.0F, 1.0F, 3.0F)
                        .texOffs(200, 241).addBox(-5.0F, 0.0F, -2.0F, 5.0F, 1.0F, 3.0F)
                        .texOffs(216, 241).addBox(-4.0F, 0.0F, 1.0F, 4.0F, 1.0F, 3.0F)
                        .texOffs(230, 241).addBox(-3.0F, 0.0F, 4.0F, 3.0F, 1.0F, 3.0F),
                PartPose.offset(-12.0F, 0.0F, 0.0F));

        root.addOrReplaceChild("wheel_fl", CubeListBuilder.create()
                        .texOffs(96, 150).addBox(-2.0F, -5.5F, -3.5F, 4.0F, 11.0F, 7.0F)
                        .texOffs(118, 150).addBox(-2.0F, -3.5F, -5.5F, 4.0F, 7.0F, 11.0F)
                        .texOffs(148, 150).addBox(-2.0F, -4.5F, -4.5F, 4.0F, 9.0F, 9.0F)
                        .texOffs(46, 207).addBox(-3.0F, -3.0F, -3.0F, 1.0F, 6.0F, 6.0F),
                PartPose.offset(-14.5F, 18.5F, -19.0F));
        root.addOrReplaceChild("wheel_fr", CubeListBuilder.create()
                        .texOffs(174, 150).addBox(-2.0F, -5.5F, -3.5F, 4.0F, 11.0F, 7.0F)
                        .texOffs(196, 150).addBox(-2.0F, -3.5F, -5.5F, 4.0F, 7.0F, 11.0F)
                        .texOffs(226, 150).addBox(-2.0F, -4.5F, -4.5F, 4.0F, 9.0F, 9.0F)
                        .texOffs(60, 207).addBox(2.0F, -3.0F, -3.0F, 1.0F, 6.0F, 6.0F),
                PartPose.offset(14.5F, 18.5F, -19.0F));
        root.addOrReplaceChild("wheel_rl", CubeListBuilder.create()
                        .texOffs(0, 173).addBox(-2.0F, -5.5F, -3.5F, 4.0F, 11.0F, 7.0F)
                        .texOffs(22, 173).addBox(-2.0F, -3.5F, -5.5F, 4.0F, 7.0F, 11.0F)
                        .texOffs(52, 173).addBox(-2.0F, -4.5F, -4.5F, 4.0F, 9.0F, 9.0F)
                        .texOffs(74, 207).addBox(-3.0F, -3.0F, -3.0F, 1.0F, 6.0F, 6.0F),
                PartPose.offset(-14.5F, 18.5F, 19.0F));
        root.addOrReplaceChild("wheel_rr", CubeListBuilder.create()
                        .texOffs(78, 173).addBox(-2.0F, -5.5F, -3.5F, 4.0F, 11.0F, 7.0F)
                        .texOffs(100, 173).addBox(-2.0F, -3.5F, -5.5F, 4.0F, 7.0F, 11.0F)
                        .texOffs(130, 173).addBox(-2.0F, -4.5F, -4.5F, 4.0F, 9.0F, 9.0F)
                        .texOffs(88, 207).addBox(2.0F, -3.0F, -3.0F, 1.0F, 6.0F, 6.0F),
                PartPose.offset(14.5F, 18.5F, 19.0F));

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

        // Крылья: правое зеркально левому (zRot с обратным знаком), кончик гнётся с запаздыванием фазы.
        boolean busy = entity.isVehicle() || Math.abs(entity.carSpeed()) > 0.03F;
        float amp = busy ? 0.55F + Math.min(0.25F, Math.abs(entity.carSpeed()) * 0.4F) : 0.07F;
        float freq = busy ? 0.62F : 0.12F;
        float flap = Mth.sin(ageInTicks * freq) * amp;
        float bend = Mth.sin(ageInTicks * freq - 0.9F) * amp * 0.7F;
        wingL.zRot = flap;
        wingLTip.zRot = bend;
        wingR.zRot = -flap;
        wingRTip.zRot = -bend;
    }
}
