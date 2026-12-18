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

/**
 * «Батёк»: коренастый мужик в спортивной куртке — борода, шрам, кибер-глаз, золотая цепь,
 * наплечники, закатанные рукава. UV-раскладка зафиксирована в tools/gen_batyok_skin.py (64x64):
 * голова 0,0 | волосы 32,0 | тело 16,16 | пр.рука 40,16 | пр.нога 0,16 | лев.нога 16,48 | лев.рука 32,48 |
 * куртка 16,32 | рукав пр. 40,32 | рукав лев. 48,48 | наплечник 0,52 | борода 0,48 | пряжка 56,32 | глаз 56,36.
 */
public final class BatyokBossModel extends HumanoidModel<NazarEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
        ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "batyok_boss"), "main");

    public BatyokBossModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition root = mesh.getRoot();

        PartDefinition head = root.getChild("head");
        head.addOrReplaceChild("beard", CubeListBuilder.create().texOffs(0, 48)
            .addBox(-3.0F, -3.0F, -5.0F, 6.0F, 3.0F, 1.0F, new CubeDeformation(0.05F)), PartPose.ZERO);
        head.addOrReplaceChild("cyber_eye", CubeListBuilder.create().texOffs(56, 36)
            .addBox(-3.5F, -4.6F, -4.7F, 3.0F, 2.0F, 1.0F), PartPose.ZERO);

        PartDefinition body = root.getChild("body");
        body.addOrReplaceChild("jacket", CubeListBuilder.create().texOffs(16, 32)
            .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.45F)), PartPose.ZERO);
        body.addOrReplaceChild("belt_buckle", CubeListBuilder.create().texOffs(56, 32)
            .addBox(-1.5F, 9.0F, -3.0F, 3.0F, 2.0F, 1.0F), PartPose.ZERO);

        PartDefinition rightArm = root.getChild("right_arm");
        rightArm.addOrReplaceChild("sleeve", CubeListBuilder.create().texOffs(40, 32)
            .addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.55F)), PartPose.ZERO);
        rightArm.addOrReplaceChild("pad", CubeListBuilder.create().texOffs(0, 52)
            .addBox(-3.0F, -3.5F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.8F)), PartPose.ZERO);

        PartDefinition leftArm = root.getChild("left_arm");
        leftArm.addOrReplaceChild("sleeve", CubeListBuilder.create().texOffs(48, 48)
            .addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.55F)), PartPose.ZERO);
        leftArm.addOrReplaceChild("pad", CubeListBuilder.create().texOffs(0, 52)
            .addBox(-1.0F, -3.5F, -2.0F, 4.0F, 2.0F, 4.0F, new CubeDeformation(0.8F)), PartPose.ZERO);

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
        } else if (entity.isAggressive() && attackTime <= 0.0F) {
            // боксёрская стойка: кулаки перед собой, лёгкое покачивание
            float bob = 0.06F * Mth.sin(ageInTicks * 0.25F);
            rightArm.xRot = -0.85F + bob;
            leftArm.xRot = -0.95F - bob;
            rightArm.zRot = 0.12F;
            leftArm.zRot = -0.12F;
        }
    }
}
