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
import ru.dfcraft.CyberScooterEntity;
import ru.dfcraft.DFcraft;

/**
 * Stunt scooter after the STUNTPRO reference: purple grip-taped deck with a black
 * logo underside, purple rails/fork/clamps, black HIC stem and bar with rubber grips,
 * two grey five-spoke wheels with purple hubs.
 *
 * Model space: y = 24 is the ground (living-entity convention), the deck top is at y = 19.
 */
public final class CyberScooterModel extends HierarchicalModel<CyberScooterEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
        ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "cyber_scooter"), "main");

    private final ModelPart root;
    private final ModelPart frontWheel;
    private final ModelPart rearWheel;
    private final ModelPart stemGroup;

    public CyberScooterModel(ModelPart root) {
        this.root = root;
        this.frontWheel = root.getChild("front_wheel");
        this.rearWheel = root.getChild("rear_wheel");
        this.stemGroup = root.getChild("stem_group");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Deck: grip tape plate on top of a black logo body, purple side rails, rear brake fender.
        root.addOrReplaceChild("deck", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.0F, 19.0F, -8.0F, 6.0F, 0.6F, 18.0F)
                .texOffs(0, 20).addBox(-3.0F, 19.6F, -8.0F, 6.0F, 2.0F, 18.0F)
                .texOffs(50, 0).addBox(-3.6F, 19.4F, -8.0F, 0.6F, 2.2F, 18.0F)
                .texOffs(50, 0).addBox(3.0F, 19.4F, -8.0F, 0.6F, 2.2F, 18.0F)
                .texOffs(50, 22).addBox(-1.6F, 18.0F, 9.2F, 3.2F, 1.2F, 4.0F),
            PartPose.ZERO);

        // Rear light on the tail of the deck.
        root.addOrReplaceChild("taillight", CubeListBuilder.create()
                .texOffs(90, 0).addBox(-1.0F, 18.4F, 13.0F, 2.0F, 0.7F, 0.6F), PartPose.ZERO);

        // Head tube stays with the frame; the fork, stem and bar steer inside stem_group.
        root.addOrReplaceChild("head_tube", CubeListBuilder.create()
                .texOffs(50, 30).addBox(-1.6F, 14.5F, -11.4F, 3.2F, 5.0F, 2.6F), PartPose.ZERO);

        // Высота руля подобрана под позу наездника (ScooterRiderPose): грипсы на ~1.16 блока
        // над землёй и ~0.37 блока впереди ступней, иначе выпрямленные руки до них не достают.
        PartDefinition stem = root.addOrReplaceChild("stem_group", CubeListBuilder.create()
                .texOffs(70, 50).addBox(-0.9F, -14.3F, -0.9F, 1.8F, 14.3F, 1.8F)      // HIC stem
                .texOffs(90, 20).addBox(-1.3F, -14.5F, -1.3F, 2.6F, 1.4F, 2.6F)       // top clamp
                .texOffs(90, 20).addBox(-1.3F, -2.0F, -1.3F, 2.6F, 1.4F, 2.6F)        // bottom clamp
                .texOffs(0, 60).addBox(-6.4F, -15.1F, -0.8F, 12.8F, 1.6F, 1.6F)       // bar
                .texOffs(40, 60).addBox(-8.4F, -15.2F, -1.0F, 2.2F, 1.8F, 2.0F)       // left grip
                .texOffs(40, 60).addBox(6.2F, -15.2F, -1.0F, 2.2F, 1.8F, 2.0F)        // right grip
                .texOffs(50, 30).addBox(-2.2F, -6.4F, -0.9F, 1.2F, 7.0F, 1.8F)        // left fork leg
                .texOffs(50, 30).addBox(1.0F, -6.4F, -0.9F, 1.2F, 7.0F, 1.8F)         // right fork leg
                .texOffs(90, 6).addBox(-1.2F, -13.2F, -2.0F, 2.4F, 1.4F, 1.2F),       // headlight
            PartPose.offsetAndRotation(0.0F, 19.6F, -9.8F, -0.14F, 0.0F, 0.0F));

        // Grey five-spoke wheels with purple hubs.
        CubeListBuilder wheel = CubeListBuilder.create().texOffs(0, 50)
            .addBox(-1.1F, -2.4F, -2.4F, 2.2F, 4.8F, 4.8F);
        root.addOrReplaceChild("front_wheel", wheel, PartPose.offset(0.0F, 21.6F, -9.8F));
        root.addOrReplaceChild("rear_wheel", wheel, PartPose.offset(0.0F, 21.6F, 10.4F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(CyberScooterEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        float spin = limbSwing * 2.1F;
        frontWheel.xRot = spin;
        rearWheel.xRot = spin;
        float steer = Mth.clamp(netHeadYaw * Mth.DEG_TO_RAD * 0.42F, -0.38F, 0.38F);
        stemGroup.yRot = steer;
        frontWheel.yRot = steer;
    }

    @Override public ModelPart root() { return root; }
}
