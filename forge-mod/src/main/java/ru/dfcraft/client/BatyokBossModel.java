package ru.dfcraft.client;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import ru.dfcraft.DFcraft;
import ru.dfcraft.NazarEntity;

/** Nazar ("Батёк") 64x64 player-layer model with 3D curly hair hat, t-shirt, denim shorts, and swing animation. */
public final class BatyokBossModel extends PlayerModel<NazarEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
        ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "batyok_boss"), "main");

    public BatyokBossModel(ModelPart root) {
        super(root, false);
    }

    public static LayerDefinition createBodyLayer() {
        return LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64);
    }

    @Override
    public void setupAnim(NazarEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        if (entity.isTelegraphing()) {
            float raise = -1.65F + 0.15F * Mth.sin(ageInTicks * 0.6F);
            rightArm.xRot = raise;
            leftArm.xRot = raise;
            rightSleeve.copyFrom(rightArm);
            leftSleeve.copyFrom(leftArm);
        }
    }
}
