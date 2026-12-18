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

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Mercedes-Benz G-Class (W463) 1:1 — «большой гелик».
 *
 * ФАЙЛ СГЕНЕРИРОВАН редактором «DFcraft Gelik Studio»: 402 частей, 669 кубов, текстура 1024x1024.
 * Геометрия и UV совпадают с gelik*.png из того же архива — не правьте кубы руками, меняйте модель в редакторе.
 *
 * Масштаб: 1 единица модели = 1/32 блока, поэтому GelikRenderer рисует модель со scale(0.5F)
 * (текстура получает плотность 32 пикселя на блок). Длина машины 4.8 блока, ширина 2.1, высота 1.95.
 *
 * Задние двери крепятся к крыше и работают как крылья: раскрываются почти горизонтально и машут,
 * пока в машине есть пассажир или она едет. На стоянке — закрыты.
 */
public final class GelikModel extends HierarchicalModel<AbstractCarEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "gelik"), "main");

    /** Модель построена в 1/32 блока, рендерер умножает на это число. */
    public static final float MODEL_SCALE = 0.5F;

    // --- параметры «крыльев» (рад / тики) ---
    private static final float WING_BASE = 1.45F;
    private static final float WING_AMP = 0.62F;
    private static final float WING_FREQ = 0.42F;
    private static final float TIP_BASE = 0.12F;
    private static final float TIP_AMP = 0.34F;
    private static final float TIP_LAG = 0.95F;
    private static final float OPEN_RATE = 0.055F;

    /** Состояние раскрытия дверей на клиенте: [открытие 0..1, прошлый ageInTicks, накопленная фаза]. */
    private static final Map<AbstractCarEntity, float[]> WINGS = new WeakHashMap<>();

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart doorL, doorLTip, doorR, doorRTip;
    private final ModelPart wheelFL, wheelFLSpin, wheelFR, wheelFRSpin, wheelRL, wheelRR;

    public GelikModel(ModelPart root) {
        this.root = root;
        this.body = root.getChild("body");
        this.doorL = body.getChild("door_l");
        this.doorLTip = doorL.getChild("door_l_tip");
        this.doorR = body.getChild("door_r");
        this.doorRTip = doorR.getChild("door_r_tip");
        this.wheelFL = root.getChild("wheel_fl");
        this.wheelFLSpin = wheelFL.getChild("wheel_fl_spin");
        this.wheelFR = root.getChild("wheel_fr");
        this.wheelFRSpin = wheelFR.getChild("wheel_fr_spin");
        this.wheelRL = root.getChild("wheel_rl");
        this.wheelRR = root.getChild("wheel_rr");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p0 = root.addOrReplaceChild("wheel_fl", CubeListBuilder.create()
                .texOffs(195, 586).addBox(0.6F, -9.6F, -1.8F, 2.9F, 5.0F, 7.6F)
                .texOffs(250, 625).addBox(-0.4F, -9.0F, -0.8F, 1.0F, 4.0F, 5.6F)
                , PartPose.offset(26.0F, 10.5F, -45.0F));
        parts0(p0);
        PartDefinition p57 = root.addOrReplaceChild("wheel_fr", CubeListBuilder.create()
                .texOffs(217, 586).addBox(-3.5F, -9.6F, -1.8F, 2.9F, 5.0F, 7.6F)
                .texOffs(265, 625).addBox(-0.6F, -9.0F, -0.8F, 1.0F, 4.0F, 5.6F)
                , PartPose.offset(-26.0F, 10.5F, -45.0F));
        parts3(p57);
        PartDefinition p114 = root.addOrReplaceChild("wheel_rl", CubeListBuilder.create()
                .texOffs(753, 445).addBox(-4.5F, -9.8F, -4.059F, 1.8F, 19.6F, 8.119F)
                .texOffs(891, 481).addBox(1.65F, -8.3F, -3.438F, 1.1F, 16.6F, 6.876F)
                .texOffs(718, 586).addBox(-3.3F, -4.2F, -1.74F, 5.0F, 8.4F, 3.479F)
                .texOffs(341, 534).addBox(4.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                .texOffs(360, 636).addBox(4.2F, -2.7F, -1.118F, 1.2F, 5.4F, 2.237F)
                .texOffs(284, 645).addBox(5.35F, -1.7F, -1.7F, 0.5F, 3.4F, 3.4F)
                .texOffs(501, 660).addBox(4.9F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offset(26.0F, 10.5F, 45.0F));
        parts6(p114);
        parts7(p114);
        PartDefinition p170 = root.addOrReplaceChild("wheel_rr", CubeListBuilder.create()
                .texOffs(837, 445).addBox(2.7F, -9.8F, -4.059F, 1.8F, 19.6F, 8.119F)
                .texOffs(959, 481).addBox(-2.75F, -8.3F, -3.438F, 1.1F, 16.6F, 6.876F)
                .texOffs(790, 586).addBox(-1.7F, -4.2F, -1.74F, 5.0F, 8.4F, 3.479F)
                .texOffs(376, 534).addBox(-5.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                .texOffs(392, 636).addBox(-5.4F, -2.7F, -1.118F, 1.2F, 5.4F, 2.237F)
                .texOffs(293, 645).addBox(-5.85F, -1.7F, -1.7F, 0.5F, 3.4F, 3.4F)
                .texOffs(526, 660).addBox(-5.6F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offset(-26.0F, 10.5F, 45.0F));
        parts8(p170);
        parts9(p170);
        PartDefinition p226 = root.addOrReplaceChild("brake_rl", CubeListBuilder.create()
                .texOffs(239, 586).addBox(0.6F, -9.6F, -1.8F, 2.9F, 5.0F, 7.6F)
                .texOffs(280, 625).addBox(-0.4F, -9.0F, -0.8F, 1.0F, 4.0F, 5.6F)
                , PartPose.offset(26.0F, 10.5F, 45.0F));
        PartDefinition p227 = root.addOrReplaceChild("brake_rr", CubeListBuilder.create()
                .texOffs(261, 586).addBox(-3.5F, -9.6F, -1.8F, 2.9F, 5.0F, 7.6F)
                .texOffs(295, 625).addBox(-0.6F, -9.0F, -0.8F, 1.0F, 4.0F, 5.6F)
                , PartPose.offset(-26.0F, 10.5F, 45.0F));
        PartDefinition p228 = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-20.0F, 9.5F, -70.5F, 40.0F, 2.5F, 143.5F)
                .texOffs(0, 243).addBox(20.0F, 7.0F, -27.0F, 8.0F, 3.0F, 54.0F)
                .texOffs(779, 356).addBox(14.0F, 9.0F, 38.0F, 3.0F, 2.8F, 38.0F)
                .texOffs(680, 243).addBox(19.5F, -11.0F, -62.0F, 1.0F, 21.0F, 34.0F)
                .texOffs(751, 243).addBox(19.5F, -11.0F, 28.0F, 1.0F, 21.0F, 34.0F)
                .texOffs(283, 406).addBox(19.5F, -11.0F, -62.0F, 8.5F, 2.5F, 34.0F)
                .texOffs(369, 406).addBox(19.5F, -11.0F, 28.0F, 8.5F, 2.5F, 34.0F)
                .texOffs(125, 243).addBox(-28.0F, 7.0F, -27.0F, 8.0F, 3.0F, 54.0F)
                .texOffs(862, 356).addBox(-17.0F, 9.0F, 38.0F, 3.0F, 2.8F, 38.0F)
                .texOffs(822, 243).addBox(-20.5F, -11.0F, -62.0F, 1.0F, 21.0F, 34.0F)
                .texOffs(893, 243).addBox(-20.5F, -11.0F, 28.0F, 1.0F, 21.0F, 34.0F)
                .texOffs(455, 406).addBox(-28.0F, -11.0F, -62.0F, 8.5F, 2.5F, 34.0F)
                .texOffs(541, 406).addBox(-28.0F, -11.0F, 28.0F, 8.5F, 2.5F, 34.0F)
                .texOffs(433, 645).addBox(-24.0F, 8.0F, -46.5F, 48.0F, 3.0F, 3.0F)
                .texOffs(536, 645).addBox(-24.0F, 8.0F, 43.5F, 48.0F, 3.0F, 3.0F)
                .texOffs(125, 586).addBox(-4.5F, 8.0F, -49.0F, 9.0F, 4.5F, 8.0F)
                .texOffs(160, 586).addBox(-4.5F, 8.0F, 41.0F, 9.0F, 4.5F, 8.0F)
                .texOffs(297, 147).addBox(-1.5F, 8.0F, -45.0F, 3.0F, 3.0F, 90.0F)
                .texOffs(231, 406).addBox(28.0F, -19.0F, -72.0F, 3.0F, 28.0F, 9.5F)
                .texOffs(818, 147).addBox(28.0F, -19.0F, -27.5F, 3.0F, 28.0F, 31.5F)
                .texOffs(945, 356).addBox(28.0F, -19.0F, 62.5F, 3.0F, 28.0F, 12.5F)
                .texOffs(75, 509).addBox(28.0F, -19.0F, -30.447F, 3.0F, 18.506F, 2.977F)
                .texOffs(674, 534).addBox(28.0F, -19.0F, -33.363F, 3.0F, 13.925F, 2.977F)
                .texOffs(474, 554).addBox(28.0F, -19.0F, -36.28F, 3.0F, 11.286F, 2.977F)
                .texOffs(283, 586).addBox(28.0F, -19.0F, -39.197F, 3.0F, 9.591F, 2.977F)
                .texOffs(862, 586).addBox(28.0F, -19.0F, -42.113F, 3.0F, 8.556F, 2.977F)
                .texOffs(875, 586).addBox(28.0F, -19.0F, -45.03F, 3.0F, 8.061F, 2.977F)
                .texOffs(888, 586).addBox(28.0F, -19.0F, -47.947F, 3.0F, 8.061F, 2.977F)
                .texOffs(901, 586).addBox(28.0F, -19.0F, -50.863F, 3.0F, 8.556F, 2.977F)
                .texOffs(296, 586).addBox(28.0F, -19.0F, -53.78F, 3.0F, 9.591F, 2.977F)
                .texOffs(487, 554).addBox(28.0F, -19.0F, -56.697F, 3.0F, 11.286F, 2.977F)
                .texOffs(687, 534).addBox(28.0F, -19.0F, -59.613F, 3.0F, 13.925F, 2.977F)
                .texOffs(88, 509).addBox(28.0F, -19.0F, -62.53F, 3.0F, 18.506F, 2.977F)
                .texOffs(101, 509).addBox(28.0F, -19.0F, 59.553F, 3.0F, 18.506F, 2.977F)
                .texOffs(700, 534).addBox(28.0F, -19.0F, 56.637F, 3.0F, 13.925F, 2.977F)
                .texOffs(500, 554).addBox(28.0F, -19.0F, 53.72F, 3.0F, 11.286F, 2.977F)
                .texOffs(309, 586).addBox(28.0F, -19.0F, 50.803F, 3.0F, 9.591F, 2.977F)
                .texOffs(914, 586).addBox(28.0F, -19.0F, 47.887F, 3.0F, 8.556F, 2.977F)
                .texOffs(927, 586).addBox(28.0F, -19.0F, 44.97F, 3.0F, 8.061F, 2.977F)
                .texOffs(940, 586).addBox(28.0F, -19.0F, 42.053F, 3.0F, 8.061F, 2.977F)
                .texOffs(953, 586).addBox(28.0F, -19.0F, 39.137F, 3.0F, 8.556F, 2.977F)
                .texOffs(322, 586).addBox(28.0F, -19.0F, 36.22F, 3.0F, 9.591F, 2.977F)
                .texOffs(513, 554).addBox(28.0F, -19.0F, 33.303F, 3.0F, 11.286F, 2.977F)
                .texOffs(713, 534).addBox(28.0F, -19.0F, 30.387F, 3.0F, 13.925F, 2.977F)
                .texOffs(114, 509).addBox(28.0F, -19.0F, 27.47F, 3.0F, 18.506F, 2.977F)
                .texOffs(627, 406).addBox(28.6F, 4.0F, -27.5F, 2.9F, 5.0F, 31.5F)
                .texOffs(250, 243).addBox(31.0F, 7.0F, -27.5F, 3.0F, 2.0F, 54.5F)
                .texOffs(0, 301).addBox(34.0F, 7.3F, -26.5F, 0.6F, 1.4F, 52.5F)
                .texOffs(235, 601).addBox(31.0F, -15.0F, -8.5F, 1.5F, 1.8F, 8.5F)
                .texOffs(190, 653).addBox(31.0F, -17.2F, -8.2F, 1.7F, 2.0F, 3.7F)
                .texOffs(277, 601).addBox(31.0F, -9.0F, -60.0F, 0.4F, 3.0F, 8.0F)
                .texOffs(581, 625).addBox(24.6F, -20.0F, -61.2F, 5.0F, 1.0F, 7.4F)
                .texOffs(254, 636).addBox(25.2F, -22.0F, -60.5F, 3.8F, 2.0F, 6.0F)
                .texOffs(142, 660).addBox(26.8F, -25.2F, -59.7F, 0.7F, 3.2F, 0.7F)
                .texOffs(414, 356).addBox(26.0F, -19.0F, -72.0F, 5.0F, 1.5F, 44.5F)
                .texOffs(257, 406).addBox(-31.0F, -19.0F, -72.0F, 3.0F, 28.0F, 9.5F)
                .texOffs(888, 147).addBox(-31.0F, -19.0F, -27.5F, 3.0F, 28.0F, 31.5F)
                .texOffs(977, 356).addBox(-31.0F, -19.0F, 62.5F, 3.0F, 28.0F, 12.5F)
                .texOffs(127, 509).addBox(-31.0F, -19.0F, -30.447F, 3.0F, 18.506F, 2.977F)
                .texOffs(726, 534).addBox(-31.0F, -19.0F, -33.363F, 3.0F, 13.925F, 2.977F)
                .texOffs(526, 554).addBox(-31.0F, -19.0F, -36.28F, 3.0F, 11.286F, 2.977F)
                .texOffs(335, 586).addBox(-31.0F, -19.0F, -39.197F, 3.0F, 9.591F, 2.977F)
                .texOffs(966, 586).addBox(-31.0F, -19.0F, -42.113F, 3.0F, 8.556F, 2.977F)
                .texOffs(979, 586).addBox(-31.0F, -19.0F, -45.03F, 3.0F, 8.061F, 2.977F)
                .texOffs(992, 586).addBox(-31.0F, -19.0F, -47.947F, 3.0F, 8.061F, 2.977F)
                .texOffs(1005, 586).addBox(-31.0F, -19.0F, -50.863F, 3.0F, 8.556F, 2.977F)
                .texOffs(348, 586).addBox(-31.0F, -19.0F, -53.78F, 3.0F, 9.591F, 2.977F)
                .texOffs(539, 554).addBox(-31.0F, -19.0F, -56.697F, 3.0F, 11.286F, 2.977F)
                .texOffs(739, 534).addBox(-31.0F, -19.0F, -59.613F, 3.0F, 13.925F, 2.977F)
                .texOffs(140, 509).addBox(-31.0F, -19.0F, -62.53F, 3.0F, 18.506F, 2.977F)
                .texOffs(153, 509).addBox(-31.0F, -19.0F, 59.553F, 3.0F, 18.506F, 2.977F)
                .texOffs(752, 534).addBox(-31.0F, -19.0F, 56.637F, 3.0F, 13.925F, 2.977F)
                .texOffs(552, 554).addBox(-31.0F, -19.0F, 53.72F, 3.0F, 11.286F, 2.977F)
                .texOffs(361, 586).addBox(-31.0F, -19.0F, 50.803F, 3.0F, 9.591F, 2.977F)
                .texOffs(0, 601).addBox(-31.0F, -19.0F, 47.887F, 3.0F, 8.556F, 2.977F)
                .texOffs(13, 601).addBox(-31.0F, -19.0F, 44.97F, 3.0F, 8.061F, 2.977F)
                .texOffs(26, 601).addBox(-31.0F, -19.0F, 42.053F, 3.0F, 8.061F, 2.977F)
                .texOffs(39, 601).addBox(-31.0F, -19.0F, 39.137F, 3.0F, 8.556F, 2.977F)
                .texOffs(374, 586).addBox(-31.0F, -19.0F, 36.22F, 3.0F, 9.591F, 2.977F)
                .texOffs(565, 554).addBox(-31.0F, -19.0F, 33.303F, 3.0F, 11.286F, 2.977F)
                .texOffs(765, 534).addBox(-31.0F, -19.0F, 30.387F, 3.0F, 13.925F, 2.977F)
                .texOffs(166, 509).addBox(-31.0F, -19.0F, 27.47F, 3.0F, 18.506F, 2.977F)
                .texOffs(697, 406).addBox(-31.5F, 4.0F, -27.5F, 2.9F, 5.0F, 31.5F)
                .texOffs(366, 243).addBox(-34.0F, 7.0F, -27.5F, 3.0F, 2.0F, 54.5F)
                .texOffs(108, 301).addBox(-34.6F, 7.3F, -26.5F, 0.6F, 1.4F, 52.5F)
                .texOffs(256, 601).addBox(-32.5F, -15.0F, -8.5F, 1.5F, 1.8F, 8.5F)
                .texOffs(202, 653).addBox(-32.7F, -17.2F, -8.2F, 1.7F, 2.0F, 3.7F)
                .texOffs(295, 601).addBox(-31.4F, -9.0F, -60.0F, 0.4F, 3.0F, 8.0F)
                .texOffs(607, 625).addBox(-29.6F, -20.0F, -61.2F, 5.0F, 1.0F, 7.4F)
                .texOffs(275, 636).addBox(-29.0F, -22.0F, -60.5F, 3.8F, 2.0F, 6.0F)
                .texOffs(146, 660).addBox(-27.5F, -25.2F, -59.7F, 0.7F, 3.2F, 0.7F)
                .texOffs(514, 356).addBox(-31.0F, -19.0F, -72.0F, 5.0F, 1.5F, 44.5F)
                .texOffs(221, 356).addBox(-26.0F, -19.0F, -71.0F, 52.0F, 1.5F, 44.0F)
                .texOffs(0, 406).addBox(-12.0F, -20.2F, -66.0F, 24.0F, 1.2F, 36.0F)
                .texOffs(431, 301).addBox(-26.0F, -17.5F, -70.0F, 52.0F, 9.0F, 42.5F)
                .texOffs(621, 301).addBox(-20.0F, -8.5F, -70.0F, 40.0F, 8.5F, 42.5F)
                .texOffs(0, 636).addBox(-28.5F, -20.4F, -29.5F, 57.0F, 1.4F, 6.0F)
                .texOffs(150, 660).addBox(-24.0F, -21.2F, -26.4F, 21.0F, 0.8F, 1.4F)
                .texOffs(196, 660).addBox(-22.0F, -21.2F, -28.2F, 21.0F, 0.8F, 1.4F)
                .texOffs(179, 509).addBox(-27.0F, -18.0F, -72.5F, 54.0F, 18.0F, 2.5F)
                .texOffs(385, 554).addBox(-13.0F, -16.0F, -74.0F, 26.0F, 12.5F, 1.7F)
                .texOffs(419, 653).addBox(-14.4F, -17.6F, -74.3F, 28.8F, 1.6F, 2.1F)
                .texOffs(482, 653).addBox(-14.4F, -3.7F, -74.3F, 28.8F, 1.5F, 2.1F)
                .texOffs(578, 554).addBox(-14.4F, -16.0F, -74.3F, 1.4F, 12.4F, 2.1F)
                .texOffs(586, 554).addBox(13.0F, -16.0F, -74.3F, 1.4F, 12.4F, 2.1F)
                .texOffs(595, 653).addBox(-3.6F, -11.491F, -74.65F, 7.2F, 2.982F, 0.7F)
                .texOffs(252, 645).addBox(-2.9F, -12.9F, -75.3F, 5.8F, 5.8F, 0.4F)
                .texOffs(639, 645).addBox(17.4F, -13.712F, -72.85F, 10.2F, 4.225F, 1.7F)
                .texOffs(839, 645).addBox(18.1F, -13.423F, -73.3F, 8.8F, 3.645F, 2.2F)
                .texOffs(678, 653).addBox(20.0F, -12.636F, -73.85F, 5.0F, 2.071F, 1.0F)
                .texOffs(379, 660).addBox(20.8F, -12.304F, -74.2F, 3.4F, 1.408F, 0.6F)
                .texOffs(691, 653).addBox(14.1F, 1.506F, -77.75F, 4.8F, 1.988F, 1.1F)
                .texOffs(299, 660).addBox(14.7F, 1.754F, -77.9F, 3.6F, 1.491F, 0.8F)
                .texOffs(136, 653).addBox(23.0F, 3.5F, -79.5F, 3.5F, 3.0F, 3.0F)
                .texOffs(164, 653).addBox(30.5F, -26.2F, -25.0F, 3.0F, 2.4F, 3.0F)
                .texOffs(618, 534).addBox(33.0F, -34.2F, -26.0F, 7.0F, 10.0F, 6.2F)
                .texOffs(763, 625).addBox(33.4F, -33.4F, -19.9F, 6.2F, 8.4F, 0.6F)
                .texOffs(120, 660).addBox(37.0F, -31.4F, -26.4F, 3.2F, 2.0F, 1.8F)
                .texOffs(664, 645).addBox(-27.6F, -13.712F, -72.85F, 10.2F, 4.225F, 1.7F)
                .texOffs(862, 645).addBox(-26.9F, -13.423F, -73.3F, 8.8F, 3.645F, 2.2F)
                .texOffs(704, 653).addBox(-25.0F, -12.636F, -73.85F, 5.0F, 2.071F, 1.0F)
                .texOffs(388, 660).addBox(-24.2F, -12.304F, -74.2F, 3.4F, 1.408F, 0.6F)
                .texOffs(717, 653).addBox(-18.9F, 1.506F, -77.75F, 4.8F, 1.988F, 1.1F)
                .texOffs(309, 660).addBox(-18.3F, 1.754F, -77.9F, 3.6F, 1.491F, 0.8F)
                .texOffs(150, 653).addBox(-26.5F, 3.5F, -79.5F, 3.5F, 3.0F, 3.0F)
                .texOffs(177, 653).addBox(-33.5F, -26.2F, -25.0F, 3.0F, 2.4F, 3.0F)
                .texOffs(646, 534).addBox(-40.0F, -34.2F, -26.0F, 7.0F, 10.0F, 6.2F)
                .texOffs(778, 625).addBox(-39.6F, -33.4F, -19.9F, 6.2F, 8.4F, 0.6F)
                .texOffs(131, 660).addBox(-40.2F, -31.4F, -26.4F, 3.2F, 2.0F, 1.8F)
                .texOffs(594, 509).addBox(-31.5F, -4.5F, -77.0F, 63.0F, 12.5F, 7.0F)
                .texOffs(328, 625).addBox(-31.5F, -5.4F, -77.2F, 63.0F, 0.9F, 7.2F)
                .texOffs(470, 625).addBox(-25.0F, 5.0F, -77.4F, 50.0F, 4.0F, 4.9F)
                .texOffs(127, 636).addBox(-10.5F, -1.0F, -77.7F, 21.0F, 6.8F, 0.7F)
                .texOffs(273, 481).addBox(-27.0F, -26.0F, 74.0F, 54.0F, 22.0F, 3.0F)
                .texOffs(442, 554).addBox(22.5F, -38.0F, 74.0F, 4.5F, 12.0F, 3.0F)
                .texOffs(458, 554).addBox(-27.0F, -38.0F, 74.0F, 4.5F, 12.0F, 3.0F)
                .texOffs(250, 653).addBox(-27.0F, -38.0F, 74.0F, 54.0F, 1.8F, 3.0F)
                .texOffs(52, 601).addBox(-22.5F, -36.2F, 74.0F, 45.0F, 10.2F, 0.5F)
                .texOffs(767, 406).addBox(27.0F, -38.0F, 74.0F, 4.0F, 34.0F, 3.0F)
                .texOffs(365, 653).addBox(27.3F, -26.0F, 77.0F, 3.4F, 3.6F, 0.6F)
                .texOffs(310, 625).addBox(27.3F, -22.4F, 77.0F, 3.4F, 9.4F, 0.6F)
                .texOffs(374, 653).addBox(27.3F, -13.0F, 77.0F, 3.4F, 3.8F, 0.6F)
                .texOffs(383, 653).addBox(27.3F, -9.2F, 77.0F, 3.4F, 3.8F, 0.6F)
                .texOffs(0, 660).addBox(24.0F, 0.0F, 77.5F, 5.0F, 3.5F, 0.5F)
                .texOffs(0, 653).addBox(16.2F, 3.247F, 76.6F, 4.6F, 1.905F, 3.4F)
                .texOffs(551, 660).addBox(16.95F, 3.558F, 79.9F, 3.1F, 1.284F, 0.4F)
                .texOffs(782, 406).addBox(-31.0F, -38.0F, 74.0F, 4.0F, 34.0F, 3.0F)
                .texOffs(392, 653).addBox(-30.7F, -26.0F, 77.0F, 3.4F, 3.6F, 0.6F)
                .texOffs(319, 625).addBox(-30.7F, -22.4F, 77.0F, 3.4F, 9.4F, 0.6F)
                .texOffs(401, 653).addBox(-30.7F, -13.0F, 77.0F, 3.4F, 3.8F, 0.6F)
                .texOffs(410, 653).addBox(-30.7F, -9.2F, 77.0F, 3.4F, 3.8F, 0.6F)
                .texOffs(12, 660).addBox(-29.0F, 0.0F, 77.5F, 5.0F, 3.5F, 0.5F)
                .texOffs(17, 653).addBox(-20.8F, 3.247F, 76.6F, 4.6F, 1.905F, 3.4F)
                .texOffs(559, 660).addBox(-20.05F, 3.558F, 79.9F, 3.1F, 1.284F, 0.4F)
                .texOffs(242, 660).addBox(-7.5F, -38.2F, 77.0F, 15.0F, 1.5F, 0.9F)
                .texOffs(0, 534).addBox(-31.5F, -4.0F, 71.0F, 63.0F, 12.0F, 6.6F)
                .texOffs(793, 625).addBox(-28.5F, -4.9F, 71.0F, 57.0F, 0.9F, 6.6F)
                .texOffs(172, 636).addBox(-10.5F, -0.5F, 77.6F, 21.0F, 6.5F, 0.7F)
                .texOffs(571, 653).addBox(9.0F, -21.5F, 77.0F, 11.0F, 3.0F, 0.5F)
                .texOffs(545, 653).addBox(-20.0F, -21.5F, 77.0F, 12.0F, 3.0F, 0.5F)
                .texOffs(792, 534).addBox(-14.2F, -16.825F, 77.3F, 28.4F, 5.649F, 9.4F)
                .texOffs(549, 586).addBox(-5.5F, -19.5F, 86.7F, 11.0F, 11.0F, 0.7F)
                .texOffs(663, 653).addBox(-3.0F, -30.0F, 77.0F, 6.0F, 2.5F, 0.9F)
                .texOffs(368, 0).addBox(-30.0F, -40.0F, -21.0F, 60.0F, 2.0F, 96.0F)
                .texOffs(311, 645).addBox(-28.5F, -40.2F, -23.0F, 57.0F, 2.2F, 3.4F)
                .texOffs(0, 147).addBox(-27.5F, -38.0F, -19.0F, 55.0F, 1.4F, 93.0F)
                .texOffs(889, 301).addBox(29.4F, -38.8F, 27.8F, 1.8F, 1.8F, 47.2F)
                .texOffs(921, 445).addBox(29.4F, -38.8F, -21.0F, 1.8F, 1.8F, 25.2F)
                .texOffs(484, 147).addBox(20.5F, -42.2F, -14.0F, 3.0F, 2.2F, 80.0F)
                .texOffs(24, 660).addBox(20.5F, -41.0F, 62.5F, 3.0F, 1.4F, 2.5F)
                .texOffs(36, 660).addBox(20.5F, -41.0F, 38.5F, 3.0F, 1.4F, 2.5F)
                .texOffs(48, 660).addBox(20.5F, -41.0F, 14.5F, 3.0F, 1.4F, 2.5F)
                .texOffs(60, 660).addBox(20.5F, -41.0F, -13.5F, 3.0F, 1.4F, 2.5F)
                .texOffs(0, 356).addBox(-31.2F, -38.8F, 27.8F, 1.8F, 1.8F, 47.2F)
                .texOffs(0, 481).addBox(-31.2F, -38.8F, -21.0F, 1.8F, 1.8F, 25.2F)
                .texOffs(651, 147).addBox(-23.5F, -42.2F, -14.0F, 3.0F, 2.2F, 80.0F)
                .texOffs(72, 660).addBox(-23.5F, -41.0F, 62.5F, 3.0F, 1.4F, 2.5F)
                .texOffs(84, 660).addBox(-23.5F, -41.0F, 38.5F, 3.0F, 1.4F, 2.5F)
                .texOffs(96, 660).addBox(-23.5F, -41.0F, 14.5F, 3.0F, 1.4F, 2.5F)
                .texOffs(108, 660).addBox(-23.5F, -41.0F, -13.5F, 3.0F, 1.4F, 2.5F)
                .texOffs(743, 625).addBox(-1.6F, -42.6F, 50.0F, 3.2F, 2.6F, 6.0F)
                .texOffs(17, 509).addBox(28.0F, -38.0F, 1.2F, 3.0F, 19.0F, 3.8F)
                .texOffs(47, 509).addBox(28.0F, -38.0F, 27.5F, 3.0F, 19.0F, 3.5F)
                .texOffs(797, 406).addBox(28.0F, -38.0F, 58.0F, 3.0F, 19.0F, 17.0F)
                .texOffs(84, 445).addBox(28.0F, -24.0F, 31.0F, 3.0F, 5.0F, 27.0F)
                .texOffs(357, 445).addBox(28.0F, -38.0F, 31.0F, 3.0F, 1.8F, 27.0F)
                .texOffs(547, 481).addBox(28.0F, -38.4F, -21.0F, 3.0F, 2.0F, 22.2F)
                .texOffs(482, 243).addBox(26.8F, -19.0F, -27.0F, 1.6F, 26.0F, 31.0F)
                .texOffs(199, 356).addBox(26.8F, -37.0F, 27.5F, 1.2F, 44.0F, 3.5F)
                .texOffs(32, 509).addBox(-31.0F, -38.0F, 1.2F, 3.0F, 19.0F, 3.8F)
                .texOffs(61, 509).addBox(-31.0F, -38.0F, 27.5F, 3.0F, 19.0F, 3.5F)
                .texOffs(838, 406).addBox(-31.0F, -38.0F, 58.0F, 3.0F, 19.0F, 17.0F)
                .texOffs(145, 445).addBox(-31.0F, -24.0F, 31.0F, 3.0F, 5.0F, 27.0F)
                .texOffs(418, 445).addBox(-31.0F, -38.0F, 31.0F, 3.0F, 1.8F, 27.0F)
                .texOffs(599, 481).addBox(-31.0F, -38.4F, -21.0F, 3.0F, 2.0F, 22.2F)
                .texOffs(549, 243).addBox(-28.4F, -19.0F, -27.0F, 1.6F, 26.0F, 31.0F)
                .texOffs(210, 356).addBox(-28.0F, -37.0F, 27.5F, 1.2F, 44.0F, 3.5F)
                .texOffs(681, 0).addBox(-20.0F, 8.8F, -25.0F, 40.0F, 0.7F, 97.0F)
                .texOffs(216, 301).addBox(-27.5F, 8.8F, -25.0F, 55.0F, 0.7F, 52.0F)
                .texOffs(614, 356).addBox(-20.0F, 6.0F, 30.0F, 40.0F, 3.0F, 42.0F)
                .texOffs(616, 243).addBox(26.8F, -36.0F, 60.0F, 1.2F, 42.0F, 14.0F)
                .texOffs(735, 509).addBox(7.0F, 3.2F, -7.0F, 13.0F, 4.8F, 15.0F)
                .texOffs(406, 509).addBox(6.4F, 1.0F, -7.0F, 1.2F, 6.0F, 15.0F)
                .texOffs(440, 509).addBox(19.4F, 1.0F, -7.0F, 1.2F, 6.0F, 15.0F)
                .texOffs(648, 243).addBox(-28.0F, -36.0F, 60.0F, 1.2F, 42.0F, 14.0F)
                .texOffs(792, 509).addBox(-20.0F, 3.2F, -7.0F, 13.0F, 4.8F, 15.0F)
                .texOffs(474, 509).addBox(-7.6F, 1.0F, -7.0F, 1.2F, 6.0F, 15.0F)
                .texOffs(508, 509).addBox(-20.6F, 1.0F, -7.0F, 1.2F, 6.0F, 15.0F)
                .texOffs(206, 445).addBox(-3.5F, -3.0F, -15.0F, 7.0F, 12.0F, 20.0F)
                .texOffs(516, 586).addBox(-3.5F, -5.2F, -5.0F, 7.0F, 2.2F, 9.0F)
                .texOffs(411, 534).addBox(-25.0F, 3.2F, 13.0F, 50.0F, 4.8F, 13.0F)
                .texOffs(141, 534).addBox(-27.5F, -12.0F, -26.5F, 55.0F, 9.0F, 9.5F)
                .texOffs(387, 586).addBox(-27.5F, -14.4F, -26.5F, 55.0F, 2.4F, 8.9F)
                .texOffs(424, 636).addBox(-8.0F, -15.4F, -17.0F, 27.0F, 5.4F, 0.7F)
                .texOffs(217, 636).addBox(7.0F, -17.0F, -23.0F, 13.0F, 2.6F, 5.0F)
                .texOffs(108, 586).addBox(12.8F, -8.0F, -18.0F, 1.4F, 7.0F, 6.4F)
                , PartPose.offset(0.0F, 4.0F, 0.0F));
        parts10(p228);
        parts11(p228);
        parts12(p228);
        parts13(p228);
        parts14(p228);
        parts15(p228);
        return LayerDefinition.create(mesh, 1024, 1024);
    }

    private static void parts1(PartDefinition parent) {
        PartDefinition p2 = parent.addOrReplaceChild("wheel_fl_spin_r0", CubeListBuilder.create()
                .texOffs(313, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition p3 = parent.addOrReplaceChild("wheel_fl_spin_r1", CubeListBuilder.create()
                .texOffs(343, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.393F, 0.0F, 0.0F));
        PartDefinition p4 = parent.addOrReplaceChild("wheel_fl_spin_r2", CubeListBuilder.create()
                .texOffs(373, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p5 = parent.addOrReplaceChild("wheel_fl_spin_r3", CubeListBuilder.create()
                .texOffs(403, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.178F, 0.0F, 0.0F));
        PartDefinition p6 = parent.addOrReplaceChild("wheel_fl_spin_r4", CubeListBuilder.create()
                .texOffs(433, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p7 = parent.addOrReplaceChild("wheel_fl_spin_r5", CubeListBuilder.create()
                .texOffs(463, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.963F, 0.0F, 0.0F));
        PartDefinition p8 = parent.addOrReplaceChild("wheel_fl_spin_r6", CubeListBuilder.create()
                .texOffs(493, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p9 = parent.addOrReplaceChild("wheel_fl_spin_r7", CubeListBuilder.create()
                .texOffs(523, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.749F, 0.0F, 0.0F));
        PartDefinition p10 = parent.addOrReplaceChild("wheel_fl_spin_r8", CubeListBuilder.create()
                .texOffs(553, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 3.142F, 0.0F, 0.0F));
        PartDefinition p11 = parent.addOrReplaceChild("wheel_fl_spin_r9", CubeListBuilder.create()
                .texOffs(583, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 3.534F, 0.0F, 0.0F));
        PartDefinition p12 = parent.addOrReplaceChild("wheel_fl_spin_r10", CubeListBuilder.create()
                .texOffs(613, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 3.927F, 0.0F, 0.0F));
        PartDefinition p13 = parent.addOrReplaceChild("wheel_fl_spin_r11", CubeListBuilder.create()
                .texOffs(643, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 4.32F, 0.0F, 0.0F));
        PartDefinition p14 = parent.addOrReplaceChild("wheel_fl_spin_r12", CubeListBuilder.create()
                .texOffs(673, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 4.712F, 0.0F, 0.0F));
        PartDefinition p15 = parent.addOrReplaceChild("wheel_fl_spin_r13", CubeListBuilder.create()
                .texOffs(703, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 5.105F, 0.0F, 0.0F));
        PartDefinition p16 = parent.addOrReplaceChild("wheel_fl_spin_r14", CubeListBuilder.create()
                .texOffs(733, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 5.498F, 0.0F, 0.0F));
        PartDefinition p17 = parent.addOrReplaceChild("wheel_fl_spin_r15", CubeListBuilder.create()
                .texOffs(763, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 5.89F, 0.0F, 0.0F));
        PartDefinition p18 = parent.addOrReplaceChild("wheel_fl_spin_r16", CubeListBuilder.create()
                .texOffs(606, 445).addBox(-0.9F, -9.8F, -4.059F, 1.8F, 19.6F, 8.119F)
                , PartPose.offsetAndRotation(-3.6F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p19 = parent.addOrReplaceChild("wheel_fl_spin_r17", CubeListBuilder.create()
                .texOffs(627, 445).addBox(-0.9F, -9.8F, -4.059F, 1.8F, 19.6F, 8.119F)
                , PartPose.offsetAndRotation(-3.6F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p20 = parent.addOrReplaceChild("wheel_fl_spin_r18", CubeListBuilder.create()
                .texOffs(648, 445).addBox(-0.9F, -9.8F, -4.059F, 1.8F, 19.6F, 8.119F)
                , PartPose.offsetAndRotation(-3.6F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p21 = parent.addOrReplaceChild("wheel_fl_spin_r19", CubeListBuilder.create()
                .texOffs(772, 481).addBox(-0.55F, -8.3F, -3.438F, 1.1F, 16.6F, 6.876F)
                , PartPose.offsetAndRotation(2.2F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p22 = parent.addOrReplaceChild("wheel_fl_spin_r20", CubeListBuilder.create()
                .texOffs(789, 481).addBox(-0.55F, -8.3F, -3.438F, 1.1F, 16.6F, 6.876F)
                , PartPose.offsetAndRotation(2.2F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p23 = parent.addOrReplaceChild("wheel_fl_spin_r21", CubeListBuilder.create()
                .texOffs(806, 481).addBox(-0.55F, -8.3F, -3.438F, 1.1F, 16.6F, 6.876F)
                , PartPose.offsetAndRotation(2.2F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p24 = parent.addOrReplaceChild("wheel_fl_spin_r22", CubeListBuilder.create()
                .texOffs(592, 586).addBox(-2.5F, -4.2F, -1.74F, 5.0F, 8.4F, 3.479F)
                , PartPose.offsetAndRotation(-0.8F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p25 = parent.addOrReplaceChild("wheel_fl_spin_r23", CubeListBuilder.create()
                .texOffs(610, 586).addBox(-2.5F, -4.2F, -1.74F, 5.0F, 8.4F, 3.479F)
                , PartPose.offsetAndRotation(-0.8F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p26 = parent.addOrReplaceChild("wheel_fl_spin_r24", CubeListBuilder.create()
                .texOffs(628, 586).addBox(-2.5F, -4.2F, -1.74F, 5.0F, 8.4F, 3.479F)
                , PartPose.offsetAndRotation(-0.8F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p27 = parent.addOrReplaceChild("wheel_fl_spin_r25", CubeListBuilder.create()
                .texOffs(481, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offset(4.25F, 0.0F, 0.0F));
        PartDefinition p28 = parent.addOrReplaceChild("wheel_fl_spin_r26", CubeListBuilder.create()
                .texOffs(495, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 0.449F, 0.0F, 0.0F));
        PartDefinition p29 = parent.addOrReplaceChild("wheel_fl_spin_r27", CubeListBuilder.create()
                .texOffs(509, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 0.898F, 0.0F, 0.0F));
        PartDefinition p30 = parent.addOrReplaceChild("wheel_fl_spin_r28", CubeListBuilder.create()
                .texOffs(523, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 1.346F, 0.0F, 0.0F));
        PartDefinition p31 = parent.addOrReplaceChild("wheel_fl_spin_r29", CubeListBuilder.create()
                .texOffs(537, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 1.795F, 0.0F, 0.0F));
        PartDefinition p32 = parent.addOrReplaceChild("wheel_fl_spin_r30", CubeListBuilder.create()
                .texOffs(551, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 2.244F, 0.0F, 0.0F));
        PartDefinition p33 = parent.addOrReplaceChild("wheel_fl_spin_r31", CubeListBuilder.create()
                .texOffs(565, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 2.693F, 0.0F, 0.0F));
        PartDefinition p34 = parent.addOrReplaceChild("wheel_fl_spin_r32", CubeListBuilder.create()
                .texOffs(579, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 3.142F, 0.0F, 0.0F));
        PartDefinition p35 = parent.addOrReplaceChild("wheel_fl_spin_r33", CubeListBuilder.create()
                .texOffs(593, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 3.59F, 0.0F, 0.0F));
        PartDefinition p36 = parent.addOrReplaceChild("wheel_fl_spin_r34", CubeListBuilder.create()
                .texOffs(607, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 4.039F, 0.0F, 0.0F));
    }

    private static void parts2(PartDefinition parent) {
        PartDefinition p37 = parent.addOrReplaceChild("wheel_fl_spin_r35", CubeListBuilder.create()
                .texOffs(621, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 4.488F, 0.0F, 0.0F));
        PartDefinition p38 = parent.addOrReplaceChild("wheel_fl_spin_r36", CubeListBuilder.create()
                .texOffs(635, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 4.937F, 0.0F, 0.0F));
        PartDefinition p39 = parent.addOrReplaceChild("wheel_fl_spin_r37", CubeListBuilder.create()
                .texOffs(649, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 5.386F, 0.0F, 0.0F));
        PartDefinition p40 = parent.addOrReplaceChild("wheel_fl_spin_r38", CubeListBuilder.create()
                .texOffs(663, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 5.834F, 0.0F, 0.0F));
        PartDefinition p41 = parent.addOrReplaceChild("wheel_fl_spin_r39", CubeListBuilder.create()
                .texOffs(538, 534).addBox(4.2F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.14F, 0.0F, 0.0F));
        PartDefinition p42 = parent.addOrReplaceChild("wheel_fl_spin_r40", CubeListBuilder.create()
                .texOffs(278, 534).addBox(4.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.628F, 0.0F, 0.0F));
        PartDefinition p43 = parent.addOrReplaceChild("wheel_fl_spin_r41", CubeListBuilder.create()
                .texOffs(542, 534).addBox(4.2F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.768F, 0.0F, 0.0F));
        PartDefinition p44 = parent.addOrReplaceChild("wheel_fl_spin_r42", CubeListBuilder.create()
                .texOffs(285, 534).addBox(4.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.257F, 0.0F, 0.0F));
        PartDefinition p45 = parent.addOrReplaceChild("wheel_fl_spin_r43", CubeListBuilder.create()
                .texOffs(546, 534).addBox(4.2F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.396F, 0.0F, 0.0F));
        PartDefinition p46 = parent.addOrReplaceChild("wheel_fl_spin_r44", CubeListBuilder.create()
                .texOffs(292, 534).addBox(4.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.885F, 0.0F, 0.0F));
        PartDefinition p47 = parent.addOrReplaceChild("wheel_fl_spin_r45", CubeListBuilder.create()
                .texOffs(550, 534).addBox(4.2F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.025F, 0.0F, 0.0F));
        PartDefinition p48 = parent.addOrReplaceChild("wheel_fl_spin_r46", CubeListBuilder.create()
                .texOffs(299, 534).addBox(4.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.513F, 0.0F, 0.0F));
        PartDefinition p49 = parent.addOrReplaceChild("wheel_fl_spin_r47", CubeListBuilder.create()
                .texOffs(554, 534).addBox(4.2F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.653F, 0.0F, 0.0F));
        PartDefinition p50 = parent.addOrReplaceChild("wheel_fl_spin_r48", CubeListBuilder.create()
                .texOffs(304, 636).addBox(-0.6F, -2.7F, -1.118F, 1.2F, 5.4F, 2.237F)
                , PartPose.offsetAndRotation(4.8F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p51 = parent.addOrReplaceChild("wheel_fl_spin_r49", CubeListBuilder.create()
                .texOffs(312, 636).addBox(-0.6F, -2.7F, -1.118F, 1.2F, 5.4F, 2.237F)
                , PartPose.offsetAndRotation(4.8F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p52 = parent.addOrReplaceChild("wheel_fl_spin_r50", CubeListBuilder.create()
                .texOffs(320, 636).addBox(-0.6F, -2.7F, -1.118F, 1.2F, 5.4F, 2.237F)
                , PartPose.offsetAndRotation(4.8F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p53 = parent.addOrReplaceChild("wheel_fl_spin_r51", CubeListBuilder.create()
                .texOffs(456, 660).addBox(4.9F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.257F, 0.0F, 0.0F));
        PartDefinition p54 = parent.addOrReplaceChild("wheel_fl_spin_r52", CubeListBuilder.create()
                .texOffs(461, 660).addBox(4.9F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.513F, 0.0F, 0.0F));
        PartDefinition p55 = parent.addOrReplaceChild("wheel_fl_spin_r53", CubeListBuilder.create()
                .texOffs(466, 660).addBox(4.9F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 3.77F, 0.0F, 0.0F));
        PartDefinition p56 = parent.addOrReplaceChild("wheel_fl_spin_r54", CubeListBuilder.create()
                .texOffs(471, 660).addBox(4.9F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 5.027F, 0.0F, 0.0F));
    }

    private static void parts0(PartDefinition parent) {
        PartDefinition p1 = parent.addOrReplaceChild("wheel_fl_spin", CubeListBuilder.create()
                .texOffs(585, 445).addBox(-4.5F, -9.8F, -4.059F, 1.8F, 19.6F, 8.119F)
                .texOffs(755, 481).addBox(1.65F, -8.3F, -3.438F, 1.1F, 16.6F, 6.876F)
                .texOffs(574, 586).addBox(-3.3F, -4.2F, -1.74F, 5.0F, 8.4F, 3.479F)
                .texOffs(271, 534).addBox(4.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                .texOffs(296, 636).addBox(4.2F, -2.7F, -1.118F, 1.2F, 5.4F, 2.237F)
                .texOffs(266, 645).addBox(5.35F, -1.7F, -1.7F, 0.5F, 3.4F, 3.4F)
                .texOffs(451, 660).addBox(4.9F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offset(0.0F, 0.0F, 0.0F));
        parts1(p1);
        parts2(p1);
    }

    private static void parts4(PartDefinition parent) {
        PartDefinition p59 = parent.addOrReplaceChild("wheel_fr_spin_r0", CubeListBuilder.create()
                .texOffs(793, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition p60 = parent.addOrReplaceChild("wheel_fr_spin_r1", CubeListBuilder.create()
                .texOffs(823, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.393F, 0.0F, 0.0F));
        PartDefinition p61 = parent.addOrReplaceChild("wheel_fr_spin_r2", CubeListBuilder.create()
                .texOffs(853, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p62 = parent.addOrReplaceChild("wheel_fr_spin_r3", CubeListBuilder.create()
                .texOffs(883, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.178F, 0.0F, 0.0F));
        PartDefinition p63 = parent.addOrReplaceChild("wheel_fr_spin_r4", CubeListBuilder.create()
                .texOffs(913, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p64 = parent.addOrReplaceChild("wheel_fr_spin_r5", CubeListBuilder.create()
                .texOffs(943, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.963F, 0.0F, 0.0F));
        PartDefinition p65 = parent.addOrReplaceChild("wheel_fr_spin_r6", CubeListBuilder.create()
                .texOffs(973, 601).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p66 = parent.addOrReplaceChild("wheel_fr_spin_r7", CubeListBuilder.create()
                .texOffs(0, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.749F, 0.0F, 0.0F));
        PartDefinition p67 = parent.addOrReplaceChild("wheel_fr_spin_r8", CubeListBuilder.create()
                .texOffs(30, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 3.142F, 0.0F, 0.0F));
        PartDefinition p68 = parent.addOrReplaceChild("wheel_fr_spin_r9", CubeListBuilder.create()
                .texOffs(60, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 3.534F, 0.0F, 0.0F));
        PartDefinition p69 = parent.addOrReplaceChild("wheel_fr_spin_r10", CubeListBuilder.create()
                .texOffs(90, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 3.927F, 0.0F, 0.0F));
        PartDefinition p70 = parent.addOrReplaceChild("wheel_fr_spin_r11", CubeListBuilder.create()
                .texOffs(120, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 4.32F, 0.0F, 0.0F));
        PartDefinition p71 = parent.addOrReplaceChild("wheel_fr_spin_r12", CubeListBuilder.create()
                .texOffs(150, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 4.712F, 0.0F, 0.0F));
        PartDefinition p72 = parent.addOrReplaceChild("wheel_fr_spin_r13", CubeListBuilder.create()
                .texOffs(180, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 5.105F, 0.0F, 0.0F));
        PartDefinition p73 = parent.addOrReplaceChild("wheel_fr_spin_r14", CubeListBuilder.create()
                .texOffs(210, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 5.498F, 0.0F, 0.0F));
        PartDefinition p74 = parent.addOrReplaceChild("wheel_fr_spin_r15", CubeListBuilder.create()
                .texOffs(240, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 5.89F, 0.0F, 0.0F));
        PartDefinition p75 = parent.addOrReplaceChild("wheel_fr_spin_r16", CubeListBuilder.create()
                .texOffs(690, 445).addBox(-0.9F, -9.8F, -4.059F, 1.8F, 19.6F, 8.119F)
                , PartPose.offsetAndRotation(3.6F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p76 = parent.addOrReplaceChild("wheel_fr_spin_r17", CubeListBuilder.create()
                .texOffs(711, 445).addBox(-0.9F, -9.8F, -4.059F, 1.8F, 19.6F, 8.119F)
                , PartPose.offsetAndRotation(3.6F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p77 = parent.addOrReplaceChild("wheel_fr_spin_r18", CubeListBuilder.create()
                .texOffs(732, 445).addBox(-0.9F, -9.8F, -4.059F, 1.8F, 19.6F, 8.119F)
                , PartPose.offsetAndRotation(3.6F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p78 = parent.addOrReplaceChild("wheel_fr_spin_r19", CubeListBuilder.create()
                .texOffs(840, 481).addBox(-0.55F, -8.3F, -3.438F, 1.1F, 16.6F, 6.876F)
                , PartPose.offsetAndRotation(-2.2F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p79 = parent.addOrReplaceChild("wheel_fr_spin_r20", CubeListBuilder.create()
                .texOffs(857, 481).addBox(-0.55F, -8.3F, -3.438F, 1.1F, 16.6F, 6.876F)
                , PartPose.offsetAndRotation(-2.2F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p80 = parent.addOrReplaceChild("wheel_fr_spin_r21", CubeListBuilder.create()
                .texOffs(874, 481).addBox(-0.55F, -8.3F, -3.438F, 1.1F, 16.6F, 6.876F)
                , PartPose.offsetAndRotation(-2.2F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p81 = parent.addOrReplaceChild("wheel_fr_spin_r22", CubeListBuilder.create()
                .texOffs(664, 586).addBox(-2.5F, -4.2F, -1.74F, 5.0F, 8.4F, 3.479F)
                , PartPose.offsetAndRotation(0.8F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p82 = parent.addOrReplaceChild("wheel_fr_spin_r23", CubeListBuilder.create()
                .texOffs(682, 586).addBox(-2.5F, -4.2F, -1.74F, 5.0F, 8.4F, 3.479F)
                , PartPose.offsetAndRotation(0.8F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p83 = parent.addOrReplaceChild("wheel_fr_spin_r24", CubeListBuilder.create()
                .texOffs(700, 586).addBox(-2.5F, -4.2F, -1.74F, 5.0F, 8.4F, 3.479F)
                , PartPose.offsetAndRotation(0.8F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p84 = parent.addOrReplaceChild("wheel_fr_spin_r25", CubeListBuilder.create()
                .texOffs(677, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offset(-4.25F, 0.0F, 0.0F));
        PartDefinition p85 = parent.addOrReplaceChild("wheel_fr_spin_r26", CubeListBuilder.create()
                .texOffs(691, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 0.449F, 0.0F, 0.0F));
        PartDefinition p86 = parent.addOrReplaceChild("wheel_fr_spin_r27", CubeListBuilder.create()
                .texOffs(705, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 0.898F, 0.0F, 0.0F));
        PartDefinition p87 = parent.addOrReplaceChild("wheel_fr_spin_r28", CubeListBuilder.create()
                .texOffs(719, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 1.346F, 0.0F, 0.0F));
        PartDefinition p88 = parent.addOrReplaceChild("wheel_fr_spin_r29", CubeListBuilder.create()
                .texOffs(733, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 1.795F, 0.0F, 0.0F));
        PartDefinition p89 = parent.addOrReplaceChild("wheel_fr_spin_r30", CubeListBuilder.create()
                .texOffs(747, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 2.244F, 0.0F, 0.0F));
        PartDefinition p90 = parent.addOrReplaceChild("wheel_fr_spin_r31", CubeListBuilder.create()
                .texOffs(761, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 2.693F, 0.0F, 0.0F));
        PartDefinition p91 = parent.addOrReplaceChild("wheel_fr_spin_r32", CubeListBuilder.create()
                .texOffs(775, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 3.142F, 0.0F, 0.0F));
        PartDefinition p92 = parent.addOrReplaceChild("wheel_fr_spin_r33", CubeListBuilder.create()
                .texOffs(789, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 3.59F, 0.0F, 0.0F));
        PartDefinition p93 = parent.addOrReplaceChild("wheel_fr_spin_r34", CubeListBuilder.create()
                .texOffs(803, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 4.039F, 0.0F, 0.0F));
    }

    private static void parts5(PartDefinition parent) {
        PartDefinition p94 = parent.addOrReplaceChild("wheel_fr_spin_r35", CubeListBuilder.create()
                .texOffs(817, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 4.488F, 0.0F, 0.0F));
        PartDefinition p95 = parent.addOrReplaceChild("wheel_fr_spin_r36", CubeListBuilder.create()
                .texOffs(831, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 4.937F, 0.0F, 0.0F));
        PartDefinition p96 = parent.addOrReplaceChild("wheel_fr_spin_r37", CubeListBuilder.create()
                .texOffs(845, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 5.386F, 0.0F, 0.0F));
        PartDefinition p97 = parent.addOrReplaceChild("wheel_fr_spin_r38", CubeListBuilder.create()
                .texOffs(859, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 5.834F, 0.0F, 0.0F));
        PartDefinition p98 = parent.addOrReplaceChild("wheel_fr_spin_r39", CubeListBuilder.create()
                .texOffs(558, 534).addBox(-4.9F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.14F, 0.0F, 0.0F));
        PartDefinition p99 = parent.addOrReplaceChild("wheel_fr_spin_r40", CubeListBuilder.create()
                .texOffs(313, 534).addBox(-5.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.628F, 0.0F, 0.0F));
        PartDefinition p100 = parent.addOrReplaceChild("wheel_fr_spin_r41", CubeListBuilder.create()
                .texOffs(562, 534).addBox(-4.9F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.768F, 0.0F, 0.0F));
        PartDefinition p101 = parent.addOrReplaceChild("wheel_fr_spin_r42", CubeListBuilder.create()
                .texOffs(320, 534).addBox(-5.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.257F, 0.0F, 0.0F));
        PartDefinition p102 = parent.addOrReplaceChild("wheel_fr_spin_r43", CubeListBuilder.create()
                .texOffs(566, 534).addBox(-4.9F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.396F, 0.0F, 0.0F));
        PartDefinition p103 = parent.addOrReplaceChild("wheel_fr_spin_r44", CubeListBuilder.create()
                .texOffs(327, 534).addBox(-5.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.885F, 0.0F, 0.0F));
        PartDefinition p104 = parent.addOrReplaceChild("wheel_fr_spin_r45", CubeListBuilder.create()
                .texOffs(570, 534).addBox(-4.9F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.025F, 0.0F, 0.0F));
        PartDefinition p105 = parent.addOrReplaceChild("wheel_fr_spin_r46", CubeListBuilder.create()
                .texOffs(334, 534).addBox(-5.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.513F, 0.0F, 0.0F));
        PartDefinition p106 = parent.addOrReplaceChild("wheel_fr_spin_r47", CubeListBuilder.create()
                .texOffs(574, 534).addBox(-4.9F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.653F, 0.0F, 0.0F));
        PartDefinition p107 = parent.addOrReplaceChild("wheel_fr_spin_r48", CubeListBuilder.create()
                .texOffs(336, 636).addBox(-0.6F, -2.7F, -1.118F, 1.2F, 5.4F, 2.237F)
                , PartPose.offsetAndRotation(-4.8F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p108 = parent.addOrReplaceChild("wheel_fr_spin_r49", CubeListBuilder.create()
                .texOffs(344, 636).addBox(-0.6F, -2.7F, -1.118F, 1.2F, 5.4F, 2.237F)
                , PartPose.offsetAndRotation(-4.8F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p109 = parent.addOrReplaceChild("wheel_fr_spin_r50", CubeListBuilder.create()
                .texOffs(352, 636).addBox(-0.6F, -2.7F, -1.118F, 1.2F, 5.4F, 2.237F)
                , PartPose.offsetAndRotation(-4.8F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p110 = parent.addOrReplaceChild("wheel_fr_spin_r51", CubeListBuilder.create()
                .texOffs(481, 660).addBox(-5.6F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.257F, 0.0F, 0.0F));
        PartDefinition p111 = parent.addOrReplaceChild("wheel_fr_spin_r52", CubeListBuilder.create()
                .texOffs(486, 660).addBox(-5.6F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.513F, 0.0F, 0.0F));
        PartDefinition p112 = parent.addOrReplaceChild("wheel_fr_spin_r53", CubeListBuilder.create()
                .texOffs(491, 660).addBox(-5.6F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 3.77F, 0.0F, 0.0F));
        PartDefinition p113 = parent.addOrReplaceChild("wheel_fr_spin_r54", CubeListBuilder.create()
                .texOffs(496, 660).addBox(-5.6F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 5.027F, 0.0F, 0.0F));
    }

    private static void parts3(PartDefinition parent) {
        PartDefinition p58 = parent.addOrReplaceChild("wheel_fr_spin", CubeListBuilder.create()
                .texOffs(669, 445).addBox(2.7F, -9.8F, -4.059F, 1.8F, 19.6F, 8.119F)
                .texOffs(823, 481).addBox(-2.75F, -8.3F, -3.438F, 1.1F, 16.6F, 6.876F)
                .texOffs(646, 586).addBox(-1.7F, -4.2F, -1.74F, 5.0F, 8.4F, 3.479F)
                .texOffs(306, 534).addBox(-5.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                .texOffs(328, 636).addBox(-5.4F, -2.7F, -1.118F, 1.2F, 5.4F, 2.237F)
                .texOffs(275, 645).addBox(-5.85F, -1.7F, -1.7F, 0.5F, 3.4F, 3.4F)
                .texOffs(476, 660).addBox(-5.6F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offset(0.0F, 0.0F, 0.0F));
        parts4(p58);
        parts5(p58);
    }

    private static void parts6(PartDefinition parent) {
        PartDefinition p115 = parent.addOrReplaceChild("wheel_rl_r0", CubeListBuilder.create()
                .texOffs(270, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition p116 = parent.addOrReplaceChild("wheel_rl_r1", CubeListBuilder.create()
                .texOffs(300, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.393F, 0.0F, 0.0F));
        PartDefinition p117 = parent.addOrReplaceChild("wheel_rl_r2", CubeListBuilder.create()
                .texOffs(330, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p118 = parent.addOrReplaceChild("wheel_rl_r3", CubeListBuilder.create()
                .texOffs(360, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.178F, 0.0F, 0.0F));
        PartDefinition p119 = parent.addOrReplaceChild("wheel_rl_r4", CubeListBuilder.create()
                .texOffs(390, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p120 = parent.addOrReplaceChild("wheel_rl_r5", CubeListBuilder.create()
                .texOffs(420, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.963F, 0.0F, 0.0F));
        PartDefinition p121 = parent.addOrReplaceChild("wheel_rl_r6", CubeListBuilder.create()
                .texOffs(450, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p122 = parent.addOrReplaceChild("wheel_rl_r7", CubeListBuilder.create()
                .texOffs(480, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.749F, 0.0F, 0.0F));
        PartDefinition p123 = parent.addOrReplaceChild("wheel_rl_r8", CubeListBuilder.create()
                .texOffs(510, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 3.142F, 0.0F, 0.0F));
        PartDefinition p124 = parent.addOrReplaceChild("wheel_rl_r9", CubeListBuilder.create()
                .texOffs(540, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 3.534F, 0.0F, 0.0F));
        PartDefinition p125 = parent.addOrReplaceChild("wheel_rl_r10", CubeListBuilder.create()
                .texOffs(570, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 3.927F, 0.0F, 0.0F));
        PartDefinition p126 = parent.addOrReplaceChild("wheel_rl_r11", CubeListBuilder.create()
                .texOffs(600, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 4.32F, 0.0F, 0.0F));
        PartDefinition p127 = parent.addOrReplaceChild("wheel_rl_r12", CubeListBuilder.create()
                .texOffs(630, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 4.712F, 0.0F, 0.0F));
        PartDefinition p128 = parent.addOrReplaceChild("wheel_rl_r13", CubeListBuilder.create()
                .texOffs(660, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 5.105F, 0.0F, 0.0F));
        PartDefinition p129 = parent.addOrReplaceChild("wheel_rl_r14", CubeListBuilder.create()
                .texOffs(690, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 5.498F, 0.0F, 0.0F));
        PartDefinition p130 = parent.addOrReplaceChild("wheel_rl_r15", CubeListBuilder.create()
                .texOffs(720, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 5.89F, 0.0F, 0.0F));
        PartDefinition p131 = parent.addOrReplaceChild("wheel_rl_r16", CubeListBuilder.create()
                .texOffs(774, 445).addBox(-0.9F, -9.8F, -4.059F, 1.8F, 19.6F, 8.119F)
                , PartPose.offsetAndRotation(-3.6F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p132 = parent.addOrReplaceChild("wheel_rl_r17", CubeListBuilder.create()
                .texOffs(795, 445).addBox(-0.9F, -9.8F, -4.059F, 1.8F, 19.6F, 8.119F)
                , PartPose.offsetAndRotation(-3.6F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p133 = parent.addOrReplaceChild("wheel_rl_r18", CubeListBuilder.create()
                .texOffs(816, 445).addBox(-0.9F, -9.8F, -4.059F, 1.8F, 19.6F, 8.119F)
                , PartPose.offsetAndRotation(-3.6F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p134 = parent.addOrReplaceChild("wheel_rl_r19", CubeListBuilder.create()
                .texOffs(908, 481).addBox(-0.55F, -8.3F, -3.438F, 1.1F, 16.6F, 6.876F)
                , PartPose.offsetAndRotation(2.2F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p135 = parent.addOrReplaceChild("wheel_rl_r20", CubeListBuilder.create()
                .texOffs(925, 481).addBox(-0.55F, -8.3F, -3.438F, 1.1F, 16.6F, 6.876F)
                , PartPose.offsetAndRotation(2.2F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p136 = parent.addOrReplaceChild("wheel_rl_r21", CubeListBuilder.create()
                .texOffs(942, 481).addBox(-0.55F, -8.3F, -3.438F, 1.1F, 16.6F, 6.876F)
                , PartPose.offsetAndRotation(2.2F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p137 = parent.addOrReplaceChild("wheel_rl_r22", CubeListBuilder.create()
                .texOffs(736, 586).addBox(-2.5F, -4.2F, -1.74F, 5.0F, 8.4F, 3.479F)
                , PartPose.offsetAndRotation(-0.8F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p138 = parent.addOrReplaceChild("wheel_rl_r23", CubeListBuilder.create()
                .texOffs(754, 586).addBox(-2.5F, -4.2F, -1.74F, 5.0F, 8.4F, 3.479F)
                , PartPose.offsetAndRotation(-0.8F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p139 = parent.addOrReplaceChild("wheel_rl_r24", CubeListBuilder.create()
                .texOffs(772, 586).addBox(-2.5F, -4.2F, -1.74F, 5.0F, 8.4F, 3.479F)
                , PartPose.offsetAndRotation(-0.8F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p140 = parent.addOrReplaceChild("wheel_rl_r25", CubeListBuilder.create()
                .texOffs(873, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offset(4.25F, 0.0F, 0.0F));
        PartDefinition p141 = parent.addOrReplaceChild("wheel_rl_r26", CubeListBuilder.create()
                .texOffs(887, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 0.449F, 0.0F, 0.0F));
        PartDefinition p142 = parent.addOrReplaceChild("wheel_rl_r27", CubeListBuilder.create()
                .texOffs(901, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 0.898F, 0.0F, 0.0F));
        PartDefinition p143 = parent.addOrReplaceChild("wheel_rl_r28", CubeListBuilder.create()
                .texOffs(915, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 1.346F, 0.0F, 0.0F));
        PartDefinition p144 = parent.addOrReplaceChild("wheel_rl_r29", CubeListBuilder.create()
                .texOffs(929, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 1.795F, 0.0F, 0.0F));
        PartDefinition p145 = parent.addOrReplaceChild("wheel_rl_r30", CubeListBuilder.create()
                .texOffs(943, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 2.244F, 0.0F, 0.0F));
        PartDefinition p146 = parent.addOrReplaceChild("wheel_rl_r31", CubeListBuilder.create()
                .texOffs(957, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 2.693F, 0.0F, 0.0F));
        PartDefinition p147 = parent.addOrReplaceChild("wheel_rl_r32", CubeListBuilder.create()
                .texOffs(971, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 3.142F, 0.0F, 0.0F));
        PartDefinition p148 = parent.addOrReplaceChild("wheel_rl_r33", CubeListBuilder.create()
                .texOffs(985, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 3.59F, 0.0F, 0.0F));
        PartDefinition p149 = parent.addOrReplaceChild("wheel_rl_r34", CubeListBuilder.create()
                .texOffs(999, 636).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 4.039F, 0.0F, 0.0F));
    }

    private static void parts7(PartDefinition parent) {
        PartDefinition p150 = parent.addOrReplaceChild("wheel_rl_r35", CubeListBuilder.create()
                .texOffs(0, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 4.488F, 0.0F, 0.0F));
        PartDefinition p151 = parent.addOrReplaceChild("wheel_rl_r36", CubeListBuilder.create()
                .texOffs(14, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 4.937F, 0.0F, 0.0F));
        PartDefinition p152 = parent.addOrReplaceChild("wheel_rl_r37", CubeListBuilder.create()
                .texOffs(28, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 5.386F, 0.0F, 0.0F));
        PartDefinition p153 = parent.addOrReplaceChild("wheel_rl_r38", CubeListBuilder.create()
                .texOffs(42, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(4.25F, 0.0F, 0.0F, 5.834F, 0.0F, 0.0F));
        PartDefinition p154 = parent.addOrReplaceChild("wheel_rl_r39", CubeListBuilder.create()
                .texOffs(578, 534).addBox(4.2F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.14F, 0.0F, 0.0F));
        PartDefinition p155 = parent.addOrReplaceChild("wheel_rl_r40", CubeListBuilder.create()
                .texOffs(348, 534).addBox(4.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.628F, 0.0F, 0.0F));
        PartDefinition p156 = parent.addOrReplaceChild("wheel_rl_r41", CubeListBuilder.create()
                .texOffs(582, 534).addBox(4.2F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.768F, 0.0F, 0.0F));
        PartDefinition p157 = parent.addOrReplaceChild("wheel_rl_r42", CubeListBuilder.create()
                .texOffs(355, 534).addBox(4.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.257F, 0.0F, 0.0F));
        PartDefinition p158 = parent.addOrReplaceChild("wheel_rl_r43", CubeListBuilder.create()
                .texOffs(586, 534).addBox(4.2F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.396F, 0.0F, 0.0F));
        PartDefinition p159 = parent.addOrReplaceChild("wheel_rl_r44", CubeListBuilder.create()
                .texOffs(362, 534).addBox(4.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.885F, 0.0F, 0.0F));
        PartDefinition p160 = parent.addOrReplaceChild("wheel_rl_r45", CubeListBuilder.create()
                .texOffs(590, 534).addBox(4.2F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.025F, 0.0F, 0.0F));
        PartDefinition p161 = parent.addOrReplaceChild("wheel_rl_r46", CubeListBuilder.create()
                .texOffs(369, 534).addBox(4.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.513F, 0.0F, 0.0F));
        PartDefinition p162 = parent.addOrReplaceChild("wheel_rl_r47", CubeListBuilder.create()
                .texOffs(594, 534).addBox(4.2F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.653F, 0.0F, 0.0F));
        PartDefinition p163 = parent.addOrReplaceChild("wheel_rl_r48", CubeListBuilder.create()
                .texOffs(368, 636).addBox(-0.6F, -2.7F, -1.118F, 1.2F, 5.4F, 2.237F)
                , PartPose.offsetAndRotation(4.8F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p164 = parent.addOrReplaceChild("wheel_rl_r49", CubeListBuilder.create()
                .texOffs(376, 636).addBox(-0.6F, -2.7F, -1.118F, 1.2F, 5.4F, 2.237F)
                , PartPose.offsetAndRotation(4.8F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p165 = parent.addOrReplaceChild("wheel_rl_r50", CubeListBuilder.create()
                .texOffs(384, 636).addBox(-0.6F, -2.7F, -1.118F, 1.2F, 5.4F, 2.237F)
                , PartPose.offsetAndRotation(4.8F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p166 = parent.addOrReplaceChild("wheel_rl_r51", CubeListBuilder.create()
                .texOffs(506, 660).addBox(4.9F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.257F, 0.0F, 0.0F));
        PartDefinition p167 = parent.addOrReplaceChild("wheel_rl_r52", CubeListBuilder.create()
                .texOffs(511, 660).addBox(4.9F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.513F, 0.0F, 0.0F));
        PartDefinition p168 = parent.addOrReplaceChild("wheel_rl_r53", CubeListBuilder.create()
                .texOffs(516, 660).addBox(4.9F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 3.77F, 0.0F, 0.0F));
        PartDefinition p169 = parent.addOrReplaceChild("wheel_rl_r54", CubeListBuilder.create()
                .texOffs(521, 660).addBox(4.9F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 5.027F, 0.0F, 0.0F));
    }

    private static void parts8(PartDefinition parent) {
        PartDefinition p171 = parent.addOrReplaceChild("wheel_rr_r0", CubeListBuilder.create()
                .texOffs(750, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition p172 = parent.addOrReplaceChild("wheel_rr_r1", CubeListBuilder.create()
                .texOffs(780, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.393F, 0.0F, 0.0F));
        PartDefinition p173 = parent.addOrReplaceChild("wheel_rr_r2", CubeListBuilder.create()
                .texOffs(810, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p174 = parent.addOrReplaceChild("wheel_rr_r3", CubeListBuilder.create()
                .texOffs(840, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.178F, 0.0F, 0.0F));
        PartDefinition p175 = parent.addOrReplaceChild("wheel_rr_r4", CubeListBuilder.create()
                .texOffs(870, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p176 = parent.addOrReplaceChild("wheel_rr_r5", CubeListBuilder.create()
                .texOffs(900, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.963F, 0.0F, 0.0F));
        PartDefinition p177 = parent.addOrReplaceChild("wheel_rr_r6", CubeListBuilder.create()
                .texOffs(930, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p178 = parent.addOrReplaceChild("wheel_rr_r7", CubeListBuilder.create()
                .texOffs(960, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.749F, 0.0F, 0.0F));
        PartDefinition p179 = parent.addOrReplaceChild("wheel_rr_r8", CubeListBuilder.create()
                .texOffs(990, 614).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 3.142F, 0.0F, 0.0F));
        PartDefinition p180 = parent.addOrReplaceChild("wheel_rr_r9", CubeListBuilder.create()
                .texOffs(0, 625).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 3.534F, 0.0F, 0.0F));
        PartDefinition p181 = parent.addOrReplaceChild("wheel_rr_r10", CubeListBuilder.create()
                .texOffs(30, 625).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 3.927F, 0.0F, 0.0F));
        PartDefinition p182 = parent.addOrReplaceChild("wheel_rr_r11", CubeListBuilder.create()
                .texOffs(60, 625).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 4.32F, 0.0F, 0.0F));
        PartDefinition p183 = parent.addOrReplaceChild("wheel_rr_r12", CubeListBuilder.create()
                .texOffs(90, 625).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 4.712F, 0.0F, 0.0F));
        PartDefinition p184 = parent.addOrReplaceChild("wheel_rr_r13", CubeListBuilder.create()
                .texOffs(120, 625).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 5.105F, 0.0F, 0.0F));
        PartDefinition p185 = parent.addOrReplaceChild("wheel_rr_r14", CubeListBuilder.create()
                .texOffs(150, 625).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 5.498F, 0.0F, 0.0F));
        PartDefinition p186 = parent.addOrReplaceChild("wheel_rr_r15", CubeListBuilder.create()
                .texOffs(180, 625).addBox(-4.5F, -13.5F, -2.739F, 9.0F, 3.9F, 5.478F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 5.89F, 0.0F, 0.0F));
        PartDefinition p187 = parent.addOrReplaceChild("wheel_rr_r16", CubeListBuilder.create()
                .texOffs(858, 445).addBox(-0.9F, -9.8F, -4.059F, 1.8F, 19.6F, 8.119F)
                , PartPose.offsetAndRotation(3.6F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p188 = parent.addOrReplaceChild("wheel_rr_r17", CubeListBuilder.create()
                .texOffs(879, 445).addBox(-0.9F, -9.8F, -4.059F, 1.8F, 19.6F, 8.119F)
                , PartPose.offsetAndRotation(3.6F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p189 = parent.addOrReplaceChild("wheel_rr_r18", CubeListBuilder.create()
                .texOffs(900, 445).addBox(-0.9F, -9.8F, -4.059F, 1.8F, 19.6F, 8.119F)
                , PartPose.offsetAndRotation(3.6F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p190 = parent.addOrReplaceChild("wheel_rr_r19", CubeListBuilder.create()
                .texOffs(976, 481).addBox(-0.55F, -8.3F, -3.438F, 1.1F, 16.6F, 6.876F)
                , PartPose.offsetAndRotation(-2.2F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p191 = parent.addOrReplaceChild("wheel_rr_r20", CubeListBuilder.create()
                .texOffs(993, 481).addBox(-0.55F, -8.3F, -3.438F, 1.1F, 16.6F, 6.876F)
                , PartPose.offsetAndRotation(-2.2F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p192 = parent.addOrReplaceChild("wheel_rr_r21", CubeListBuilder.create()
                .texOffs(0, 509).addBox(-0.55F, -8.3F, -3.438F, 1.1F, 16.6F, 6.876F)
                , PartPose.offsetAndRotation(-2.2F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p193 = parent.addOrReplaceChild("wheel_rr_r22", CubeListBuilder.create()
                .texOffs(808, 586).addBox(-2.5F, -4.2F, -1.74F, 5.0F, 8.4F, 3.479F)
                , PartPose.offsetAndRotation(0.8F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p194 = parent.addOrReplaceChild("wheel_rr_r23", CubeListBuilder.create()
                .texOffs(826, 586).addBox(-2.5F, -4.2F, -1.74F, 5.0F, 8.4F, 3.479F)
                , PartPose.offsetAndRotation(0.8F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p195 = parent.addOrReplaceChild("wheel_rr_r24", CubeListBuilder.create()
                .texOffs(844, 586).addBox(-2.5F, -4.2F, -1.74F, 5.0F, 8.4F, 3.479F)
                , PartPose.offsetAndRotation(0.8F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p196 = parent.addOrReplaceChild("wheel_rr_r25", CubeListBuilder.create()
                .texOffs(56, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offset(-4.25F, 0.0F, 0.0F));
        PartDefinition p197 = parent.addOrReplaceChild("wheel_rr_r26", CubeListBuilder.create()
                .texOffs(70, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 0.449F, 0.0F, 0.0F));
        PartDefinition p198 = parent.addOrReplaceChild("wheel_rr_r27", CubeListBuilder.create()
                .texOffs(84, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 0.898F, 0.0F, 0.0F));
        PartDefinition p199 = parent.addOrReplaceChild("wheel_rr_r28", CubeListBuilder.create()
                .texOffs(98, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 1.346F, 0.0F, 0.0F));
        PartDefinition p200 = parent.addOrReplaceChild("wheel_rr_r29", CubeListBuilder.create()
                .texOffs(112, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 1.795F, 0.0F, 0.0F));
        PartDefinition p201 = parent.addOrReplaceChild("wheel_rr_r30", CubeListBuilder.create()
                .texOffs(126, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 2.244F, 0.0F, 0.0F));
        PartDefinition p202 = parent.addOrReplaceChild("wheel_rr_r31", CubeListBuilder.create()
                .texOffs(140, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 2.693F, 0.0F, 0.0F));
        PartDefinition p203 = parent.addOrReplaceChild("wheel_rr_r32", CubeListBuilder.create()
                .texOffs(154, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 3.142F, 0.0F, 0.0F));
        PartDefinition p204 = parent.addOrReplaceChild("wheel_rr_r33", CubeListBuilder.create()
                .texOffs(168, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 3.59F, 0.0F, 0.0F));
        PartDefinition p205 = parent.addOrReplaceChild("wheel_rr_r34", CubeListBuilder.create()
                .texOffs(182, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 4.039F, 0.0F, 0.0F));
    }

    private static void parts9(PartDefinition parent) {
        PartDefinition p206 = parent.addOrReplaceChild("wheel_rr_r35", CubeListBuilder.create()
                .texOffs(196, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 4.488F, 0.0F, 0.0F));
        PartDefinition p207 = parent.addOrReplaceChild("wheel_rr_r36", CubeListBuilder.create()
                .texOffs(210, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 4.937F, 0.0F, 0.0F));
        PartDefinition p208 = parent.addOrReplaceChild("wheel_rr_r37", CubeListBuilder.create()
                .texOffs(224, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 5.386F, 0.0F, 0.0F));
        PartDefinition p209 = parent.addOrReplaceChild("wheel_rr_r38", CubeListBuilder.create()
                .texOffs(238, 645).addBox(-0.8F, -10.05F, -2.268F, 1.6F, 1.7F, 4.536F)
                , PartPose.offsetAndRotation(-4.25F, 0.0F, 0.0F, 5.834F, 0.0F, 0.0F));
        PartDefinition p210 = parent.addOrReplaceChild("wheel_rr_r39", CubeListBuilder.create()
                .texOffs(598, 534).addBox(-4.9F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.14F, 0.0F, 0.0F));
        PartDefinition p211 = parent.addOrReplaceChild("wheel_rr_r40", CubeListBuilder.create()
                .texOffs(383, 534).addBox(-5.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.628F, 0.0F, 0.0F));
        PartDefinition p212 = parent.addOrReplaceChild("wheel_rr_r41", CubeListBuilder.create()
                .texOffs(602, 534).addBox(-4.9F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.768F, 0.0F, 0.0F));
        PartDefinition p213 = parent.addOrReplaceChild("wheel_rr_r42", CubeListBuilder.create()
                .texOffs(390, 534).addBox(-5.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.257F, 0.0F, 0.0F));
        PartDefinition p214 = parent.addOrReplaceChild("wheel_rr_r43", CubeListBuilder.create()
                .texOffs(606, 534).addBox(-4.9F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.396F, 0.0F, 0.0F));
        PartDefinition p215 = parent.addOrReplaceChild("wheel_rr_r44", CubeListBuilder.create()
                .texOffs(397, 534).addBox(-5.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.885F, 0.0F, 0.0F));
        PartDefinition p216 = parent.addOrReplaceChild("wheel_rr_r45", CubeListBuilder.create()
                .texOffs(610, 534).addBox(-4.9F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.025F, 0.0F, 0.0F));
        PartDefinition p217 = parent.addOrReplaceChild("wheel_rr_r46", CubeListBuilder.create()
                .texOffs(404, 534).addBox(-5.0F, -8.6F, -0.9F, 1.0F, 17.2F, 1.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.513F, 0.0F, 0.0F));
        PartDefinition p218 = parent.addOrReplaceChild("wheel_rr_r47", CubeListBuilder.create()
                .texOffs(614, 534).addBox(-4.9F, -8.6F, 1.6F, 0.7F, 17.2F, 0.8F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.653F, 0.0F, 0.0F));
        PartDefinition p219 = parent.addOrReplaceChild("wheel_rr_r48", CubeListBuilder.create()
                .texOffs(400, 636).addBox(-0.6F, -2.7F, -1.118F, 1.2F, 5.4F, 2.237F)
                , PartPose.offsetAndRotation(-4.8F, 0.0F, 0.0F, 0.785F, 0.0F, 0.0F));
        PartDefinition p220 = parent.addOrReplaceChild("wheel_rr_r49", CubeListBuilder.create()
                .texOffs(408, 636).addBox(-0.6F, -2.7F, -1.118F, 1.2F, 5.4F, 2.237F)
                , PartPose.offsetAndRotation(-4.8F, 0.0F, 0.0F, 1.571F, 0.0F, 0.0F));
        PartDefinition p221 = parent.addOrReplaceChild("wheel_rr_r50", CubeListBuilder.create()
                .texOffs(416, 636).addBox(-0.6F, -2.7F, -1.118F, 1.2F, 5.4F, 2.237F)
                , PartPose.offsetAndRotation(-4.8F, 0.0F, 0.0F, 2.356F, 0.0F, 0.0F));
        PartDefinition p222 = parent.addOrReplaceChild("wheel_rr_r51", CubeListBuilder.create()
                .texOffs(531, 660).addBox(-5.6F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 1.257F, 0.0F, 0.0F));
        PartDefinition p223 = parent.addOrReplaceChild("wheel_rr_r52", CubeListBuilder.create()
                .texOffs(536, 660).addBox(-5.6F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 2.513F, 0.0F, 0.0F));
        PartDefinition p224 = parent.addOrReplaceChild("wheel_rr_r53", CubeListBuilder.create()
                .texOffs(541, 660).addBox(-5.6F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 3.77F, 0.0F, 0.0F));
        PartDefinition p225 = parent.addOrReplaceChild("wheel_rr_r54", CubeListBuilder.create()
                .texOffs(546, 660).addBox(-5.6F, -4.75F, -0.55F, 0.7F, 1.1F, 1.1F)
                , PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 5.027F, 0.0F, 0.0F));
    }

    private static void parts10(PartDefinition parent) {
        PartDefinition p229 = parent.addOrReplaceChild("body_r0", CubeListBuilder.create()
                .texOffs(594, 554).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, -45.0F, -1.702F, 0.0F, 0.0F));
        PartDefinition p230 = parent.addOrReplaceChild("body_r1", CubeListBuilder.create()
                .texOffs(621, 554).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, -45.0F, -1.44F, 0.0F, 0.0F));
        PartDefinition p231 = parent.addOrReplaceChild("body_r2", CubeListBuilder.create()
                .texOffs(648, 554).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, -45.0F, -1.178F, 0.0F, 0.0F));
        PartDefinition p232 = parent.addOrReplaceChild("body_r3", CubeListBuilder.create()
                .texOffs(675, 554).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, -45.0F, -0.916F, 0.0F, 0.0F));
        PartDefinition p233 = parent.addOrReplaceChild("body_r4", CubeListBuilder.create()
                .texOffs(702, 554).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, -45.0F, -0.654F, 0.0F, 0.0F));
        PartDefinition p234 = parent.addOrReplaceChild("body_r5", CubeListBuilder.create()
                .texOffs(729, 554).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, -45.0F, -0.393F, 0.0F, 0.0F));
        PartDefinition p235 = parent.addOrReplaceChild("body_r6", CubeListBuilder.create()
                .texOffs(756, 554).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, -45.0F, -0.131F, 0.0F, 0.0F));
        PartDefinition p236 = parent.addOrReplaceChild("body_r7", CubeListBuilder.create()
                .texOffs(783, 554).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, -45.0F, 0.131F, 0.0F, 0.0F));
        PartDefinition p237 = parent.addOrReplaceChild("body_r8", CubeListBuilder.create()
                .texOffs(810, 554).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, -45.0F, 0.393F, 0.0F, 0.0F));
        PartDefinition p238 = parent.addOrReplaceChild("body_r9", CubeListBuilder.create()
                .texOffs(837, 554).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, -45.0F, 0.654F, 0.0F, 0.0F));
        PartDefinition p239 = parent.addOrReplaceChild("body_r10", CubeListBuilder.create()
                .texOffs(864, 554).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, -45.0F, 0.916F, 0.0F, 0.0F));
        PartDefinition p240 = parent.addOrReplaceChild("body_r11", CubeListBuilder.create()
                .texOffs(891, 554).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, -45.0F, 1.178F, 0.0F, 0.0F));
        PartDefinition p241 = parent.addOrReplaceChild("body_r12", CubeListBuilder.create()
                .texOffs(918, 554).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, -45.0F, 1.44F, 0.0F, 0.0F));
        PartDefinition p242 = parent.addOrReplaceChild("body_r13", CubeListBuilder.create()
                .texOffs(945, 554).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, -45.0F, 1.702F, 0.0F, 0.0F));
        PartDefinition p243 = parent.addOrReplaceChild("body_r14", CubeListBuilder.create()
                .texOffs(972, 554).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, 45.0F, -1.702F, 0.0F, 0.0F));
        PartDefinition p244 = parent.addOrReplaceChild("body_r15", CubeListBuilder.create()
                .texOffs(0, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, 45.0F, -1.44F, 0.0F, 0.0F));
        PartDefinition p245 = parent.addOrReplaceChild("body_r16", CubeListBuilder.create()
                .texOffs(27, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, 45.0F, -1.178F, 0.0F, 0.0F));
        PartDefinition p246 = parent.addOrReplaceChild("body_r17", CubeListBuilder.create()
                .texOffs(54, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, 45.0F, -0.916F, 0.0F, 0.0F));
        PartDefinition p247 = parent.addOrReplaceChild("body_r18", CubeListBuilder.create()
                .texOffs(81, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, 45.0F, -0.654F, 0.0F, 0.0F));
        PartDefinition p248 = parent.addOrReplaceChild("body_r19", CubeListBuilder.create()
                .texOffs(108, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, 45.0F, -0.393F, 0.0F, 0.0F));
        PartDefinition p249 = parent.addOrReplaceChild("body_r20", CubeListBuilder.create()
                .texOffs(135, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, 45.0F, -0.131F, 0.0F, 0.0F));
        PartDefinition p250 = parent.addOrReplaceChild("body_r21", CubeListBuilder.create()
                .texOffs(162, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, 45.0F, 0.131F, 0.0F, 0.0F));
        PartDefinition p251 = parent.addOrReplaceChild("body_r22", CubeListBuilder.create()
                .texOffs(189, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, 45.0F, 0.393F, 0.0F, 0.0F));
        PartDefinition p252 = parent.addOrReplaceChild("body_r23", CubeListBuilder.create()
                .texOffs(216, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, 45.0F, 0.654F, 0.0F, 0.0F));
        PartDefinition p253 = parent.addOrReplaceChild("body_r24", CubeListBuilder.create()
                .texOffs(243, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, 45.0F, 0.916F, 0.0F, 0.0F));
        PartDefinition p254 = parent.addOrReplaceChild("body_r25", CubeListBuilder.create()
                .texOffs(270, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, 45.0F, 1.178F, 0.0F, 0.0F));
        PartDefinition p255 = parent.addOrReplaceChild("body_r26", CubeListBuilder.create()
                .texOffs(297, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, 45.0F, 1.44F, 0.0F, 0.0F));
        PartDefinition p256 = parent.addOrReplaceChild("body_r27", CubeListBuilder.create()
                .texOffs(324, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(32.2F, 6.5F, 45.0F, 1.702F, 0.0F, 0.0F));
        PartDefinition p257 = parent.addOrReplaceChild("body_r28", CubeListBuilder.create()
                .texOffs(351, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, -45.0F, -1.702F, 0.0F, 0.0F));
        PartDefinition p258 = parent.addOrReplaceChild("body_r29", CubeListBuilder.create()
                .texOffs(378, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, -45.0F, -1.44F, 0.0F, 0.0F));
        PartDefinition p259 = parent.addOrReplaceChild("body_r30", CubeListBuilder.create()
                .texOffs(405, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, -45.0F, -1.178F, 0.0F, 0.0F));
        PartDefinition p260 = parent.addOrReplaceChild("body_r31", CubeListBuilder.create()
                .texOffs(432, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, -45.0F, -0.916F, 0.0F, 0.0F));
        PartDefinition p261 = parent.addOrReplaceChild("body_r32", CubeListBuilder.create()
                .texOffs(459, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, -45.0F, -0.654F, 0.0F, 0.0F));
        PartDefinition p262 = parent.addOrReplaceChild("body_r33", CubeListBuilder.create()
                .texOffs(486, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, -45.0F, -0.393F, 0.0F, 0.0F));
        PartDefinition p263 = parent.addOrReplaceChild("body_r34", CubeListBuilder.create()
                .texOffs(513, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, -45.0F, -0.131F, 0.0F, 0.0F));
    }

    private static void parts11(PartDefinition parent) {
        PartDefinition p264 = parent.addOrReplaceChild("body_r35", CubeListBuilder.create()
                .texOffs(540, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, -45.0F, 0.131F, 0.0F, 0.0F));
        PartDefinition p265 = parent.addOrReplaceChild("body_r36", CubeListBuilder.create()
                .texOffs(567, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, -45.0F, 0.393F, 0.0F, 0.0F));
        PartDefinition p266 = parent.addOrReplaceChild("body_r37", CubeListBuilder.create()
                .texOffs(594, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, -45.0F, 0.654F, 0.0F, 0.0F));
        PartDefinition p267 = parent.addOrReplaceChild("body_r38", CubeListBuilder.create()
                .texOffs(621, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, -45.0F, 0.916F, 0.0F, 0.0F));
        PartDefinition p268 = parent.addOrReplaceChild("body_r39", CubeListBuilder.create()
                .texOffs(648, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, -45.0F, 1.178F, 0.0F, 0.0F));
        PartDefinition p269 = parent.addOrReplaceChild("body_r40", CubeListBuilder.create()
                .texOffs(675, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, -45.0F, 1.44F, 0.0F, 0.0F));
        PartDefinition p270 = parent.addOrReplaceChild("body_r41", CubeListBuilder.create()
                .texOffs(702, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, -45.0F, 1.702F, 0.0F, 0.0F));
        PartDefinition p271 = parent.addOrReplaceChild("body_r42", CubeListBuilder.create()
                .texOffs(729, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, 45.0F, -1.702F, 0.0F, 0.0F));
        PartDefinition p272 = parent.addOrReplaceChild("body_r43", CubeListBuilder.create()
                .texOffs(756, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, 45.0F, -1.44F, 0.0F, 0.0F));
        PartDefinition p273 = parent.addOrReplaceChild("body_r44", CubeListBuilder.create()
                .texOffs(783, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, 45.0F, -1.178F, 0.0F, 0.0F));
        PartDefinition p274 = parent.addOrReplaceChild("body_r45", CubeListBuilder.create()
                .texOffs(810, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, 45.0F, -0.916F, 0.0F, 0.0F));
        PartDefinition p275 = parent.addOrReplaceChild("body_r46", CubeListBuilder.create()
                .texOffs(837, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, 45.0F, -0.654F, 0.0F, 0.0F));
        PartDefinition p276 = parent.addOrReplaceChild("body_r47", CubeListBuilder.create()
                .texOffs(864, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, 45.0F, -0.393F, 0.0F, 0.0F));
        PartDefinition p277 = parent.addOrReplaceChild("body_r48", CubeListBuilder.create()
                .texOffs(891, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, 45.0F, -0.131F, 0.0F, 0.0F));
        PartDefinition p278 = parent.addOrReplaceChild("body_r49", CubeListBuilder.create()
                .texOffs(918, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, 45.0F, 0.131F, 0.0F, 0.0F));
        PartDefinition p279 = parent.addOrReplaceChild("body_r50", CubeListBuilder.create()
                .texOffs(945, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, 45.0F, 0.393F, 0.0F, 0.0F));
        PartDefinition p280 = parent.addOrReplaceChild("body_r51", CubeListBuilder.create()
                .texOffs(972, 571).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, 45.0F, 0.654F, 0.0F, 0.0F));
        PartDefinition p281 = parent.addOrReplaceChild("body_r52", CubeListBuilder.create()
                .texOffs(0, 586).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, 45.0F, 0.916F, 0.0F, 0.0F));
        PartDefinition p282 = parent.addOrReplaceChild("body_r53", CubeListBuilder.create()
                .texOffs(27, 586).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, 45.0F, 1.178F, 0.0F, 0.0F));
        PartDefinition p283 = parent.addOrReplaceChild("body_r54", CubeListBuilder.create()
                .texOffs(54, 586).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, 45.0F, 1.44F, 0.0F, 0.0F));
        PartDefinition p284 = parent.addOrReplaceChild("body_r55", CubeListBuilder.create()
                .texOffs(81, 586).addBox(-1.4F, -20.55F, -5.058F, 2.8F, 3.1F, 10.115F)
                , PartPose.offsetAndRotation(-32.2F, 6.5F, 45.0F, 1.702F, 0.0F, 0.0F));
        PartDefinition p285 = parent.addOrReplaceChild("body_r56", CubeListBuilder.create()
                .texOffs(612, 653).addBox(-3.6F, -1.491F, -0.35F, 7.2F, 2.982F, 0.7F)
                , PartPose.offsetAndRotation(0.0F, -10.0F, -74.3F, 0.0F, 0.0F, -0.785F));
        PartDefinition p286 = parent.addOrReplaceChild("body_r57", CubeListBuilder.create()
                .texOffs(629, 653).addBox(-3.6F, -1.491F, -0.35F, 7.2F, 2.982F, 0.7F)
                , PartPose.offsetAndRotation(0.0F, -10.0F, -74.3F, 0.0F, 0.0F, -1.571F));
        PartDefinition p287 = parent.addOrReplaceChild("body_r58", CubeListBuilder.create()
                .texOffs(646, 653).addBox(-3.6F, -1.491F, -0.35F, 7.2F, 2.982F, 0.7F)
                , PartPose.offsetAndRotation(0.0F, -10.0F, -74.3F, 0.0F, 0.0F, -2.356F));
        PartDefinition p288 = parent.addOrReplaceChild("body_r59", CubeListBuilder.create()
                .texOffs(689, 645).addBox(-5.1F, -2.112F, -0.85F, 10.2F, 4.225F, 1.7F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -72.0F, 0.0F, 0.0F, -0.785F));
        PartDefinition p289 = parent.addOrReplaceChild("body_r60", CubeListBuilder.create()
                .texOffs(714, 645).addBox(-5.1F, -2.112F, -0.85F, 10.2F, 4.225F, 1.7F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -72.0F, 0.0F, 0.0F, -1.571F));
        PartDefinition p290 = parent.addOrReplaceChild("body_r61", CubeListBuilder.create()
                .texOffs(739, 645).addBox(-5.1F, -2.112F, -0.85F, 10.2F, 4.225F, 1.7F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -72.0F, 0.0F, 0.0F, -2.356F));
        PartDefinition p291 = parent.addOrReplaceChild("body_r62", CubeListBuilder.create()
                .texOffs(885, 645).addBox(-4.4F, -1.823F, -1.1F, 8.8F, 3.645F, 2.2F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -72.2F, 0.0F, 0.0F, -0.785F));
        PartDefinition p292 = parent.addOrReplaceChild("body_r63", CubeListBuilder.create()
                .texOffs(908, 645).addBox(-4.4F, -1.823F, -1.1F, 8.8F, 3.645F, 2.2F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -72.2F, 0.0F, 0.0F, -1.571F));
        PartDefinition p293 = parent.addOrReplaceChild("body_r64", CubeListBuilder.create()
                .texOffs(931, 645).addBox(-4.4F, -1.823F, -1.1F, 8.8F, 3.645F, 2.2F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -72.2F, 0.0F, 0.0F, -2.356F));
        PartDefinition p294 = parent.addOrReplaceChild("body_r65", CubeListBuilder.create()
                .texOffs(730, 653).addBox(-2.5F, -1.036F, -0.5F, 5.0F, 2.071F, 1.0F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.35F, 0.0F, 0.0F, -0.785F));
        PartDefinition p295 = parent.addOrReplaceChild("body_r66", CubeListBuilder.create()
                .texOffs(743, 653).addBox(-2.5F, -1.036F, -0.5F, 5.0F, 2.071F, 1.0F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.35F, 0.0F, 0.0F, -1.571F));
        PartDefinition p296 = parent.addOrReplaceChild("body_r67", CubeListBuilder.create()
                .texOffs(756, 653).addBox(-2.5F, -1.036F, -0.5F, 5.0F, 2.071F, 1.0F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.35F, 0.0F, 0.0F, -2.356F));
        PartDefinition p297 = parent.addOrReplaceChild("body_r68", CubeListBuilder.create()
                .texOffs(397, 660).addBox(-1.7F, -0.704F, -0.3F, 3.4F, 1.408F, 0.6F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.9F, 0.0F, 0.0F, -0.785F));
        PartDefinition p298 = parent.addOrReplaceChild("body_r69", CubeListBuilder.create()
                .texOffs(406, 660).addBox(-1.7F, -0.704F, -0.3F, 3.4F, 1.408F, 0.6F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.9F, 0.0F, 0.0F, -1.571F));
    }

    private static void parts12(PartDefinition parent) {
        PartDefinition p299 = parent.addOrReplaceChild("body_r70", CubeListBuilder.create()
                .texOffs(415, 660).addBox(-1.7F, -0.704F, -0.3F, 3.4F, 1.408F, 0.6F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.9F, 0.0F, 0.0F, -2.356F));
        PartDefinition p300 = parent.addOrReplaceChild("body_r71", CubeListBuilder.create()
                .texOffs(615, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offset(22.5F, -11.6F, -73.55F));
        PartDefinition p301 = parent.addOrReplaceChild("body_r72", CubeListBuilder.create()
                .texOffs(621, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -0.524F));
        PartDefinition p302 = parent.addOrReplaceChild("body_r73", CubeListBuilder.create()
                .texOffs(627, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -1.047F));
        PartDefinition p303 = parent.addOrReplaceChild("body_r74", CubeListBuilder.create()
                .texOffs(633, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -1.571F));
        PartDefinition p304 = parent.addOrReplaceChild("body_r75", CubeListBuilder.create()
                .texOffs(639, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -2.094F));
        PartDefinition p305 = parent.addOrReplaceChild("body_r76", CubeListBuilder.create()
                .texOffs(645, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -2.618F));
        PartDefinition p306 = parent.addOrReplaceChild("body_r77", CubeListBuilder.create()
                .texOffs(651, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -3.142F));
        PartDefinition p307 = parent.addOrReplaceChild("body_r78", CubeListBuilder.create()
                .texOffs(657, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -3.665F));
        PartDefinition p308 = parent.addOrReplaceChild("body_r79", CubeListBuilder.create()
                .texOffs(663, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -4.189F));
        PartDefinition p309 = parent.addOrReplaceChild("body_r80", CubeListBuilder.create()
                .texOffs(669, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -4.712F));
        PartDefinition p310 = parent.addOrReplaceChild("body_r81", CubeListBuilder.create()
                .texOffs(675, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -5.236F));
        PartDefinition p311 = parent.addOrReplaceChild("body_r82", CubeListBuilder.create()
                .texOffs(681, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -5.76F));
        PartDefinition p312 = parent.addOrReplaceChild("body_r83", CubeListBuilder.create()
                .texOffs(769, 653).addBox(-2.4F, -0.994F, -0.55F, 4.8F, 1.988F, 1.1F)
                , PartPose.offsetAndRotation(16.5F, 2.5F, -77.2F, 0.0F, 0.0F, -0.785F));
        PartDefinition p313 = parent.addOrReplaceChild("body_r84", CubeListBuilder.create()
                .texOffs(782, 653).addBox(-2.4F, -0.994F, -0.55F, 4.8F, 1.988F, 1.1F)
                , PartPose.offsetAndRotation(16.5F, 2.5F, -77.2F, 0.0F, 0.0F, -1.571F));
        PartDefinition p314 = parent.addOrReplaceChild("body_r85", CubeListBuilder.create()
                .texOffs(795, 653).addBox(-2.4F, -0.994F, -0.55F, 4.8F, 1.988F, 1.1F)
                , PartPose.offsetAndRotation(16.5F, 2.5F, -77.2F, 0.0F, 0.0F, -2.356F));
        PartDefinition p315 = parent.addOrReplaceChild("body_r86", CubeListBuilder.create()
                .texOffs(319, 660).addBox(-1.8F, -0.746F, -0.4F, 3.6F, 1.491F, 0.8F)
                , PartPose.offsetAndRotation(16.5F, 2.5F, -77.5F, 0.0F, 0.0F, -0.785F));
        PartDefinition p316 = parent.addOrReplaceChild("body_r87", CubeListBuilder.create()
                .texOffs(329, 660).addBox(-1.8F, -0.746F, -0.4F, 3.6F, 1.491F, 0.8F)
                , PartPose.offsetAndRotation(16.5F, 2.5F, -77.5F, 0.0F, 0.0F, -1.571F));
        PartDefinition p317 = parent.addOrReplaceChild("body_r88", CubeListBuilder.create()
                .texOffs(339, 660).addBox(-1.8F, -0.746F, -0.4F, 3.6F, 1.491F, 0.8F)
                , PartPose.offsetAndRotation(16.5F, 2.5F, -77.5F, 0.0F, 0.0F, -2.356F));
        PartDefinition p318 = parent.addOrReplaceChild("body_r89", CubeListBuilder.create()
                .texOffs(764, 645).addBox(-5.1F, -2.112F, -0.85F, 10.2F, 4.225F, 1.7F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -72.0F, 0.0F, 0.0F, -0.785F));
        PartDefinition p319 = parent.addOrReplaceChild("body_r90", CubeListBuilder.create()
                .texOffs(789, 645).addBox(-5.1F, -2.112F, -0.85F, 10.2F, 4.225F, 1.7F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -72.0F, 0.0F, 0.0F, -1.571F));
        PartDefinition p320 = parent.addOrReplaceChild("body_r91", CubeListBuilder.create()
                .texOffs(814, 645).addBox(-5.1F, -2.112F, -0.85F, 10.2F, 4.225F, 1.7F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -72.0F, 0.0F, 0.0F, -2.356F));
        PartDefinition p321 = parent.addOrReplaceChild("body_r92", CubeListBuilder.create()
                .texOffs(954, 645).addBox(-4.4F, -1.823F, -1.1F, 8.8F, 3.645F, 2.2F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -72.2F, 0.0F, 0.0F, -0.785F));
        PartDefinition p322 = parent.addOrReplaceChild("body_r93", CubeListBuilder.create()
                .texOffs(977, 645).addBox(-4.4F, -1.823F, -1.1F, 8.8F, 3.645F, 2.2F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -72.2F, 0.0F, 0.0F, -1.571F));
        PartDefinition p323 = parent.addOrReplaceChild("body_r94", CubeListBuilder.create()
                .texOffs(1000, 645).addBox(-4.4F, -1.823F, -1.1F, 8.8F, 3.645F, 2.2F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -72.2F, 0.0F, 0.0F, -2.356F));
        PartDefinition p324 = parent.addOrReplaceChild("body_r95", CubeListBuilder.create()
                .texOffs(808, 653).addBox(-2.5F, -1.036F, -0.5F, 5.0F, 2.071F, 1.0F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.35F, 0.0F, 0.0F, -0.785F));
        PartDefinition p325 = parent.addOrReplaceChild("body_r96", CubeListBuilder.create()
                .texOffs(821, 653).addBox(-2.5F, -1.036F, -0.5F, 5.0F, 2.071F, 1.0F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.35F, 0.0F, 0.0F, -1.571F));
        PartDefinition p326 = parent.addOrReplaceChild("body_r97", CubeListBuilder.create()
                .texOffs(834, 653).addBox(-2.5F, -1.036F, -0.5F, 5.0F, 2.071F, 1.0F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.35F, 0.0F, 0.0F, -2.356F));
        PartDefinition p327 = parent.addOrReplaceChild("body_r98", CubeListBuilder.create()
                .texOffs(424, 660).addBox(-1.7F, -0.704F, -0.3F, 3.4F, 1.408F, 0.6F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.9F, 0.0F, 0.0F, -0.785F));
        PartDefinition p328 = parent.addOrReplaceChild("body_r99", CubeListBuilder.create()
                .texOffs(433, 660).addBox(-1.7F, -0.704F, -0.3F, 3.4F, 1.408F, 0.6F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.9F, 0.0F, 0.0F, -1.571F));
        PartDefinition p329 = parent.addOrReplaceChild("body_r100", CubeListBuilder.create()
                .texOffs(442, 660).addBox(-1.7F, -0.704F, -0.3F, 3.4F, 1.408F, 0.6F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.9F, 0.0F, 0.0F, -2.356F));
        PartDefinition p330 = parent.addOrReplaceChild("body_r101", CubeListBuilder.create()
                .texOffs(687, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offset(-22.5F, -11.6F, -73.55F));
        PartDefinition p331 = parent.addOrReplaceChild("body_r102", CubeListBuilder.create()
                .texOffs(693, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -0.524F));
        PartDefinition p332 = parent.addOrReplaceChild("body_r103", CubeListBuilder.create()
                .texOffs(699, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -1.047F));
        PartDefinition p333 = parent.addOrReplaceChild("body_r104", CubeListBuilder.create()
                .texOffs(705, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -1.571F));
    }

    private static void parts13(PartDefinition parent) {
        PartDefinition p334 = parent.addOrReplaceChild("body_r105", CubeListBuilder.create()
                .texOffs(711, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -2.094F));
        PartDefinition p335 = parent.addOrReplaceChild("body_r106", CubeListBuilder.create()
                .texOffs(717, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -2.618F));
        PartDefinition p336 = parent.addOrReplaceChild("body_r107", CubeListBuilder.create()
                .texOffs(723, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -3.142F));
        PartDefinition p337 = parent.addOrReplaceChild("body_r108", CubeListBuilder.create()
                .texOffs(729, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -3.665F));
        PartDefinition p338 = parent.addOrReplaceChild("body_r109", CubeListBuilder.create()
                .texOffs(735, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -4.189F));
        PartDefinition p339 = parent.addOrReplaceChild("body_r110", CubeListBuilder.create()
                .texOffs(741, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -4.712F));
        PartDefinition p340 = parent.addOrReplaceChild("body_r111", CubeListBuilder.create()
                .texOffs(747, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -5.236F));
        PartDefinition p341 = parent.addOrReplaceChild("body_r112", CubeListBuilder.create()
                .texOffs(753, 660).addBox(-1.013F, -3.875F, -0.225F, 2.026F, 0.75F, 0.45F)
                , PartPose.offsetAndRotation(-22.5F, -11.6F, -73.55F, 0.0F, 0.0F, -5.76F));
        PartDefinition p342 = parent.addOrReplaceChild("body_r113", CubeListBuilder.create()
                .texOffs(847, 653).addBox(-2.4F, -0.994F, -0.55F, 4.8F, 1.988F, 1.1F)
                , PartPose.offsetAndRotation(-16.5F, 2.5F, -77.2F, 0.0F, 0.0F, -0.785F));
        PartDefinition p343 = parent.addOrReplaceChild("body_r114", CubeListBuilder.create()
                .texOffs(860, 653).addBox(-2.4F, -0.994F, -0.55F, 4.8F, 1.988F, 1.1F)
                , PartPose.offsetAndRotation(-16.5F, 2.5F, -77.2F, 0.0F, 0.0F, -1.571F));
        PartDefinition p344 = parent.addOrReplaceChild("body_r115", CubeListBuilder.create()
                .texOffs(873, 653).addBox(-2.4F, -0.994F, -0.55F, 4.8F, 1.988F, 1.1F)
                , PartPose.offsetAndRotation(-16.5F, 2.5F, -77.2F, 0.0F, 0.0F, -2.356F));
        PartDefinition p345 = parent.addOrReplaceChild("body_r116", CubeListBuilder.create()
                .texOffs(349, 660).addBox(-1.8F, -0.746F, -0.4F, 3.6F, 1.491F, 0.8F)
                , PartPose.offsetAndRotation(-16.5F, 2.5F, -77.5F, 0.0F, 0.0F, -0.785F));
        PartDefinition p346 = parent.addOrReplaceChild("body_r117", CubeListBuilder.create()
                .texOffs(359, 660).addBox(-1.8F, -0.746F, -0.4F, 3.6F, 1.491F, 0.8F)
                , PartPose.offsetAndRotation(-16.5F, 2.5F, -77.5F, 0.0F, 0.0F, -1.571F));
        PartDefinition p347 = parent.addOrReplaceChild("body_r118", CubeListBuilder.create()
                .texOffs(369, 660).addBox(-1.8F, -0.746F, -0.4F, 3.6F, 1.491F, 0.8F)
                , PartPose.offsetAndRotation(-16.5F, 2.5F, -77.5F, 0.0F, 0.0F, -2.356F));
        PartDefinition p348 = parent.addOrReplaceChild("body_r119", CubeListBuilder.create()
                .texOffs(34, 653).addBox(-2.3F, -0.953F, -1.7F, 4.6F, 1.905F, 3.4F)
                , PartPose.offsetAndRotation(18.5F, 4.2F, 78.3F, 0.0F, 0.0F, -0.785F));
        PartDefinition p349 = parent.addOrReplaceChild("body_r120", CubeListBuilder.create()
                .texOffs(51, 653).addBox(-2.3F, -0.953F, -1.7F, 4.6F, 1.905F, 3.4F)
                , PartPose.offsetAndRotation(18.5F, 4.2F, 78.3F, 0.0F, 0.0F, -1.571F));
        PartDefinition p350 = parent.addOrReplaceChild("body_r121", CubeListBuilder.create()
                .texOffs(68, 653).addBox(-2.3F, -0.953F, -1.7F, 4.6F, 1.905F, 3.4F)
                , PartPose.offsetAndRotation(18.5F, 4.2F, 78.3F, 0.0F, 0.0F, -2.356F));
        PartDefinition p351 = parent.addOrReplaceChild("body_r122", CubeListBuilder.create()
                .texOffs(567, 660).addBox(-1.55F, -0.642F, -0.2F, 3.1F, 1.284F, 0.4F)
                , PartPose.offsetAndRotation(18.5F, 4.2F, 80.1F, 0.0F, 0.0F, -0.785F));
        PartDefinition p352 = parent.addOrReplaceChild("body_r123", CubeListBuilder.create()
                .texOffs(575, 660).addBox(-1.55F, -0.642F, -0.2F, 3.1F, 1.284F, 0.4F)
                , PartPose.offsetAndRotation(18.5F, 4.2F, 80.1F, 0.0F, 0.0F, -1.571F));
        PartDefinition p353 = parent.addOrReplaceChild("body_r124", CubeListBuilder.create()
                .texOffs(583, 660).addBox(-1.55F, -0.642F, -0.2F, 3.1F, 1.284F, 0.4F)
                , PartPose.offsetAndRotation(18.5F, 4.2F, 80.1F, 0.0F, 0.0F, -2.356F));
        PartDefinition p354 = parent.addOrReplaceChild("body_r125", CubeListBuilder.create()
                .texOffs(85, 653).addBox(-2.3F, -0.953F, -1.7F, 4.6F, 1.905F, 3.4F)
                , PartPose.offsetAndRotation(-18.5F, 4.2F, 78.3F, 0.0F, 0.0F, -0.785F));
        PartDefinition p355 = parent.addOrReplaceChild("body_r126", CubeListBuilder.create()
                .texOffs(102, 653).addBox(-2.3F, -0.953F, -1.7F, 4.6F, 1.905F, 3.4F)
                , PartPose.offsetAndRotation(-18.5F, 4.2F, 78.3F, 0.0F, 0.0F, -1.571F));
        PartDefinition p356 = parent.addOrReplaceChild("body_r127", CubeListBuilder.create()
                .texOffs(119, 653).addBox(-2.3F, -0.953F, -1.7F, 4.6F, 1.905F, 3.4F)
                , PartPose.offsetAndRotation(-18.5F, 4.2F, 78.3F, 0.0F, 0.0F, -2.356F));
        PartDefinition p357 = parent.addOrReplaceChild("body_r128", CubeListBuilder.create()
                .texOffs(591, 660).addBox(-1.55F, -0.642F, -0.2F, 3.1F, 1.284F, 0.4F)
                , PartPose.offsetAndRotation(-18.5F, 4.2F, 80.1F, 0.0F, 0.0F, -0.785F));
        PartDefinition p358 = parent.addOrReplaceChild("body_r129", CubeListBuilder.create()
                .texOffs(599, 660).addBox(-1.55F, -0.642F, -0.2F, 3.1F, 1.284F, 0.4F)
                , PartPose.offsetAndRotation(-18.5F, 4.2F, 80.1F, 0.0F, 0.0F, -1.571F));
        PartDefinition p359 = parent.addOrReplaceChild("body_r130", CubeListBuilder.create()
                .texOffs(607, 660).addBox(-1.55F, -0.642F, -0.2F, 3.1F, 1.284F, 0.4F)
                , PartPose.offsetAndRotation(-18.5F, 4.2F, 80.1F, 0.0F, 0.0F, -2.356F));
        PartDefinition p360 = parent.addOrReplaceChild("body_r131", CubeListBuilder.create()
                .texOffs(869, 534).addBox(-14.2F, -2.825F, -4.7F, 28.4F, 5.649F, 9.4F)
                , PartPose.offsetAndRotation(0.0F, -14.0F, 82.0F, 0.0F, 0.0F, -0.393F));
        PartDefinition p361 = parent.addOrReplaceChild("body_r132", CubeListBuilder.create()
                .texOffs(946, 534).addBox(-14.2F, -2.825F, -4.7F, 28.4F, 5.649F, 9.4F)
                , PartPose.offsetAndRotation(0.0F, -14.0F, 82.0F, 0.0F, 0.0F, -0.785F));
        PartDefinition p362 = parent.addOrReplaceChild("body_r133", CubeListBuilder.create()
                .texOffs(0, 554).addBox(-14.2F, -2.825F, -4.7F, 28.4F, 5.649F, 9.4F)
                , PartPose.offsetAndRotation(0.0F, -14.0F, 82.0F, 0.0F, 0.0F, -1.178F));
        PartDefinition p363 = parent.addOrReplaceChild("body_r134", CubeListBuilder.create()
                .texOffs(77, 554).addBox(-14.2F, -2.825F, -4.7F, 28.4F, 5.649F, 9.4F)
                , PartPose.offsetAndRotation(0.0F, -14.0F, 82.0F, 0.0F, 0.0F, -1.571F));
        PartDefinition p364 = parent.addOrReplaceChild("body_r135", CubeListBuilder.create()
                .texOffs(154, 554).addBox(-14.2F, -2.825F, -4.7F, 28.4F, 5.649F, 9.4F)
                , PartPose.offsetAndRotation(0.0F, -14.0F, 82.0F, 0.0F, 0.0F, -1.963F));
        PartDefinition p365 = parent.addOrReplaceChild("body_r136", CubeListBuilder.create()
                .texOffs(231, 554).addBox(-14.2F, -2.825F, -4.7F, 28.4F, 5.649F, 9.4F)
                , PartPose.offsetAndRotation(0.0F, -14.0F, 82.0F, 0.0F, 0.0F, -2.356F));
        PartDefinition p366 = parent.addOrReplaceChild("body_r137", CubeListBuilder.create()
                .texOffs(308, 554).addBox(-14.2F, -2.825F, -4.7F, 28.4F, 5.649F, 9.4F)
                , PartPose.offsetAndRotation(0.0F, -14.0F, 82.0F, 0.0F, 0.0F, -2.749F));
        PartDefinition p367 = parent.addOrReplaceChild("body_r138", CubeListBuilder.create()
                .texOffs(651, 481).addBox(-1.7F, -9.7F, -2.6F, 3.4F, 19.4F, 5.1F)
                , PartPose.offsetAndRotation(29.3F, -28.7F, -24.0F, -0.305F, 0.0F, 0.0F));
        PartDefinition p368 = parent.addOrReplaceChild("body_r139", CubeListBuilder.create()
                .texOffs(669, 481).addBox(-1.7F, -9.7F, -2.6F, 3.4F, 19.4F, 5.1F)
                , PartPose.offsetAndRotation(-29.3F, -28.7F, -24.0F, -0.305F, 0.0F, 0.0F));
    }

    private static void parts14(PartDefinition parent) {
        PartDefinition p369 = parent.addOrReplaceChild("body_r140", CubeListBuilder.create()
                .texOffs(687, 481).addBox(-6.5F, -19.7F, -1.7F, 13.0F, 19.7F, 3.4F)
                , PartPose.offsetAndRotation(13.5F, 3.2F, 9.7F, -0.175F, 0.0F, 0.0F));
        PartDefinition p370 = parent.addOrReplaceChild("body_r141", CubeListBuilder.create()
                .texOffs(542, 509).addBox(-7.1F, -16.2F, -2.2F, 1.2F, 16.0F, 4.5F)
                , PartPose.offsetAndRotation(13.5F, 3.2F, 9.7F, -0.175F, 0.0F, 0.0F));
        PartDefinition p371 = parent.addOrReplaceChild("body_r142", CubeListBuilder.create()
                .texOffs(555, 509).addBox(5.9F, -16.2F, -2.2F, 1.2F, 16.0F, 4.5F)
                , PartPose.offsetAndRotation(13.5F, 3.2F, 9.7F, -0.175F, 0.0F, 0.0F));
        PartDefinition p372 = parent.addOrReplaceChild("body_r143", CubeListBuilder.create()
                .texOffs(633, 625).addBox(-3.5F, -25.2F, -1.3F, 7.0F, 5.5F, 3.2F)
                , PartPose.offsetAndRotation(13.5F, 3.2F, 9.7F, -0.175F, 0.0F, 0.0F));
        PartDefinition p373 = parent.addOrReplaceChild("body_r144", CubeListBuilder.create()
                .texOffs(721, 481).addBox(-6.5F, -19.7F, -1.7F, 13.0F, 19.7F, 3.4F)
                , PartPose.offsetAndRotation(-13.5F, 3.2F, 9.7F, -0.175F, 0.0F, 0.0F));
        PartDefinition p374 = parent.addOrReplaceChild("body_r145", CubeListBuilder.create()
                .texOffs(568, 509).addBox(5.9F, -16.2F, -2.2F, 1.2F, 16.0F, 4.5F)
                , PartPose.offsetAndRotation(-13.5F, 3.2F, 9.7F, -0.175F, 0.0F, 0.0F));
        PartDefinition p375 = parent.addOrReplaceChild("body_r146", CubeListBuilder.create()
                .texOffs(581, 509).addBox(-7.1F, -16.2F, -2.2F, 1.2F, 16.0F, 4.5F)
                , PartPose.offsetAndRotation(-13.5F, 3.2F, 9.7F, -0.175F, 0.0F, 0.0F));
        PartDefinition p376 = parent.addOrReplaceChild("body_r147", CubeListBuilder.create()
                .texOffs(655, 625).addBox(-3.5F, -25.2F, -1.3F, 7.0F, 5.5F, 3.2F)
                , PartPose.offsetAndRotation(-13.5F, 3.2F, 9.7F, -0.175F, 0.0F, 0.0F));
        PartDefinition p377 = parent.addOrReplaceChild("body_r148", CubeListBuilder.create()
                .texOffs(388, 481).addBox(-23.5F, -20.7F, -1.0F, 22.0F, 20.7F, 3.8F)
                , PartPose.offsetAndRotation(0.0F, 3.2F, 27.0F, -0.14F, 0.0F, 0.0F));
        PartDefinition p378 = parent.addOrReplaceChild("body_r149", CubeListBuilder.create()
                .texOffs(677, 625).addBox(-16.3F, -26.2F, -0.4F, 7.6F, 5.5F, 2.8F)
                , PartPose.offsetAndRotation(0.0F, 3.2F, 27.0F, -0.14F, 0.0F, 0.0F));
        PartDefinition p379 = parent.addOrReplaceChild("body_r150", CubeListBuilder.create()
                .texOffs(441, 481).addBox(-11.0F, -20.7F, -1.0F, 22.0F, 20.7F, 3.8F)
                , PartPose.offsetAndRotation(0.0F, 3.2F, 27.0F, -0.14F, 0.0F, 0.0F));
        PartDefinition p380 = parent.addOrReplaceChild("body_r151", CubeListBuilder.create()
                .texOffs(699, 625).addBox(-3.8F, -26.2F, -0.4F, 7.6F, 5.5F, 2.8F)
                , PartPose.offsetAndRotation(0.0F, 3.2F, 27.0F, -0.14F, 0.0F, 0.0F));
        PartDefinition p381 = parent.addOrReplaceChild("body_r152", CubeListBuilder.create()
                .texOffs(494, 481).addBox(1.5F, -20.7F, -1.0F, 22.0F, 20.7F, 3.8F)
                , PartPose.offsetAndRotation(0.0F, 3.2F, 27.0F, -0.14F, 0.0F, 0.0F));
        PartDefinition p382 = parent.addOrReplaceChild("body_r153", CubeListBuilder.create()
                .texOffs(721, 625).addBox(8.7F, -26.2F, -0.4F, 7.6F, 5.5F, 2.8F)
                , PartPose.offsetAndRotation(0.0F, 3.2F, 27.0F, -0.14F, 0.0F, 0.0F));
        PartDefinition p383 = parent.addOrReplaceChild("body_r154", CubeListBuilder.create()
                .texOffs(886, 653).addBox(-2.176F, -6.95F, -0.8F, 4.351F, 1.5F, 1.6F)
                , PartPose.offsetAndRotation(13.5F, -8.0F, -11.5F, 0.384F, 0.0F, 0.0F));
        PartDefinition p384 = parent.addOrReplaceChild("body_r155", CubeListBuilder.create()
                .texOffs(899, 653).addBox(-2.176F, -6.95F, -0.8F, 4.351F, 1.5F, 1.6F)
                , PartPose.offsetAndRotation(13.5F, -8.0F, -11.5F, 0.384F, 0.0F, -0.628F));
        PartDefinition p385 = parent.addOrReplaceChild("body_r156", CubeListBuilder.create()
                .texOffs(912, 653).addBox(-2.176F, -6.95F, -0.8F, 4.351F, 1.5F, 1.6F)
                , PartPose.offsetAndRotation(13.5F, -8.0F, -11.5F, 0.384F, 0.0F, -1.257F));
        PartDefinition p386 = parent.addOrReplaceChild("body_r157", CubeListBuilder.create()
                .texOffs(925, 653).addBox(-2.176F, -6.95F, -0.8F, 4.351F, 1.5F, 1.6F)
                , PartPose.offsetAndRotation(13.5F, -8.0F, -11.5F, 0.384F, 0.0F, -1.885F));
        PartDefinition p387 = parent.addOrReplaceChild("body_r158", CubeListBuilder.create()
                .texOffs(938, 653).addBox(-2.176F, -6.95F, -0.8F, 4.351F, 1.5F, 1.6F)
                , PartPose.offsetAndRotation(13.5F, -8.0F, -11.5F, 0.384F, 0.0F, -2.513F));
        PartDefinition p388 = parent.addOrReplaceChild("body_r159", CubeListBuilder.create()
                .texOffs(951, 653).addBox(-2.176F, -6.95F, -0.8F, 4.351F, 1.5F, 1.6F)
                , PartPose.offsetAndRotation(13.5F, -8.0F, -11.5F, 0.384F, 0.0F, -3.142F));
        PartDefinition p389 = parent.addOrReplaceChild("body_r160", CubeListBuilder.create()
                .texOffs(964, 653).addBox(-2.176F, -6.95F, -0.8F, 4.351F, 1.5F, 1.6F)
                , PartPose.offsetAndRotation(13.5F, -8.0F, -11.5F, 0.384F, 0.0F, -3.77F));
        PartDefinition p390 = parent.addOrReplaceChild("body_r161", CubeListBuilder.create()
                .texOffs(977, 653).addBox(-2.176F, -6.95F, -0.8F, 4.351F, 1.5F, 1.6F)
                , PartPose.offsetAndRotation(13.5F, -8.0F, -11.5F, 0.384F, 0.0F, -4.398F));
        PartDefinition p391 = parent.addOrReplaceChild("body_r162", CubeListBuilder.create()
                .texOffs(990, 653).addBox(-2.176F, -6.95F, -0.8F, 4.351F, 1.5F, 1.6F)
                , PartPose.offsetAndRotation(13.5F, -8.0F, -11.5F, 0.384F, 0.0F, -5.027F));
        PartDefinition p392 = parent.addOrReplaceChild("body_r163", CubeListBuilder.create()
                .texOffs(1003, 653).addBox(-2.176F, -6.95F, -0.8F, 4.351F, 1.5F, 1.6F)
                , PartPose.offsetAndRotation(13.5F, -8.0F, -11.5F, 0.384F, 0.0F, -5.655F));
        PartDefinition p393 = parent.addOrReplaceChild("body_r164", CubeListBuilder.create()
                .texOffs(275, 660).addBox(-5.0F, -0.7F, -0.6F, 10.0F, 1.3F, 1.1F)
                , PartPose.offsetAndRotation(13.5F, -8.0F, -11.5F, 0.384F, 0.0F, 0.0F));
        PartDefinition p394 = parent.addOrReplaceChild("body_r165", CubeListBuilder.create()
                .texOffs(302, 645).addBox(-1.3F, 0.4F, -0.6F, 2.6F, 5.0F, 1.1F)
                , PartPose.offsetAndRotation(13.5F, -8.0F, -11.5F, 0.384F, 0.0F, 0.0F));
        PartDefinition p395 = parent.addOrReplaceChild("body_r166", CubeListBuilder.create()
                .texOffs(214, 653).addBox(-1.7F, -1.8F, -1.1F, 3.4F, 3.6F, 2.1F)
                , PartPose.offsetAndRotation(13.5F, -8.0F, -11.5F, 0.384F, 0.0F, 0.0F));
        PartDefinition p396 = parent.addOrReplaceChild("door_l", CubeListBuilder.create()
                .texOffs(55, 481).addBox(-2.4F, -0.2F, -11.6F, 3.4F, 2.3F, 23.2F)
                .texOffs(849, 509).addBox(-2.2F, 1.4F, -11.6F, 3.0F, 18.0F, 1.8F)
                .texOffs(860, 509).addBox(-2.2F, 1.4F, 9.8F, 3.0F, 18.0F, 1.8F)
                .texOffs(165, 481).addBox(-2.2F, 17.4F, -11.6F, 3.2F, 2.2F, 23.2F)
                .texOffs(778, 534).addBox(-2.8F, 2.0F, -11.2F, 1.2F, 15.4F, 1.4F)
                .texOffs(0, 445).addBox(-1.2F, 2.0F, -9.8F, 0.7F, 15.4F, 19.6F)
                , PartPose.offset(30.2F, -38.4F, 16.0F));
        PartDefinition p397 = p396.addOrReplaceChild("door_l_tip", CubeListBuilder.create()
                .texOffs(787, 301).addBox(-1.2F, 0.2F, -11.5F, 2.0F, 27.8F, 23.0F)
                .texOffs(99, 356).addBox(-3.4F, 0.2F, -11.0F, 2.2F, 25.8F, 22.0F)
                .texOffs(479, 445).addBox(-1.6F, 23.0F, -11.5F, 2.9F, 5.0F, 23.0F)
                .texOffs(210, 625).addBox(0.8F, 5.6F, -11.2F, 1.5F, 1.8F, 7.7F)
                .texOffs(226, 653).addBox(0.8F, 3.4F, -10.8F, 1.7F, 2.0F, 3.4F)
                , PartPose.offset(0.0F, 19.4F, 0.0F));
    }

    private static void parts15(PartDefinition parent) {
        PartDefinition p398 = parent.addOrReplaceChild("door_r", CubeListBuilder.create()
                .texOffs(110, 481).addBox(-1.0F, -0.2F, -11.6F, 3.4F, 2.3F, 23.2F)
                .texOffs(871, 509).addBox(-0.8F, 1.4F, -11.6F, 3.0F, 18.0F, 1.8F)
                .texOffs(882, 509).addBox(-0.8F, 1.4F, 9.8F, 3.0F, 18.0F, 1.8F)
                .texOffs(219, 481).addBox(-1.0F, 17.4F, -11.6F, 3.2F, 2.2F, 23.2F)
                .texOffs(785, 534).addBox(1.6F, 2.0F, -11.2F, 1.2F, 15.4F, 1.4F)
                .texOffs(42, 445).addBox(0.5F, 2.0F, -9.8F, 0.7F, 15.4F, 19.6F)
                , PartPose.offset(-30.2F, -38.4F, 16.0F));
        PartDefinition p399 = p398.addOrReplaceChild("door_r_tip", CubeListBuilder.create()
                .texOffs(838, 301).addBox(-0.8F, 0.2F, -11.5F, 2.0F, 27.8F, 23.0F)
                .texOffs(149, 356).addBox(1.2F, 0.2F, -11.0F, 2.2F, 25.8F, 22.0F)
                .texOffs(532, 445).addBox(-1.3F, 23.0F, -11.5F, 2.9F, 5.0F, 23.0F)
                .texOffs(230, 625).addBox(-2.3F, 5.6F, -11.2F, 1.5F, 1.8F, 7.7F)
                .texOffs(238, 653).addBox(-2.5F, 3.4F, -10.8F, 1.7F, 2.0F, 3.4F)
                , PartPose.offset(0.0F, 19.4F, 0.0F));
        PartDefinition p400 = parent.addOrReplaceChild("glass", CubeListBuilder.create()
                .texOffs(879, 406).addBox(28.9F, -29.0F, -24.5F, 0.7F, 9.0F, 25.3F)
                .texOffs(261, 445).addBox(28.9F, -36.6F, -21.8F, 0.7F, 7.6F, 22.6F)
                .texOffs(121, 406).addBox(28.9F, -36.4F, 31.4F, 0.7F, 11.8F, 26.2F)
                .texOffs(933, 406).addBox(-29.6F, -29.0F, -24.5F, 0.7F, 9.0F, 25.3F)
                .texOffs(309, 445).addBox(-29.6F, -36.6F, -21.8F, 0.7F, 7.6F, 22.6F)
                .texOffs(176, 406).addBox(-29.6F, -36.4F, 31.4F, 0.7F, 11.8F, 26.2F)
                .texOffs(144, 601).addBox(-22.0F, -36.0F, 75.2F, 44.0F, 9.8F, 0.6F)
                , PartPose.offset(0.0F, 0.0F, 0.0F));
        PartDefinition p401 = p400.addOrReplaceChild("glass_r0", CubeListBuilder.create()
                .texOffs(293, 509).addBox(-27.4F, -9.7F, -0.4F, 54.8F, 19.4F, 1.0F)
                , PartPose.offsetAndRotation(0.0F, -28.7F, -24.0F, -0.305F, 0.0F, 0.0F));
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(AbstractCarEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        // колёса
        float spin = entity.clientWheelSpin;
        wheelFLSpin.xRot = spin;
        wheelFRSpin.xRot = spin;
        wheelRL.xRot = spin;
        wheelRR.xRot = spin;
        float steer = entity.steerAngle();
        wheelFL.yRot = steer;
        wheelFR.yRot = steer;

        // подвеска
        body.xRot = entity.suspensionPitch();
        body.zRot = entity.suspensionRoll();

        // крылья-двери
        float speed = Math.abs(entity.carSpeed());
        boolean busy = entity.isVehicle() || speed > 0.03F;
        float[] st = WINGS.computeIfAbsent(entity, e -> new float[]{0.0F, ageInTicks, 0.0F});
        float dt = Mth.clamp(ageInTicks - st[1], 0.0F, 4.0F);
        st[1] = ageInTicks;
        st[0] = Mth.clamp(st[0] + (busy ? dt : -dt) * OPEN_RATE, 0.0F, 1.0F);
        st[2] += dt * WING_FREQ * (1.0F + Math.min(0.6F, speed * 0.9F));

        float open = st[0];
        float ease = open * open * (3.0F - 2.0F * open);
        float flap = Mth.sin(st[2]) - 0.16F * Mth.sin(2.0F * st[2]);
        float lag = st[2] - TIP_LAG;
        float tipFlap = Mth.sin(lag) - 0.1F * Mth.sin(2.0F * lag);
        float door = ease * (WING_BASE + WING_AMP * open * flap);
        float tip = ease * (TIP_BASE + TIP_AMP * open * tipFlap);

        doorL.zRot = -door;
        doorLTip.zRot = -tip;
        doorR.zRot = door;
        doorRTip.zRot = tip;
    }
}
