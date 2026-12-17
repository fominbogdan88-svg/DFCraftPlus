package ru.dfcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import ru.dfcraft.DFcraft;

/** Backpack-style Sandevistan shell worn on the player's back. */
public final class SandevistanBackModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "sandevistan_back"), "main");

    private final ModelPart back;

    public SandevistanBackModel(ModelPart root) {
        this.back = root.getChild("back");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // Coordinates are relative to the player model's body part pivot.
        root.addOrReplaceChild("back", CubeListBuilder.create().texOffs(0, 0)
                .addBox(-3.5F, -10.0F, 2.0F, 7.0F, 10.0F, 2.5F)
                .texOffs(20, 0)
                .addBox(-2.5F, -8.5F, 4.3F, 5.0F, 7.0F, 1.0F),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 32, 16);
    }

    public void render(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        back.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
