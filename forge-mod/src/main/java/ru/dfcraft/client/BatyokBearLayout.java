package ru.dfcraft.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * АВТОГЕНЕРАЦИЯ: tools/gen_batyok_bear.py. Геометрию и UV правьте там, а не здесь.
 * Текстура 256x128; земля на y=24, перёд — -z.
 */
final class BatyokBearLayout {
    private BatyokBearLayout() { }

    static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition p_leg_r = root.addOrReplaceChild("leg_r",
            CubeListBuilder.create()
            .texOffs(136, 38).addBox(-4F, 0F, -4F, 8F, 11F, 8F)
            .texOffs(170, 60).addBox(-4.5F, 11F, -8F, 9F, 3F, 12F),
            PartPose.offset(-8F, 10F, 2F));
        PartDefinition p_leg_l = root.addOrReplaceChild("leg_l",
            CubeListBuilder.create()
            .texOffs(104, 38).addBox(-4F, 0F, -4F, 8F, 11F, 8F)
            .texOffs(128, 60).addBox(-4.5F, 11F, -8F, 9F, 3F, 12F),
            PartPose.offset(8F, 10F, 2F));
        PartDefinition p_torso = root.addOrReplaceChild("torso",
            CubeListBuilder.create()
            .texOffs(0, 0).addBox(-12F, -20F, -8F, 24F, 22F, 16F)
            .texOffs(80, 0).addBox(-12F, -20F, -8F, 24F, 14F, 16F, new CubeDeformation(0.6F))
            .texOffs(172, 91).addBox(-5F, -13F, -9.3F, 10F, 1F, 1F)
            .texOffs(148, 91).addBox(-5F, -15F, -9.3F, 1F, 2F, 1F)
            .texOffs(152, 91).addBox(4F, -15F, -9.3F, 1F, 2F, 1F)
            .texOffs(40, 91).addBox(-2F, -12F, -9.4F, 4F, 4F, 1F),
            PartPose.offset(0F, 8F, 2F));
        PartDefinition p_tail = p_torso.addOrReplaceChild("tail",
            CubeListBuilder.create()
            .texOffs(104, 76).addBox(-2.5F, -2.5F, 0F, 5F, 5F, 5F),
            PartPose.offset(0F, -0.5F, 7.5F));
        PartDefinition p_head = p_torso.addOrReplaceChild("head",
            CubeListBuilder.create()
            .texOffs(160, 0).addBox(-6F, -8F, -10F, 12F, 11F, 11F)
            .texOffs(54, 91).addBox(-7F, -5F, -11F, 14F, 2F, 2F)
            .texOffs(78, 76).addBox(-3.5F, -1F, -16F, 7F, 5F, 6F)
            .texOffs(106, 91).addBox(-2F, -1.5F, -16.8F, 4F, 3F, 1F)
            .texOffs(160, 91).addBox(-3.5F, 4F, -15.5F, 1F, 2F, 1F)
            .texOffs(156, 91).addBox(2.5F, 4F, -15.5F, 1F, 2F, 1F),
            PartPose.offset(0F, -15F, -6F));
        PartDefinition p_eye_r = p_head.addOrReplaceChild("eye_r",
            CubeListBuilder.create()
            .texOffs(96, 91).addBox(-2F, -1.5F, -0.5F, 4F, 3F, 1F),
            PartPose.offset(-3F, -1.5F, -10.4F));
        PartDefinition p_eye_l = p_head.addOrReplaceChild("eye_l",
            CubeListBuilder.create()
            .texOffs(86, 91).addBox(-2F, -1.5F, -0.5F, 4F, 3F, 1F),
            PartPose.offset(3F, -1.5F, -10.4F));
        PartDefinition p_antenna = p_head.addOrReplaceChild("antenna",
            CubeListBuilder.create()
            .texOffs(50, 91).addBox(-0.5F, -4F, -0.5F, 1F, 4F, 1F)
            .texOffs(144, 91).addBox(-0.5F, -6F, -0.5F, 1F, 2F, 1F),
            PartPose.offset(0F, -8F, -2F));
        PartDefinition p_jaw = p_head.addOrReplaceChild("jaw",
            CubeListBuilder.create()
            .texOffs(40, 76).addBox(-3F, 0F, -14F, 6F, 2F, 13F)
            .texOffs(168, 91).addBox(-3F, -1.5F, -13.5F, 1F, 2F, 1F)
            .texOffs(164, 91).addBox(2F, -1.5F, -13.5F, 1F, 2F, 1F),
            PartPose.offset(0F, 3.5F, -1F));
        PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r",
            CubeListBuilder.create()
            .texOffs(220, 76).addBox(-2F, -3.5F, -1F, 4F, 4F, 2F)
            .texOffs(140, 91).addBox(-2.8F, -0.5F, -0.5F, 1F, 3F, 1F),
            PartPose.offset(-5F, -7.5F, -3F));
        PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l",
            CubeListBuilder.create()
            .texOffs(208, 76).addBox(-2F, -3.5F, -1F, 4F, 4F, 2F),
            PartPose.offset(5F, -7.5F, -3F));
        PartDefinition p_arm_r = p_torso.addOrReplaceChild("arm_r",
            CubeListBuilder.create()
            .texOffs(84, 60).addBox(-5.5F, -4.5F, -5.5F, 11F, 4F, 11F)
            .texOffs(0, 38).addBox(-4F, -3F, -4F, 8F, 14F, 8F),
            PartPose.offset(-15F, -15F, -1F));
        PartDefinition p_forearm_r = p_arm_r.addOrReplaceChild("forearm_r",
            CubeListBuilder.create()
            .texOffs(68, 38).addBox(-4.5F, 0F, -4.5F, 9F, 11F, 9F)
            .texOffs(0, 60).addBox(-5F, 2F, -5F, 10F, 6F, 10F),
            PartPose.offset(0F, 11F, 0F));
        PartDefinition p_fist_r = p_forearm_r.addOrReplaceChild("fist_r",
            CubeListBuilder.create()
            .texOffs(0, 76).addBox(-5F, 0F, -5F, 10F, 5F, 10F)
            .texOffs(242, 76).addBox(-4F, 1.5F, -8F, 2F, 2F, 3F)
            .texOffs(10, 91).addBox(-1F, 1.5F, -8F, 2F, 2F, 3F)
            .texOffs(30, 91).addBox(2F, 1.5F, -8F, 2F, 2F, 3F),
            PartPose.offset(0F, 11F, 0F));
        PartDefinition p_arm_l = p_torso.addOrReplaceChild("arm_l",
            CubeListBuilder.create()
            .texOffs(40, 60).addBox(-5.5F, -4.5F, -5.5F, 11F, 4F, 11F)
            .texOffs(206, 0).addBox(-4F, -3F, -4F, 8F, 14F, 8F),
            PartPose.offset(15F, -15F, -1F));
        PartDefinition p_forearm_l = p_arm_l.addOrReplaceChild("forearm_l",
            CubeListBuilder.create()
            .texOffs(32, 38).addBox(-4.5F, 0F, -4.5F, 9F, 11F, 9F)
            .texOffs(208, 38).addBox(-5F, 2F, -5F, 10F, 6F, 10F),
            PartPose.offset(0F, 11F, 0F));
        PartDefinition p_fist_l = p_forearm_l.addOrReplaceChild("fist_l",
            CubeListBuilder.create()
            .texOffs(212, 60).addBox(-5F, 0F, -5F, 10F, 5F, 10F)
            .texOffs(232, 76).addBox(-4F, 1.5F, -8F, 2F, 2F, 3F)
            .texOffs(0, 91).addBox(-1F, 1.5F, -8F, 2F, 2F, 3F)
            .texOffs(20, 91).addBox(2F, 1.5F, -8F, 2F, 2F, 3F),
            PartPose.offset(0F, 11F, 0F));
        PartDefinition p_mortar_r = p_torso.addOrReplaceChild("mortar_r",
            CubeListBuilder.create()
            .texOffs(188, 38).addBox(-2.5F, -12F, -2.5F, 5F, 12F, 5F)
            .texOffs(160, 76).addBox(-3F, -1F, -3F, 6F, 2F, 6F),
            PartPose.offset(-8F, -17F, 7F));
        PartDefinition p_mortar_l = p_torso.addOrReplaceChild("mortar_l",
            CubeListBuilder.create()
            .texOffs(168, 38).addBox(-2.5F, -12F, -2.5F, 5F, 12F, 5F)
            .texOffs(136, 76).addBox(-3F, -1F, -3F, 6F, 2F, 6F),
            PartPose.offset(8F, -17F, 7F));
        PartDefinition p_fin_1 = p_torso.addOrReplaceChild("fin_1",
            CubeListBuilder.create()
            .texOffs(184, 76).addBox(-1F, -4F, -2F, 2F, 4F, 4F)
            .texOffs(116, 91).addBox(-1F, -6F, -1F, 2F, 2F, 2F),
            PartPose.offset(0F, -19F, -3F));
        PartDefinition p_fin_2 = p_torso.addOrReplaceChild("fin_2",
            CubeListBuilder.create()
            .texOffs(124, 76).addBox(-1F, -5F, -2F, 2F, 5F, 4F)
            .texOffs(124, 91).addBox(-1F, -7F, -1F, 2F, 2F, 2F),
            PartPose.offset(0F, -19F, 2F));
        PartDefinition p_fin_3 = p_torso.addOrReplaceChild("fin_3",
            CubeListBuilder.create()
            .texOffs(196, 76).addBox(-1F, -3F, -2F, 2F, 3F, 4F)
            .texOffs(132, 91).addBox(-1F, -5F, -1F, 2F, 2F, 2F),
            PartPose.offset(0F, -19F, 7F));

        return LayerDefinition.create(mesh, 256, 128);
    }
}
