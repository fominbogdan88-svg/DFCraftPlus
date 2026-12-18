package ru.dfcraft.client;

import net.minecraft.util.Mth;
import ru.dfcraft.CyberScooterEntity;

/** Общие константы геометрии самоката и мелкие помощники для модели и позы гонщика. */
public final class ScooterAnim {
    private ScooterAnim() { }

    /** Максимальный угол поворота руля (рад) при steer = ±1. */
    public static final float MAX_STEER = 0.5F;

    /** Высота хвата над декой в px: центр T-bar'а 17.7 px над землёй минус верх деки 5 px. */
    public static final float GRIP_ABOVE_DECK_PX = 12.7F;
    /** Плечи гонщика над деком (px) в ванильной «присевшей» позе (arms.y = 5.2 от 24 px роста). */
    public static final float SHOULDER_ABOVE_DECK_PX = 18.8F;
    /** Расстояние от плеч до хвата по горизонтали (px): плечи на z=+1.9, руль на z≈-5.4. */
    public static final float GRIP_FORWARD_PX = 7.3F;
    /** Расстояние от оси руля до центра грипса по ширине (px). */
    public static final float GRIP_HALF_SPAN_PX = 6.5F;

    /** Угол поворота руля, рад (>0 — вправо). partial — долька тика. */
    public static float steerAngle(CyberScooterEntity scooter, float partial) {
        return Mth.clamp(scooter.getSteer(partial), -1.0F, 1.0F) * MAX_STEER;
    }

    public static float smoothstep(float edge0, float edge1, float x) {
        float t = Mth.clamp((x - edge0) / (edge1 - edge0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }
}
