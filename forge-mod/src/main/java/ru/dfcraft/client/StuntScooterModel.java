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
import ru.dfcraft.CyberScooterEntity;
import ru.dfcraft.DFcraft;

/**
 * ФАЙЛ СГЕНЕРИРОВАН tools/gen_stunt_scooter.py — детали и UV правятся там, а не здесь.
 *
 * Трюковый самокат «PRO 2025»: хромированный T-bar, чёрные грипсы, полированная дека с чёрной
 * шкуркой и граффити снизу, чёрные PU-колёса с алюминиевыми сердечниками.
 *
 * Иерархия: root -> tilt (наклон руля назад) -> steer (поворот руля) -> front_wheel (вращение).
 * Модель стоит на y = 24 (земля), перед самоката — отрицательный z.
 */
public final class StuntScooterModel extends HierarchicalModel<CyberScooterEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
        ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "cyber_scooter"), "main");

    /** Радиус колеса 3 px (0.1875 блока): угол = путь / радиус, а limbSwing = 4 * путь. */
    private static final float WHEEL_SPIN_PER_LIMB_SWING = 1.33F;

    private final ModelPart root;
    private final ModelPart steer;
    private final ModelPart frontWheel;
    private final ModelPart rearWheel;

    public StuntScooterModel(ModelPart root) {
        this.root = root;
        this.steer = root.getChild("tilt").getChild("steer");
        this.frontWheel = steer.getChild("front_wheel");
        this.rearWheel = root.getChild("rear_wheel");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Дека, заднее крыло, перья задней вилки и ось.
        root.addOrReplaceChild("frame", CubeListBuilder.create()
            .texOffs(0, 0).addBox(-3F, 19F, -5F, 6F, 2F, 16F)
            .texOffs(28, 18).addBox(-2F, 17F, 11F, 4F, 1F, 6F)
            .texOffs(44, 0).addBox(1F, 18F, 10F, 1F, 5F, 7F)
            .texOffs(60, 0).addBox(-2F, 18F, 10F, 1F, 5F, 7F)
            .texOffs(30, 28).addBox(-3F, 20F, 13F, 6F, 2F, 1F),
            PartPose.ZERO);

        root.addOrReplaceChild("rear_wheel", CubeListBuilder.create()
            .texOffs(104, 0).addBox(-1F, -3F, -2F, 2F, 6F, 4F)
            .texOffs(0, 18).addBox(-1F, -2F, -3F, 2F, 4F, 6F)
            .texOffs(20, 28).addBox(-1.5F, -1F, -1F, 3F, 2F, 2F),
            PartPose.offset(0F, 21F, 13.5F));

        // Наклон руля назад — отдельная группа, чтобы поворот (steer) шёл вокруг НАКЛОННОЙ оси.
        PartDefinition tilt = root.addOrReplaceChild("tilt", CubeListBuilder.create(),
            PartPose.offsetAndRotation(0F, 21F, -8.5F, -0.21F, 0.0F, 0.0F));
        PartDefinition steer = tilt.addOrReplaceChild("steer", CubeListBuilder.create()
            .texOffs(16, 18).addBox(1F, -5F, -1F, 1F, 6F, 2F)
            .texOffs(22, 18).addBox(-2F, -5F, -1F, 1F, 6F, 2F)
            .texOffs(68, 18).addBox(-2F, -7F, -1.5F, 4F, 2F, 3F)
            .texOffs(48, 18).addBox(-1.5F, -10F, -1.5F, 3F, 3F, 3F)
            .texOffs(60, 18).addBox(-1F, -14F, -1F, 2F, 4F, 2F)
            .texOffs(82, 18).addBox(-1.5F, -13F, -1.5F, 3F, 1F, 3F)
            .texOffs(94, 18).addBox(-5F, -16F, -1F, 10F, 2F, 2F)
            .texOffs(118, 18).addBox(5F, -16F, -1F, 3F, 2F, 2F)
            .texOffs(0, 28).addBox(-8F, -16F, -1F, 3F, 2F, 2F),
            PartPose.ZERO);
        steer.addOrReplaceChild("front_wheel", CubeListBuilder.create()
            .texOffs(76, 0).addBox(-1F, -3F, -2F, 2F, 6F, 4F)
            .texOffs(88, 0).addBox(-1F, -2F, -3F, 2F, 4F, 6F)
            .texOffs(10, 28).addBox(-1.5F, -1F, -1F, 3F, 2F, 2F),
            PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(CyberScooterEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        float spin = limbSwing * WHEEL_SPIN_PER_LIMB_SWING;
        frontWheel.xRot = spin;
        rearWheel.xRot = spin;
        // Руль поворачивается туда же, куда водитель крутит камеру (см. ScooterAnim.steerAngle).
        steer.yRot = ScooterAnim.steerAngle(entity, ageInTicks - entity.tickCount);
    }

    @Override public ModelPart root() { return root; }
}
