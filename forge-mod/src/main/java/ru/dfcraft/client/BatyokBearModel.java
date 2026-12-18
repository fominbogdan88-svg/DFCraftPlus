package ru.dfcraft.client;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import ru.dfcraft.DFcraft;
import ru.dfcraft.NazarEntity;

/**
 * «Батёк» — кибер-медведь в адидасе: сутулый зверь с длинными лапами в бронебраслетах,
 * жилеткой-«адидас», золотой цепью, красными кибер-глазами и двумя миномётами на спине.
 * Геометрия и UV — в {@link BatyokBearLayout} (генерируется tools/gen_batyok_bear.py).
 *
 * <p>Анимация собирается из слоёв: поза покоя/ходьбы → поза подготовки спец-атаки
 * ({@link NazarEntity#telegraphMode()}) → разовая атака ({@link NazarEntity#animId()}).
 * Все углы — в радианах, как в ванильных моделях: положительный xRot наклоняет вперёд/назад-вниз
 * (для висящей конечности — назад), отрицательный — поднимает вперёд.
 * Веб-превью с той же математикой лежит рядом с патчем (src/lib/bearAnim.ts).
 */
public final class BatyokBearModel extends HierarchicalModel<NazarEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
        ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "batyok_bear"), "main");

    private static final int TORSO = 0, HEAD = 1, JAW = 2, EAR_R = 3, EAR_L = 4, EYE_R = 5, EYE_L = 6, ANT = 7,
        ARM_R = 8, ARM_L = 9, FORE_R = 10, FORE_L = 11, FIST_R = 12, FIST_L = 13, LEG_R = 14, LEG_L = 15,
        MORT_R = 16, MORT_L = 17, FIN1 = 18, FIN2 = 19, FIN3 = 20, TAIL = 21, COUNT = 22;

    private static final float DEG = (float) (Math.PI / 180.0);
    private static final float REST_LEAN = 0.38F;

    /** Смещение / поворот / масштаб одной части на текущий кадр. */
    private static final class Pose {
        float dx, dy, dz, rx, ry, rz, sx = 1F, sy = 1F, sz = 1F;
    }

    private final ModelPart root;
    private final ModelPart[] parts = new ModelPart[COUNT];
    private final Pose[] pose = new Pose[COUNT];

    public BatyokBearModel(ModelPart root) {
        this.root = root;
        ModelPart torso = root.getChild("torso");
        ModelPart head = torso.getChild("head");
        ModelPart armR = torso.getChild("arm_r");
        ModelPart armL = torso.getChild("arm_l");
        ModelPart foreR = armR.getChild("forearm_r");
        ModelPart foreL = armL.getChild("forearm_l");
        parts[TORSO] = torso;
        parts[HEAD] = head;
        parts[JAW] = head.getChild("jaw");
        parts[EAR_R] = head.getChild("ear_r");
        parts[EAR_L] = head.getChild("ear_l");
        parts[EYE_R] = head.getChild("eye_r");
        parts[EYE_L] = head.getChild("eye_l");
        parts[ANT] = head.getChild("antenna");
        parts[ARM_R] = armR;
        parts[ARM_L] = armL;
        parts[FORE_R] = foreR;
        parts[FORE_L] = foreL;
        parts[FIST_R] = foreR.getChild("fist_r");
        parts[FIST_L] = foreL.getChild("fist_l");
        parts[LEG_R] = root.getChild("leg_r");
        parts[LEG_L] = root.getChild("leg_l");
        parts[MORT_R] = torso.getChild("mortar_r");
        parts[MORT_L] = torso.getChild("mortar_l");
        parts[FIN1] = torso.getChild("fin_1");
        parts[FIN2] = torso.getChild("fin_2");
        parts[FIN3] = torso.getChild("fin_3");
        parts[TAIL] = torso.getChild("tail");
        for (int i = 0; i < COUNT; i++) pose[i] = new Pose();
    }

    public static LayerDefinition createBodyLayer() {
        return BatyokBearLayout.createBodyLayer();
    }

    @Override
    /** Торс: к нему крепится позвоночный Сандевистан (см. SandevistanBackLayer). */
    public ModelPart torso() {
        return parts[TORSO];
    }

    public ModelPart root() {
        return root;
    }

    // ------------------------------------------------------------------ вспомогательные функции

    private static float clamp01(float v) { return v < 0F ? 0F : Math.min(v, 1F); }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    private static float sm(float a, float b, float x) {
        float t = clamp01((x - a) / (b - a));
        return t * t * (3F - 2F * t);
    }

    private static float bump(float x, float a, float b) {
        return Mth.sin(clamp01((x - a) / (b - a)) * (float) Math.PI);
    }

    /** Присед: торс и бёдра опускаются, голени «сжимаются». */
    private void crouch(float c) {
        pose[TORSO].dy += 3.2F * c;
        pose[LEG_R].dy += 3.2F * c;
        pose[LEG_L].dy += 3.2F * c;
        pose[LEG_R].sy = pose[LEG_L].sy = 1F - 0.23F * c;
    }

    private void eyeScale(float sx, float sy) {
        pose[EYE_R].sx = pose[EYE_L].sx = sx;
        pose[EYE_R].sy = pose[EYE_L].sy = sy;
    }

    private void finsSy(float s) {
        pose[FIN1].sy = pose[FIN2].sy = pose[FIN3].sy = Math.max(pose[FIN1].sy, s);
    }

    // ------------------------------------------------------------------ анимация

    @Override
    public void setupAnim(NazarEntity e, float limbSwing, float limbSwingAmount,
                          float age, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        for (Pose p : pose) {
            p.dx = p.dy = p.dz = p.rx = p.ry = p.rz = 0F;
            p.sx = p.sy = p.sz = 1F;
        }
        Pose t = pose[TORSO], h = pose[HEAD], j = pose[JAW];
        Pose ar = pose[ARM_R], al = pose[ARM_L], fr = pose[FORE_R], fl = pose[FORE_L];
        Pose lr = pose[LEG_R], ll = pose[LEG_L], mr = pose[MORT_R], ml = pose[MORT_L];

        int phase = e.phase();
        float oc = phase >= 3 ? 1F : phase == 2 ? 0.6F : 0F;
        boolean aggr = e.isAggressive();
        float w = clamp01(limbSwingAmount);
        float walk = limbSwing * 0.55F;
        float cw = Mth.cos(walk), sw = Mth.sin(walk);
        float br = Mth.sin(age * (0.09F + oc * 0.07F));

        // ---- покой / ходьба -------------------------------------------------------------
        t.rx = REST_LEAN + br * 0.025F + (aggr ? 0.12F : 0F) + 0.10F * w;
        t.dy = -Math.abs(cw) * 1.1F * w;
        t.ry = sw * 0.10F * w;
        t.rz = cw * 0.05F * w;

        lr.rx = cw * 0.9F * w;
        ll.rx = -cw * 0.9F * w;
        lr.rz = 0.04F;
        ll.rz = -0.04F;

        ar.rx = -0.30F - cw * 0.7F * w - (aggr ? 0.30F : 0F);
        al.rx = -0.30F + cw * 0.7F * w - (aggr ? 0.30F : 0F);
        ar.rz = 0.14F + br * 0.02F;
        al.rz = -0.14F - br * 0.02F;
        fr.rx = fl.rx = -0.22F - (aggr ? 0.35F : 0F);

        j.rx = 0.06F + (aggr ? 0.10F + 0.05F * Mth.sin(age * 0.35F) : 0F);
        pose[EAR_R].rz = -0.12F + Mth.sin(age * 0.31F) * 0.04F;
        pose[EAR_L].rz = 0.12F - Mth.sin(age * 0.31F + 1F) * 0.04F;

        mr.rx = ml.rx = -0.8F;
        mr.rz = -0.15F;
        ml.rz = 0.15F;

        Pose[] fins = {pose[FIN1], pose[FIN2], pose[FIN3]};
        for (int i = 0; i < 3; i++) {
            fins[i].rz = Mth.sin(age * 0.15F + i * 1.3F) * 0.05F * (1F + oc * 2F);
            fins[i].sy = 1F + oc * 0.3F * (Mth.sin(age * 0.4F + i) * 0.5F + 0.5F);
        }
        float pulse = 1F + oc * 0.12F * Mth.sin(age * 0.5F);
        eyeScale(pulse, pulse);
        pose[ANT].rz = Mth.sin(age * 0.3F) * 0.12F;
        pose[ANT].ry = age * 0.05F;
        pose[TAIL].ry = Mth.sin(age * 0.2F) * 0.4F;
        pose[TAIL].rx = -0.4F;
        pose[FIST_R].rx = pose[FIST_L].rx = 0.55F;

        int sand = e.sandMode();
        if (sand == 2) {
            t.rz += Mth.sin(age * 3.7F) * 0.035F;
            h.ry += Mth.sin(age * 4.3F) * 0.05F;
            ar.rz += Mth.sin(age * 5.1F) * 0.04F;
            al.rz += Mth.sin(age * 4.9F) * 0.04F;
        } else if (sand == 1) {
            t.rz += Mth.sin(age * 2.1F) * 0.015F;
        }

        // ---- подготовка спец-атак (TELEGRAPH) ------------------------------------------
        int tg = e.telegraphMode();
        if (tg != 0) {
            float tAge = Math.max(0F, e.telegraphAge(age));
            float tb = sm(0F, 5F, tAge);
            switch (tg) {
                case 1 -> { // ЛАЗЕР: встаёт на дыбы, лапы в стороны, глаза разгораются
                    t.rx = lerp(t.rx, -0.30F, tb);
                    ar.rz = lerp(ar.rz, 0.85F, tb);
                    al.rz = lerp(al.rz, -0.85F, tb);
                    ar.rx = lerp(ar.rx, -0.35F, tb);
                    al.rx = lerp(al.rx, -0.35F, tb);
                    fr.rx = lerp(fr.rx, -0.10F, tb);
                    fl.rx = lerp(fl.rx, -0.10F, tb);
                    h.rx += 0.55F * tb;
                    j.rx = lerp(j.rx, 0.5F, tb) + 0.05F * Mth.sin(age * 1.2F) * tb;
                    float g = 1F + 0.9F * clamp01(tAge / 25F);
                    eyeScale(g, g);
                    pose[EYE_R].dz = pose[EYE_L].dz = -0.4F * tb;
                    t.rz += Mth.sin(age * 2.5F) * 0.025F * tb;
                    finsSy(1F + 0.6F * tb);
                    lr.rx = lerp(lr.rx, -0.10F, tb);
                    ll.rx = lerp(ll.rx, 0.10F, tb);
                }
                case 2 -> { // УДАРНАЯ ВОЛНА: прыжок, обе лапы над головой, рёв
                    t.rx = lerp(t.rx, -0.15F, tb);
                    ar.rx = lerp(ar.rx, -2.9F + Mth.sin(age * 0.8F) * 0.06F, tb);
                    al.rx = lerp(al.rx, -2.9F + Mth.sin(age * 0.8F + 1F) * 0.06F, tb);
                    ar.rz = lerp(ar.rz, 0.25F, tb);
                    al.rz = lerp(al.rz, -0.25F, tb);
                    fr.rx = lerp(fr.rx, -0.5F, tb);
                    fl.rx = lerp(fl.rx, -0.5F, tb);
                    h.rx += -0.5F * tb;
                    j.rx = lerp(j.rx, 0.75F, tb);
                    lr.rx = lerp(lr.rx, -0.4F, tb);
                    ll.rx = lerp(ll.rx, 0.2F, tb);
                    t.rz += Mth.sin(age * 3F) * 0.03F * clamp01(tAge / 24F);
                    finsSy(1F + 0.5F * tb);
                }
                case 3 -> { // ТЕНЕВОЙ РЫВОК: сжимается в пружину, глаза-щёлки, уши прижаты
                    crouch(tb);
                    t.rx = lerp(t.rx, 0.85F, tb);
                    ar.rx = lerp(ar.rx, 0.6F, tb);
                    al.rx = lerp(al.rx, 0.6F, tb);
                    ar.rz = lerp(ar.rz, 0.4F, tb);
                    al.rz = lerp(al.rz, -0.4F, tb);
                    j.rx = lerp(j.rx, 0.3F, tb);
                    eyeScale(1F + 0.3F * tb, 1F - 0.5F * tb);
                    pose[EAR_R].rz = lerp(pose[EAR_R].rz, 0.7F, tb);
                    pose[EAR_L].rz = lerp(pose[EAR_L].rz, -0.7F, tb);
                    t.rz += Mth.sin(age * 3.1F) * 0.03F * tb;
                    pose[TAIL].rx = lerp(pose[TAIL].rx, -1.0F, tb);
                }
                case 4 -> { // МИНОМЁТ: встаёт во весь рост и колотит себя в грудь, миномёты поднимаются
                    float d = Mth.sin(age * 0.95F);
                    t.rx = lerp(t.rx, -0.08F, tb);
                    ar.rx = lerp(ar.rx, -0.8F - 0.3F * Math.max(0F, d), tb);
                    al.rx = lerp(al.rx, -0.8F - 0.3F * Math.max(0F, -d), tb);
                    ar.rz = lerp(ar.rz, -0.25F, tb);
                    al.rz = lerp(al.rz, 0.25F, tb);
                    fr.rx = lerp(fr.rx, -1.2F, tb);
                    fl.rx = lerp(fl.rx, -1.2F, tb);
                    h.rx += -0.55F * tb;
                    j.rx = lerp(j.rx, 0.8F, tb) + 0.15F * Mth.sin(age * 1.0F) * tb;
                    t.ry += d * 0.06F * tb;
                    mr.rx = lerp(mr.rx, -0.35F, tb);
                    ml.rx = lerp(ml.rx, -0.35F, tb);
                    mr.rz += Mth.sin(age * 1.7F) * 0.04F * tb;
                    ml.rz -= Mth.sin(age * 1.7F) * 0.04F * tb;
                    finsSy(1F + 0.5F * tb);
                }
                default -> { }
            }
        }

        // ---- разовые атаки (entity events) -----------------------------------------------
        int aid = e.animId();
        float at = e.animProgress(age);
        if (aid != 0 && at < 1F) {
            float wnd = sm(0F, 0.22F, at) * (1F - sm(0.22F, 0.4F, at));
            float hit = sm(0.2F, 0.4F, at) * (1F - sm(0.55F, 1F, at));
            float kick = at < 0.15F ? at / 0.15F : Math.max(0F, 1F - (at - 0.15F) / 0.85F);
            switch (aid) {
                case NazarEntity.EVT_JAB -> { // правая лапа — быстрый рубящий выпад
                    t.ry += 0.45F * wnd - 0.5F * hit;
                    ar.rx += 1.3F * wnd - 1.9F * hit;
                    ar.rz += 0.8F * wnd - 0.5F * hit;
                    fr.rx += 0.6F * wnd + 0.2F * hit;
                    h.rx += 0.25F * hit - 0.1F * wnd;
                    j.rx += 0.5F * hit;
                    t.rx += 0.18F * hit;
                    ll.rx -= 0.4F * hit;
                    lr.rx += 0.3F * hit;
                }
                case NazarEntity.EVT_HOOK -> { // левая лапа — размашистый боковой хук
                    float a = Math.max(wnd, hit);
                    t.ry += -0.5F * wnd + 0.6F * hit;
                    al.rx = lerp(al.rx, -1.5F, a);
                    al.ry += -1.1F * wnd + 0.9F * hit;
                    al.rz = lerp(al.rz, 0F, a);
                    fl.rx = lerp(fl.rx, -0.05F, a);
                    h.rx += 0.1F * hit;
                    j.rx += 0.4F * hit;
                    t.rx += 0.1F * hit;
                }
                case NazarEntity.EVT_SMASH -> { // обе лапы вверх и вниз в землю (урон — на 7-м тике)
                    float up = sm(0F, 0.3F, at) * (1F - sm(0.33F, 0.42F, at));
                    float dn = sm(0.32F, 0.42F, at) * (1F - sm(0.6F, 1F, at));
                    ar.rx += -2.5F * up - 0.45F * dn;
                    al.rx += -2.5F * up - 0.45F * dn;
                    ar.rz += 0.25F * up;
                    al.rz -= 0.25F * up;
                    fr.rx += -0.3F * up;
                    fl.rx += -0.3F * up;
                    t.rx += -0.55F * up + 0.65F * dn;
                    h.rx += -0.6F * up + 0.35F * dn;
                    j.rx += 0.8F * up + 0.5F * dn;
                    crouch(0.5F * dn);
                    t.dy += 1.5F * dn;
                }
                case NazarEntity.EVT_VOLLEY -> { // плюётся огнём: голова назад, пасть настежь
                    h.rx += -0.55F * kick;
                    j.rx += 0.9F * kick;
                    t.rx += -0.2F * kick;
                    ar.rx += 0.5F * kick;
                    al.rx += 0.5F * kick;
                    eyeScale(pose[EYE_R].sx + 0.4F * kick, pose[EYE_R].sy + 0.4F * kick);
                }
                case NazarEntity.EVT_SLAM_LAND -> { // приземление ударной волны
                    float i = (1F - at) * (1F - at);
                    t.rx += 0.45F * i;
                    crouch(0.6F * i);
                    ar.rx -= 0.7F * i;
                    al.rx -= 0.7F * i;
                    ar.rz += 0.5F * i;
                    al.rz -= 0.5F * i;
                    h.rx += 0.2F * i;
                    j.rx += 0.6F * i;
                    t.rz += Mth.sin(age * 2.5F) * 0.04F * i;
                }
                case NazarEntity.EVT_DASH_STRIKE -> { // после телепорта — двойной кросс когтями
                    float r = bump(at, 0F, 0.5F), l = bump(at, 0.4F, 0.9F);
                    float m = Math.max(r, l);
                    ar.rx += -1.8F * r;
                    ar.rz += -0.6F * r;
                    al.rx += -1.8F * l;
                    al.rz += 0.6F * l;
                    t.ry += -0.5F * r + 0.5F * l;
                    t.rx += 0.45F * m;
                    h.rx += 0.3F * m;
                    j.rx += 0.6F * m;
                }
                case NazarEntity.EVT_MORTAR_FIRE -> { // залп из труб на спине
                    mr.rx += 0.35F * kick;
                    ml.rx += 0.35F * kick;
                    mr.dy += 2F * kick;
                    ml.dy += 2F * kick;
                    t.rx += -0.12F * kick;
                    h.rx += -0.2F * kick;
                    finsSy(1F + 0.5F * kick);
                    eyeScale(pose[EYE_R].sx + 0.3F * kick, pose[EYE_R].sy + 0.3F * kick);
                }
                case NazarEntity.EVT_LASER_FIRE -> { // выстрел лазером из глаз — отдача
                    h.rx += -0.35F * kick;
                    t.rx += -0.18F * kick;
                    eyeScale(pose[EYE_R].sx + 0.7F * kick, pose[EYE_R].sy + 0.7F * kick);
                    j.rx += 0.3F * kick;
                    ar.rz += 0.3F * kick;
                    al.rz -= 0.3F * kick;
                    h.ry += Mth.sin(age * 5F) * 0.03F * kick;
                }
                default -> { }
            }
        }

        // ---- голова смотрит на цель, несмотря на наклон корпуса --------------------------
        h.rx += headPitch * DEG - t.rx * 0.8F;
        h.ry += Mth.clamp(netHeadYaw, -70F, 70F) * DEG - t.ry * 0.5F;
        // кулак доворачивается вслед за локтем, чтобы когти не «ломались»
        pose[FIST_R].rx += -fr.rx * 0.25F;
        pose[FIST_L].rx += -fl.rx * 0.25F;

        for (int i = 0; i < COUNT; i++) {
            ModelPart mp = parts[i];
            Pose p = pose[i];
            mp.x += p.dx;
            mp.y += p.dy;
            mp.z += p.dz;
            mp.xRot = p.rx;
            mp.yRot = p.ry;
            mp.zRot = p.rz;
            mp.xScale = p.sx;
            mp.yScale = p.sy;
            mp.zScale = p.sz;
        }
    }
}
