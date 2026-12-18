package ru.dfcraft.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.CyberScooterEntity;
import ru.dfcraft.DFcraft;

/**
 * Пока игрок едет на самокате, обе руки вытянуты вниз-вперёд — он держится за руль.
 *
 * <p>Углы посчитаны от геометрии модели, а не подобраны на глаз. Плечо наездника —
 * (±5, 2) в пикселях модели, рука от плеча до кисти — 10 пикселей (0.625 блока).
 * Грипсы после подъёма руля в {@link CyberScooterModel} стоят на x = ±7.5 px,
 * y ≈ 5.44 px модели (1.16 блока над землёй, 0.86 над ступнями наездника) и z ≈ −7.8 px.
 * Вектор плечо→грипс = (0.156, −0.515, −0.368), длина 0.65 ≈ длине руки, поэтому
 * кисти ложатся ровно на грипсы. Отсюда: xRot = −0.60, zRot = ±0.29 (наружу).
 *
 * <p>Поза ставится в {@code RenderPlayerEvent.Pre} (после {@code setModelProperties()}),
 * а сбрасывается в {@code Post} в {@code EMPTY}: модель общая для всех игроков, и без
 * сброса поза «залипала» бы на следующих прохожих. Сами углы применяет
 * {@code HumanoidModel.setupAnim} через {@code ArmPose.applyTransform} — правки поворотов
 * напрямую в {@code Pre} были бы затёрты при следующем {@code setupAnim}.
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class ScooterRiderPose {
    private static final float RIDER_ARM_XROT = -0.60F;
    private static final float RIDER_ARM_ZROT = 0.29F;

    /** Кастомная поза: обе руки вниз-вперёд, кисти на грипсах руля. */
    private static final HumanoidModel.ArmPose RIDER = HumanoidModel.ArmPose.create(
        "DFCRAFT_SCOOTER_RIDER", false,
        (model, entity, arm) -> {
            ModelPart part = arm == HumanoidArm.LEFT ? model.leftArm : model.rightArm;
            part.xRot = RIDER_ARM_XROT;
            part.yRot = 0.0F;
            part.zRot = arm == HumanoidArm.LEFT ? RIDER_ARM_ZROT : -RIDER_ARM_ZROT;
        });

    private ScooterRiderPose() { }

    @SubscribeEvent
    public static void pre(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity().getVehicle() instanceof CyberScooterEntity)) return;
        PlayerModel<?> model = event.getRenderer().getModel();
        model.rightArmPose = RIDER;
        model.leftArmPose = RIDER;
    }

    @SubscribeEvent
    public static void post(RenderPlayerEvent.Post event) {
        if (!(event.getEntity().getVehicle() instanceof CyberScooterEntity)) return;
        PlayerModel<?> model = event.getRenderer().getModel();
        model.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        // На случай, если поза не успела примениться (игрок слез на этом же кадре).
        resetArm(model.rightArm);
        resetArm(model.leftArm);
    }

    private static void resetArm(ModelPart arm) {
        if (arm == null) return;
        arm.xRot = 0.0F;
        arm.yRot = 0.0F;
        arm.zRot = 0.0F;
    }
}
