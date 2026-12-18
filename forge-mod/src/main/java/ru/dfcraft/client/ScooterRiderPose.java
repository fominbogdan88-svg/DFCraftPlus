package ru.dfcraft.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.CyberScooterEntity;
import ru.dfcraft.DFcraft;

/**
 * Поза гонщика на самокате для ВСЕХ игроков.
 *
 * ArmPose DFCRAFT_SCOOTER объявлен через Forge enum extender (META-INF/enumextender.json, см. ниже);
 * его IArmPoseTransformer вызывается из HumanoidModel.setupAnim после расчёта ног и качания рук,
 * поэтому наши углы не перетираются.
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class ScooterRiderPose {
    private static final float DEG = (float) (Math.PI / 180.0);
    /** Заполняется Forge при загрузке (имя константы = name в enumextender.json). */
    private static HumanoidModel.ArmPose pose;

    private ScooterRiderPose() { }

    /** Вызывается из enumextender.json как ссылка на метод. */
    public static void transform(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        if (!(entity.getVehicle() instanceof CyberScooterEntity)) return;
        boolean right = arm == HumanoidArm.RIGHT;
        ModelPartsAccess.arm(model, right).xRot = -75f * DEG;                       // вперёд-вниз
        ModelPartsAccess.arm(model, right).yRot = (right ? -1 : 1) * 2f * DEG;
        ModelPartsAccess.arm(model, right).zRot = (right ? 1 : -1) * 9f * DEG;      // наружу: кисть ровно на грипсе
        if (right) {                                                                // торс/ноги/голова — один раз за кадр
            model.body.xRot = 8f * DEG;                                             // торс вперёд
            model.rightLeg.xRot = -0.10f; model.rightLeg.yRot = 0f; model.rightLeg.zRot = 0.02f;   // на деке
            model.leftLeg.xRot = 0.42f;   model.leftLeg.yRot = 0f;  model.leftLeg.zRot = -0.02f;   // сзади, колено согнуто
            model.head.yRot = Mth.clamp(model.head.yRot, -14f * DEG, 14f * DEG);    // голова по ходу движения
            model.head.xRot = model.head.xRot - 8f * DEG * 0.5f;
        }
    }

    @SubscribeEvent
    public static void pre(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity().getVehicle() instanceof CyberScooterEntity)) return;
        PlayerModel<?> model = event.getRenderer().getModel();
        model.rightArmPose = pose != null ? pose : HumanoidModel.ArmPose.CROSSBOW_HOLD;     // запасной вариант
        model.leftArmPose = pose != null ? pose : HumanoidModel.ArmPose.CROSSBOW_HOLD;
    }

    @SubscribeEvent
    public static void post(RenderPlayerEvent.Post event) {
        if (!(event.getEntity().getVehicle() instanceof CyberScooterEntity)) return;
        PlayerModel<?> model = event.getRenderer().getModel();
        model.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
    }

    /** Мелкий помощник: рука модели по стороне. */
    private static final class ModelPartsAccess {
        static net.minecraft.client.model.geom.ModelPart arm(HumanoidModel<?> m, boolean right) { return right ? m.rightArm : m.leftArm; }
    }

    /** Найти зарегистрированный enum и запомнить его (вызвать из FMLClientSetupEvent). */
    public static void bindPose() {
        for (HumanoidModel.ArmPose p : HumanoidModel.ArmPose.values()) if (p.name().equals("DFCRAFT_SCOOTER")) pose = p;
    }
}
