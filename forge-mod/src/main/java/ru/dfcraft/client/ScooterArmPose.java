package ru.dfcraft.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.client.IArmPoseTransformer;

/**
 * Поза рук «на руле самоката».
 *
 * <p>Ванильный {@link HumanoidModel.ArmPose} — enum, поэтому добавить в него свой элемент обычным кодом
 * нельзя. Forge патчит этот enum как {@code IExtensibleEnum} и даёт фабрику {@code ArmPose.create(...)};
 * рантайм-расширение подставляет новый элемент в {@code $VALUES} при загрузке класса (это и есть
 * Forge enum extender). Отдельный файл + одна ветка в {@link CarClientController} — чтобы откатить
 * одной строкой, если что-то пойдёт не так.</p>
 */
public final class ScooterArmPose {
    /** Руки вытянуты вперёд-вниз и чуть сведены к рулю; корпус не трогаем. */
    private static final IArmPoseTransformer HANDLEBARS = (model, entity, arm) -> {
        if (arm == HumanoidArm.RIGHT) {
            model.rightArm.xRot = -1.02F;
            model.rightArm.yRot = -0.32F;
            model.rightArm.zRot = 0.10F;
        } else {
            model.leftArm.xRot = -1.02F;
            model.leftArm.yRot = 0.32F;
            model.leftArm.zRot = -0.10F;
        }
    };

    /** Новый элемент enum: "DFCRAFT_HANDLEBARS". */
    public static final HumanoidModel.ArmPose HANDLEBARS_POSE =
        HumanoidModel.ArmPose.create("DFCRAFT_HANDLEBARS", false, HANDLEBARS);

    private ScooterArmPose() { }
}
