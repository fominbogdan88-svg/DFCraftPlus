package ru.dfcraft.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import ru.dfcraft.DFcraft;

/** Носимая 3D-модель «Траков Назара»: объёмные кроссовки вместо ванильных сапог. ГЕНЕРИРУЕТСЯ tools/gen_assets.py. */
public final class SneakerArmorModel extends HumanoidModel<LivingEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "cyber_sneakers"), "main");

    public SneakerArmorModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                        .texOffs(22, 0).addBox(-3.0F, 11.0F, -4.0F, 6.0F, 1.0F, 8.0F)
                        .texOffs(0, 10).addBox(-3.0F, 10.0F, -4.0F, 6.0F, 1.0F, 8.0F)
                        .texOffs(28, 10).addBox(-3.0F, 9.0F, -4.0F, 6.0F, 1.0F, 8.0F)
                        .texOffs(0, 19).addBox(-3.0F, 8.0F, -4.0F, 6.0F, 1.0F, 8.0F)
                        .texOffs(10, 28).addBox(-2.5F, 5.0F, -5.0F, 5.0F, 3.0F, 2.0F)
                        .texOffs(0, 0).addBox(-2.5F, 4.0F, -3.0F, 5.0F, 4.0F, 6.0F)
                        .texOffs(28, 19).addBox(-3.0F, 3.0F, -3.0F, 6.0F, 2.0F, 6.0F)
                        .texOffs(24, 28).addBox(-2.5F, 4.0F, 3.0F, 5.0F, 4.0F, 1.0F)
                        .texOffs(44, 28).addBox(-1.5F, 2.0F, 3.0F, 3.0F, 2.0F, 1.0F)
                        .texOffs(36, 28).addBox(-1.5F, 3.0F, -3.5F, 3.0F, 4.0F, 1.0F)
                        .texOffs(52, 19).addBox(2.5F, 5.0F, -2.0F, 1.0F, 3.0F, 4.0F)
                        .texOffs(0, 28).addBox(-3.5F, 5.0F, -2.0F, 1.0F, 3.0F, 4.0F),
                PartPose.offset(-1.9F, 12.0F, 0.0F));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                        .texOffs(22, 0).addBox(-3.0F, 11.0F, -4.0F, 6.0F, 1.0F, 8.0F)
                        .texOffs(0, 10).addBox(-3.0F, 10.0F, -4.0F, 6.0F, 1.0F, 8.0F)
                        .texOffs(28, 10).addBox(-3.0F, 9.0F, -4.0F, 6.0F, 1.0F, 8.0F)
                        .texOffs(0, 19).addBox(-3.0F, 8.0F, -4.0F, 6.0F, 1.0F, 8.0F)
                        .texOffs(10, 28).addBox(-2.5F, 5.0F, -5.0F, 5.0F, 3.0F, 2.0F)
                        .texOffs(0, 0).addBox(-2.5F, 4.0F, -3.0F, 5.0F, 4.0F, 6.0F)
                        .texOffs(28, 19).addBox(-3.0F, 3.0F, -3.0F, 6.0F, 2.0F, 6.0F)
                        .texOffs(24, 28).addBox(-2.5F, 4.0F, 3.0F, 5.0F, 4.0F, 1.0F)
                        .texOffs(44, 28).addBox(-1.5F, 2.0F, 3.0F, 3.0F, 2.0F, 1.0F)
                        .texOffs(36, 28).addBox(-1.5F, 3.0F, -3.5F, 3.0F, 4.0F, 1.0F)
                        .texOffs(52, 19).addBox(2.5F, 5.0F, -2.0F, 1.0F, 3.0F, 4.0F)
                        .texOffs(0, 28).addBox(-3.5F, 5.0F, -2.0F, 1.0F, 3.0F, 4.0F),
                PartPose.offset(1.9F, 12.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 64);
    }
}
