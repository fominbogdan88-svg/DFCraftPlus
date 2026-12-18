package ru.dfcraft.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraftforge.client.IArmPoseTransformer;

/**
 * Поза гонщика на самокате.
 *
 * <p>Ванильный {@link HumanoidModel.ArmPose} — enum; Forge патчит его как {@code IExtensibleEnum}, а
 * {@code ArmPose.create(...)} подставляет новый элемент при загрузке класса. Трансформер вызывается
 * из {@code HumanoidModel.setupAnim} для каждой руки (после расчёта ног и качания рук) и делегирует
 * всю работу в {@link ScooterRiderAnimator}. Класс отдельный и грузится лениво — при первом кадре
 * с гонщиком, а не при старте мода.</p>
 */
public final class ScooterArmPose {
    private static final IArmPoseTransformer TRANSFORMER = ScooterRiderAnimator::apply;

    /** Новый элемент enum: "DFCRAFT_SCOOTER_RIDER". */
    public static final HumanoidModel.ArmPose RIDER_POSE =
        HumanoidModel.ArmPose.create("DFCRAFT_SCOOTER_RIDER", false, TRANSFORMER);

    private ScooterArmPose() { }
}
