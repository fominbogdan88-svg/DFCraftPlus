package ru.dfcraft.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.CyberScooterEntity;
import ru.dfcraft.DFcraft;

/**
 * Анимации игрока, который едет на самокате (видны ВСЕМ игрокам в третьем лице).
 *
 * <p>Как это работает:
 * <ol>
 *   <li>{@link #pre} перед отрисовкой игрока на самокате включает ванильный флаг {@code crouching}
 *       (даёт наклон корпуса ~28° и опущенные плечи — стойка «над рулём») и ставит обеим рукам
 *       {@link ScooterArmPose#RIDER_POSE}.</li>
 *   <li>{@link #apply} вызывается из {@code HumanoidModel.setupAnim} для каждой руки и дорисовывает
 *       всё остальное: руки точно на грипсах (угол считается от плеча до хвата), ноги на деке,
 *       наклон в повороте, стойки покоя / толчка / буста / прыжка.</li>
 *   <li>{@link #post} сбрасывает zRot корпуса и головы — ванильная модель общая для всех игроков,
 *       а {@code zRot} она сама не обнуляет.</li>
 * </ol>
 *
 * <p>Состояния (плавно смешиваются по весам из {@link CyberScooterEntity}):
 * <ul>
 *   <li><b>Покой / езда</b> — правая нога впереди, левая сзади на крыле, колени чуть «играют».</li>
 *   <li><b>Толчок</b> (малая скорость) — левая нога машет назад, правая приседает.</li>
 *   <li><b>Буст</b> (Sprint) — ноги шире, гонщик ниже (см. RIDER_SINK_BOOST), руки собраны.</li>
 *   <li><b>Воздух</b> — левая нога подтянута назад, тело качается, руки тянут руль на себя.</li>
 *   <li><b>Поворот</b> — корпус заваливается в сторону поворота, голова остаётся ровно,
 *       ближняя рука тянется к себе, дальняя вперёд вместе с рулём.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class ScooterRiderAnimator {
    /** Ванильная «присевшая» поза добавляет рукам +0.4 рад по X — вычитаем, чтобы попасть в грипсы. */
    private static final float VANILLA_CROUCH_ARM_BIAS = 0.4F;

    /** Базовая стойка: правая нога вперёд (xRot < 0), левая назад (xRot > 0). */
    private static final float R_LEG_CRUISE = -0.45F, L_LEG_CRUISE = 0.30F;
    private static final float R_LEG_BOOST = -0.62F, L_LEG_BOOST = 0.45F;
    private static final float R_LEG_AIR = -0.55F, L_LEG_AIR = 0.80F;

    /** Частота цикла толчка, циклов в тик (~0.55 c на толчок). */
    private static final float PUSH_RATE = 0.09F;

    private static float partial;

    private ScooterRiderAnimator() { }

    private static boolean onScooter(LivingEntity e) {
        return e instanceof Player && e.getVehicle() instanceof CyberScooterEntity;
    }

    @SubscribeEvent
    public static void pre(RenderLivingEvent.Pre<?, ?> event) {
        if (!onScooter(event.getEntity())) return;
        if (!(event.getRenderer().getModel() instanceof HumanoidModel<?> model)) return;
        partial = event.getPartialTick();
        model.crouching = true;
        model.rightArmPose = ScooterArmPose.RIDER_POSE;
        model.leftArmPose = ScooterArmPose.RIDER_POSE;
    }

    @SubscribeEvent
    public static void post(RenderLivingEvent.Post<?, ?> event) {
        if (!onScooter(event.getEntity())) return;
        if (!(event.getRenderer().getModel() instanceof HumanoidModel<?> model)) return;
        model.body.zRot = 0.0F;
        model.head.zRot = 0.0F;
        model.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
    }

    /** Вызывается из HumanoidModel.setupAnim (через ArmPose-трансформер) для каждой руки. */
    public static void apply(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        if (!(entity.getVehicle() instanceof CyberScooterEntity scooter)) return;

        float pt = partial;
        float t = entity.tickCount + pt;
        float boost = scooter.getBoostAmount(pt);
        float air = scooter.getAirAmount(pt);
        float speed = scooter.getSmoothSpeed();
        float steer = scooter.getSteer(pt);                 // -1..1, >0 вправо
        float steerRad = ScooterAnim.steerAngle(scooter, pt);

        // --- веса состояний -------------------------------------------------------------------
        float ground = 1.0F - air;
        float push = ScooterAnim.smoothstep(0.02F, 0.10F, speed)
            * (1.0F - ScooterAnim.smoothstep(0.35F, 0.65F, speed)) * (1.0F - boost) * ground;
        float rumble = Mth.sin(t * 1.9F) * 0.02F * Math.min(1.0F, speed * 2.0F);
        float breathe = Mth.sin(t * 0.11F) * 0.015F;

        // --- ноги -----------------------------------------------------------------------------
        float rLeg = Mth.lerp(boost, R_LEG_CRUISE, R_LEG_BOOST);
        float lLeg = Mth.lerp(boost, L_LEG_CRUISE, L_LEG_BOOST);
        rLeg = Mth.lerp(air, rLeg, R_LEG_AIR);
        lLeg = Mth.lerp(air, lLeg, L_LEG_AIR);

        // толчок: левая нога уходит назад и возвращается, опорная правая подседает
        float cycle = (t * PUSH_RATE) % 1.0F;
        float kick = 0.5F - 0.5F * Mth.cos(cycle * Mth.TWO_PI);          // 0..1..0
        lLeg += push * 0.65F * kick;
        rLeg -= push * 0.10F * kick;

        model.rightLeg.xRot = rLeg + rumble + breathe;
        model.leftLeg.xRot = lLeg - rumble + breathe * 0.5F + air * Mth.sin(t * 0.45F) * 0.06F;
        model.rightLeg.yRot = 0.15F;                                       // носки чуть наружу
        model.leftLeg.yRot = -0.25F - push * 0.1F * kick;
        model.rightLeg.zRot = 0.03F;
        model.leftLeg.zRot = -0.03F - push * 0.10F * kick;

        // --- корпус и голова ------------------------------------------------------------------
        float lean = -steer * 0.18F + air * Mth.sin(t * 0.5F) * 0.03F;   // вправо = отрицательный zRot
        model.body.zRot = lean;
        model.head.zRot = -lean * 0.8F;                                   // голова держит горизонт
        model.head.yRot = Mth.clamp(model.head.yRot, -1.05F, 1.05F);

        // --- руки на грипсах ------------------------------------------------------------------
        float sinkPx = Mth.lerp(boost, CyberScooterEntity.RIDER_SINK, CyberScooterEntity.RIDER_SINK_BOOST) * 16.0F;
        float drop = ScooterAnim.SHOULDER_ABOVE_DECK_PX - sinkPx - ScooterAnim.GRIP_ABOVE_DECK_PX - air * 0.8F;
        float turn = ScooterAnim.GRIP_HALF_SPAN_PX * Mth.sin(steerRad);
        boolean right = arm == HumanoidArm.RIGHT;
        // при повороте вправо правый грипс уезжает к гонщику, левый — вперёд
        float forward = ScooterAnim.GRIP_FORWARD_PX - boost * 0.5F + (right ? -turn : turn);
        float reach = (float) Math.atan2(forward, drop);
        if (right) {
            model.rightArm.xRot = -reach - VANILLA_CROUCH_ARM_BIAS;
            model.rightArm.yRot = -0.04F - steerRad * 0.25F;
            model.rightArm.zRot = 0.06F;
        } else {
            model.leftArm.xRot = -reach - VANILLA_CROUCH_ARM_BIAS;
            model.leftArm.yRot = 0.04F - steerRad * 0.25F;
            model.leftArm.zRot = -0.06F;
        }
    }
}
