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
                .texOffs(56, 196).addBox(-13.0F, -6.0F, -29.0F, 26.0F, 2.0F, 15.0F)
                .texOffs(0, 68).addBox(-13.0F, -19.0F, -16.0F, 26.0F, 2.0F, 43.0F)
                .texOffs(62, 214).addBox(-13.0F, -17.0F, -16.0F, 2.0F, 11.0F, 2.0F)
                .texOffs(70, 214).addBox(-13.0F, -17.0F, 24.0F, 2.0F, 11.0F, 2.0F)
                .texOffs(78, 214).addBox(11.0F, -17.0F, -16.0F, 2.0F, 11.0F, 2.0F)
                .texOffs(86, 214).addBox(11.0F, -17.0F, 24.0F, 2.0F, 11.0F, 2.0F)
                .texOffs(94, 214).addBox(-13.0F, -17.0F, 3.0F, 1.0F, 11.0F, 2.0F)
                .texOffs(100, 214).addBox(12.0F, -17.0F, 3.0F, 1.0F, 11.0F, 2.0F)
                .texOffs(0, 239).addBox(-13.0F, -8.0F, 25.0F, 26.0F, 4.0F, 4.0F)
                .texOffs(0, 229).addBox(-8.0F, -6.0F, -2.0F, 6.0F, 2.0F, 8.0F)
                .texOffs(208, 214).addBox(-8.0F, -15.0F, 6.0F, 6.0F, 9.0F, 2.0F)
                .texOffs(28, 229).addBox(2.0F, -6.0F, -2.0F, 6.0F, 2.0F, 8.0F)
                .texOffs(224, 214).addBox(2.0F, -15.0F, 6.0F, 6.0F, 9.0F, 2.0F)
                .texOffs(56, 229).addBox(-10.0F, -6.0F, 14.0F, 20.0F, 2.0F, 8.0F)
                .texOffs(112, 229).addBox(-10.0F, -14.0F, 22.0F, 20.0F, 8.0F, 2.0F)
                .texOffs(60, 239).addBox(-11.0F, -9.0F, -14.0F, 22.0F, 3.0F, 5.0F)
                .texOffs(28, 247).addBox(-8.0F, -13.0F, -8.0F, 5.0F, 5.0F, 1.0F)
                .texOffs(114, 239).addBox(-15.0F, 2.0F, -32.0F, 30.0F, 4.0F, 3.0F)
                .texOffs(140, 258).addBox(-10.0F, 6.0F, -31.0F, 20.0F, 1.0F, 2.0F)
                .texOffs(180, 239).addBox(-15.0F, 2.0F, 29.0F, 30.0F, 4.0F, 3.0F)
                .texOffs(40, 247).addBox(-8.0F, -3.0F, -30.0F, 16.0F, 5.0F, 1.0F)
                .texOffs(74, 247).addBox(-13.0F, -3.0F, -30.0F, 4.0F, 4.0F, 1.0F)
                .texOffs(84, 247).addBox(-13.0F, -3.0F, 29.0F, 4.0F, 4.0F, 1.0F)
                .texOffs(94, 247).addBox(9.0F, -3.0F, -30.0F, 4.0F, 4.0F, 1.0F)
                .texOffs(104, 247).addBox(9.0F, -3.0F, 29.0F, 4.0F, 4.0F, 1.0F)
                .texOffs(184, 258).addBox(-15.0F, 3.0F, -32.0F, 3.0F, 2.0F, 1.0F)
                .texOffs(192, 258).addBox(12.0F, 3.0F, -32.0F, 3.0F, 2.0F, 1.0F)
                .texOffs(210, 196).addBox(-17.0F, -1.0F, -26.0F, 4.0F, 2.0F, 13.0F)
                .texOffs(138, 196).addBox(-17.0F, -1.0F, 12.0F, 4.0F, 2.0F, 14.0F)
                .texOffs(0, 214).addBox(13.0F, -1.0F, -26.0F, 4.0F, 2.0F, 13.0F)
                .texOffs(174, 196).addBox(13.0F, -1.0F, 12.0F, 4.0F, 2.0F, 14.0F)
                .texOffs(152, 150).addBox(-16.0F, 5.0F, -9.0F, 2.0F, 1.0F, 22.0F)
                .texOffs(200, 150).addBox(14.0F, 5.0F, -9.0F, 2.0F, 1.0F, 22.0F)
                .texOffs(0, 247).addBox(-17.0F, -13.0F, -17.0F, 3.0F, 4.0F, 3.0F)
                .texOffs(12, 247).addBox(14.0F, -13.0F, -17.0F, 3.0F, 4.0F, 3.0F)
                .texOffs(114, 247).addBox(-15.0F, -2.0F, -5.0F, 1.0F, 1.0F, 4.0F)
                .texOffs(124, 247).addBox(-15.0F, -2.0F, 13.0F, 1.0F, 1.0F, 4.0F)
                .texOffs(138, 68).addBox(-15.0F, -5.0F, -12.0F, 1.0F, 1.0F, 36.0F)
                .texOffs(134, 247).addBox(14.0F, -2.0F, -5.0F, 1.0F, 1.0F, 4.0F)
                .texOffs(144, 247).addBox(14.0F, -2.0F, 13.0F, 1.0F, 1.0F, 4.0F)
                .texOffs(0, 113).addBox(14.0F, -5.0F, -12.0F, 1.0F, 1.0F, 36.0F)
                .texOffs(74, 113).addBox(-9.0F, -20.0F, -12.0F, 1.0F, 1.0F, 36.0F)
                .texOffs(148, 113).addBox(8.0F, -20.0F, -12.0F, 1.0F, 1.0F, 36.0F)
                .texOffs(200, 258).addBox(-9.0F, -20.0F, -4.0F, 18.0F, 1.0F, 1.0F)
                .texOffs(0, 262).addBox(-9.0F, -20.0F, 6.0F, 18.0F, 1.0F, 1.0F)
                .texOffs(38, 262).addBox(-9.0F, -20.0F, 16.0F, 18.0F, 1.0F, 1.0F)
                .texOffs(202, 229).addBox(-8.0F, -25.0F, 3.0F, 16.0F, 5.0F, 4.0F)
                .texOffs(24, 247).addBox(-11.0F, -25.0F, 20.0F, 1.0F, 6.0F, 1.0F)
                .texOffs(34, 214).addBox(-5.0F, -9.0F, 29.0F, 10.0F, 10.0F, 4.0F)
                .texOffs(106, 214).addBox(-11.0F, -17.0F, -15.0F, 22.0F, 11.0F, 1.0F)
                .texOffs(156, 229).addBox(-11.0F, -17.0F, 26.0F, 22.0F, 9.0F, 1.0F)
                .texOffs(80, 150).addBox(-12.95F, -16.0F, -14.0F, 0.9F, 9.0F, 17.0F)
                .texOffs(0, 150).addBox(-12.95F, -16.0F, 5.0F, 0.9F, 9.0F, 19.0F)
                .texOffs(116, 150).addBox(12.05F, -16.0F, -14.0F, 0.9F, 9.0F, 17.0F)
                .texOffs(40, 150).addBox(12.05F, -16.0F, 5.0F, 0.9F, 9.0F, 19.0F),
                PartPose.offset(0.0F, 12.0F, 0.0F));

        PartDefinition wl = body.addOrReplaceChild("wing_l", CubeListBuilder.create()
                        .texOffs(154, 247).addBox(0.0F, 0.0F, -8.0F, 12.0F, 1.0F, 3.0F)
                        .texOffs(184, 247).addBox(0.0F, 0.0F, -5.0F, 12.0F, 1.0F, 3.0F)
                        .texOffs(214, 247).addBox(0.0F, 0.0F, -2.0F, 12.0F, 1.0F, 3.0F)
                        .texOffs(0, 254).addBox(0.0F, 0.0F, 1.0F, 12.0F, 1.0F, 3.0F)
                        .texOffs(30, 254).addBox(0.0F, 0.0F, 4.0F, 12.0F, 1.0F, 3.0F),
                PartPose.offset(13.0F, -18.0F, 5.0F));
        wl.addOrReplaceChild("wing_l_tip", CubeListBuilder.create()
                        .texOffs(60, 254).addBox(0.0F, 0.0F, -8.0F, 7.0F, 1.0F, 3.0F)
                        .texOffs(80, 254).addBox(0.0F, 0.0F, -5.0F, 6.0F, 1.0F, 3.0F)
                        .texOffs(98, 254).addBox(0.0F, 0.0F, -2.0F, 5.0F, 1.0F, 3.0F)
                        .texOffs(114, 254).addBox(0.0F, 0.0F, 1.0F, 4.0F, 1.0F, 3.0F)
                        .texOffs(128, 254).addBox(0.0F, 0.0F, 4.0F, 3.0F, 1.0F, 3.0F),
                PartPose.offset(12.0F, 0.0F, 0.0F));
        PartDefinition wr = body.addOrReplaceChild("wing_r", CubeListBuilder.create()
                        .texOffs(140, 254).addBox(-12.0F, 0.0F, -8.0F, 12.0F, 1.0F, 3.0F)
                        .texOffs(170, 254).addBox(-12.0F, 0.0F, -5.0F, 12.0F, 1.0F, 3.0F)
                        .texOffs(200, 254).addBox(-12.0F, 0.0F, -2.0F, 12.0F, 1.0F, 3.0F)
                        .texOffs(0, 258).addBox(-12.0F, 0.0F, 1.0F, 12.0F, 1.0F, 3.0F)
                        .texOffs(30, 258).addBox(-12.0F, 0.0F, 4.0F, 12.0F, 1.0F, 3.0F),
                PartPose.offset(-13.0F, -18.0F, 5.0F));
        wr.addOrReplaceChild("wing_r_tip", CubeListBuilder.create()
                        .texOffs(60, 258).addBox(-7.0F, 0.0F, -8.0F, 7.0F, 1.0F, 3.0F)
                        .texOffs(80, 258).addBox(-6.0F, 0.0F, -5.0F, 6.0F, 1.0F, 3.0F)
                        .texOffs(98, 258).addBox(-5.0F, 0.0F, -2.0F, 5.0F, 1.0F, 3.0F)
                        .texOffs(114, 258).addBox(-4.0F, 0.0F, 1.0F, 4.0F, 1.0F, 3.0F)
                        .texOffs(128, 258).addBox(-3.0F, 0.0F, 4.0F, 3.0F, 1.0F, 3.0F),
                PartPose.offset(-12.0F, 0.0F, 0.0F));

        root.addOrReplaceChild("wheel_fl", CubeListBuilder.create()
                        .texOffs(0, 178).addBox(-2.0F, -5.5F, -3.5F, 4.0F, 11.0F, 7.0F)
                        .texOffs(22, 178).addBox(-2.0F, -3.5F, -5.5F, 4.0F, 7.0F, 11.0F)
                        .texOffs(52, 178).addBox(-2.0F, -4.5F, -4.5F, 4.0F, 9.0F, 9.0F)
                        .texOffs(152, 214).addBox(-3.0F, -3.0F, -3.0F, 1.0F, 6.0F, 6.0F),
                PartPose.offset(-14.5F, 18.5F, -19.0F));
        root.addOrReplaceChild("wheel_fr", CubeListBuilder.create()
                        .texOffs(78, 178).addBox(-2.0F, -5.5F, -3.5F, 4.0F, 11.0F, 7.0F)
                        .texOffs(100, 178).addBox(-2.0F, -3.5F, -5.5F, 4.0F, 7.0F, 11.0F)
                        .texOffs(130, 178).addBox(-2.0F, -4.5F, -4.5F, 4.0F, 9.0F, 9.0F)
                        .texOffs(166, 214).addBox(2.0F, -3.0F, -3.0F, 1.0F, 6.0F, 6.0F),
                PartPose.offset(14.5F, 18.5F, -19.0F));
        root.addOrReplaceChild("wheel_rl", CubeListBuilder.create()
                        .texOffs(156, 178).addBox(-2.0F, -5.5F, -3.5F, 4.0F, 11.0F, 7.0F)
                        .texOffs(178, 178).addBox(-2.0F, -3.5F, -5.5F, 4.0F, 7.0F, 11.0F)
                        .texOffs(208, 178).addBox(-2.0F, -4.5F, -4.5F, 4.0F, 9.0F, 9.0F)
                        .texOffs(180, 214).addBox(-3.0F, -3.0F, -3.0F, 1.0F, 6.0F, 6.0F),
                PartPose.offset(-14.5F, 18.5F, 19.0F));
        root.addOrReplaceChild("wheel_rr", CubeListBuilder.create()
                        .texOffs(234, 178).addBox(-2.0F, -5.5F, -3.5F, 4.0F, 11.0F, 7.0F)
                        .texOffs(0, 196).addBox(-2.0F, -3.5F, -5.5F, 4.0F, 7.0F, 11.0F)
                        .texOffs(30, 196).addBox(-2.0F, -4.5F, -4.5F, 4.0F, 9.0F, 9.0F)
                        .texOffs(194, 214).addBox(2.0F, -3.0F, -3.0F, 1.0F, 6.0F, 6.0F),
                PartPose.offset(14.5F, 18.5F, 19.0F));

        return LayerDefinition.create(mesh, 256, 320);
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
        float amp = busy ? 0.70F + Math.min(0.35F, Math.abs(entity.carSpeed()) * 0.6F) : 0.07F;
        float freq = busy ? 0.55F + Math.min(0.5F, Math.abs(entity.carSpeed()) * 0.8F) : 0.12F;
        float flap = Mth.sin(ageInTicks * freq) * amp;
        float bend = Mth.sin(ageInTicks * freq - 0.9F) * amp * 0.7F;
        wingL.zRot = flap;
        wingLTip.zRot = bend;
        wingR.zRot = -flap;
        wingRTip.zRot = -bend;
    }
}
