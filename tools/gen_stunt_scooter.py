#!/usr/bin/env python3
"""Генератор трюкового самоката «PRO 2025» (хромированный T-bar, чёрные грипсы, полированная дека).

Из одного списка деталей (PARTS) строит:
  * forge-mod/.../textures/entity/stunt_scooter.png  — текстура сущности (128x128)
  * forge-mod/.../textures/item/stunt_scooter_3d.png — та же текстура для 3D-модели предмета
  * forge-mod/.../models/item/cyber_scooter.json     — 3D-модель предмета
  * forge-mod/.../java/ru/dfcraft/client/StuntScooterModel.java — модель сущности

Запуск:  python3 tools/gen_stunt_scooter.py     (нужен Pillow)

Пространство модели: y = 24 — земля, перед самоката — отрицательный z (как у ванильных мобов).
Руль крутится вокруг наклонной оси (группа tilt -> steer), колёса вращаются вокруг оси X.
"""
import json
import math
import os

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "forge-mod", "src", "main")
TEX_W = TEX_H = 128

# --- детали ------------------------------------------------------------------------------------
# group: root | rear_wheel | steer | front_wheel (координаты — внутри группы)
# pos = (x, y, z) — минимальный угол бокса, size = (w, h, d) — целые, чтобы текстура не «плыла».
FRONT_AXLE = (0.0, 21.0, -8.5)   # ось переднего колеса / точка вращения вилки
REAR_AXLE = (0.0, 21.0, 13.5)    # ось заднего колеса
TILT = -0.21                     # наклон руля назад (рад)

PARTS = [
    # дека: сверху шкурка, по бокам хром, снизу граффити
    dict(name="deck", group="root", pos=(-3, 19, -5), size=(6, 2, 16), mat="deck"),
    # заднее крыло-тормоз и два пера задней вилки
    dict(name="fender", group="root", pos=(-2, 17, 11), size=(4, 1, 6), mat="chrome"),
    dict(name="rear_plate_l", group="root", pos=(1, 18, 10), size=(1, 5, 7), mat="chrome"),
    dict(name="rear_plate_r", group="root", pos=(-2, 18, 10), size=(1, 5, 7), mat="chrome"),
    dict(name="rear_axle", group="root", pos=(-3, 20, 13), size=(6, 2, 1), mat="chrome"),
    # передняя часть: вилка -> крона -> рулевая -> вынос -> T-руль
    dict(name="fork_l", group="steer", pos=(1, -5, -1), size=(1, 6, 2), mat="chrome"),
    dict(name="fork_r", group="steer", pos=(-2, -5, -1), size=(1, 6, 2), mat="chrome"),
    dict(name="crown", group="steer", pos=(-2, -7, -1.5), size=(4, 2, 3), mat="chrome"),
    dict(name="head_tube", group="steer", pos=(-1.5, -10, -1.5), size=(3, 3, 3), mat="chrome_ring"),
    dict(name="stem", group="steer", pos=(-1, -14, -1), size=(2, 4, 2), mat="stem"),
    dict(name="clamp", group="steer", pos=(-1.5, -13, -1.5), size=(3, 1, 3), mat="chrome_ring"),
    dict(name="bar", group="steer", pos=(-5, -16, -1), size=(10, 2, 2), mat="bar"),
    dict(name="grip_l", group="steer", pos=(5, -16, -1), size=(3, 2, 2), mat="grip"),
    dict(name="grip_r", group="steer", pos=(-8, -16, -1), size=(3, 2, 2), mat="grip"),
    # переднее колесо (две пересекающиеся коробки = «восьмиугольник» + ступица)
    dict(name="fw_a", group="front_wheel", pos=(-1, -3, -2), size=(2, 6, 4), mat="wheel"),
    dict(name="fw_b", group="front_wheel", pos=(-1, -2, -3), size=(2, 4, 6), mat="wheel"),
    dict(name="fw_hub", group="front_wheel", pos=(-1.5, -1, -1), size=(3, 2, 2), mat="hub"),
    # заднее колесо
    dict(name="rw_a", group="rear_wheel", pos=(-1, -3, -2), size=(2, 6, 4), mat="wheel"),
    dict(name="rw_b", group="rear_wheel", pos=(-1, -2, -3), size=(2, 4, 6), mat="wheel"),
    dict(name="rw_hub", group="rear_wheel", pos=(-1.5, -1, -1), size=(3, 2, 2), mat="hub"),
]


# --- раскладка UV ------------------------------------------------------------------------------
def pack(parts):
    """Полочная упаковка. Остров бокса = (2d + 2w) x (d + h)."""
    items = sorted(parts, key=lambda p: -(p["size"][2] + p["size"][1]))
    x = y = shelf = 0
    for p in items:
        w, h, d = p["size"]
        iw, ih = int(2 * d + 2 * w), int(d + h)
        if x + iw > TEX_W:
            x, y, shelf = 0, y + shelf, 0
        p["uv"] = (x, y)
        x += iw
        shelf = max(shelf, ih)
    assert y + shelf <= TEX_H, "текстура переполнена"


pack(PARTS)


# --- цвета / материалы -------------------------------------------------------------------------
def clamp(v):
    return max(0, min(255, int(v)))


def noise(x, y, seed=0, amp=6):
    n = (x * 73856093) ^ (y * 19349663) ^ (seed * 83492791)
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return (((n >> 8) & 255) / 255.0 - 0.5) * 2 * amp


def rgb(v, tint=(0, 1, 2)):
    return (clamp(v + tint[0]), clamp(v + tint[1]), clamp(v + tint[2]), 255)


def chrome_px(face, i, j, w, h, base=196):
    """Полированный алюминий: вертикальные блики по ширине + мелкая шлифовка."""
    if face in ("u", "d"):
        v = base + 14 - 20 * abs(i / max(1, w - 1) - 0.5)
        return rgb(v + noise(i, j, 1, 5), (0, 2, 4))
    t = i / max(1, w - 1) if w > 1 else 0.5
    band = math.cos(math.pi * (t - 0.5))          # 0 по краям, 1 по центру
    v = base - 46 + 70 * band ** 1.5
    if band > 0.92:
        v += 18                                    # узкий блик
    return rgb(v + noise(i, 0, 2, 7) + noise(i, j, 3, 2), (0, 2, 4))


def grip_px(face, i, j, w, h):
    """Резиновый грипс: рёбра через пиксель."""
    v = 18 if (i + j) % 2 == 0 else 28
    return (v, v, v + 2, 255)


def wheel_px(face, i, j, w, h):
    """Чёрное PU-колесо с серебристым алюминиевым сердечником на боковых гранях."""
    if face in ("e", "w"):
        cx, cy = (w - 1) / 2.0, (h - 1) / 2.0
        r = math.hypot(i - cx, j - cy)
        if r < 0.9:
            return rgb(70)                         # болт
        if r < 1.7:
            return rgb(205 - 15 * (i > cx) + noise(i, j, 4, 6), (0, 2, 4))
        if r < 2.3:
            return rgb(120)                        # кромка сердечника
        return rgb(30 + noise(i, j, 5, 4))
    return rgb(26 + noise(i, j, 6, 5) + (6 if i % 2 else 0))


def hub_px(face, i, j, w, h):
    return chrome_px(face, i, j, w, h, 170)


def stem_px(face, i, j, w, h):
    c = chrome_px(face, i, j, w, h)
    if face in ("n", "s", "e", "w") and j == 1:    # тонкая гравировка-полоска
        return (c[0] // 3, c[1] // 3, c[2] // 3, 255)
    return c


def bar_px(face, i, j, w, h):
    return chrome_px(face, i, j, w, h, 200)


def ring_px(face, i, j, w, h):
    c = chrome_px(face, i, j, w, h, 178)
    if face in ("n", "s", "e", "w") and j == h - 1:
        return (c[0] // 2, c[1] // 2, c[2] // 2, 255)
    return c


def deck_px(face, i, j, w, h):
    if face == "u":
        # шкурка: чёрная, зерно + серебристые бортики
        if i == 0 or i == w - 1:
            return chrome_px("u", i, j, w, h, 170)
        g = 20 + noise(i, j, 7, 9) + (8 if (i + j) % 7 == 0 else 0)
        if j in (0, h - 1):
            g += 14
        return rgb(g, (0, 0, 2))
    if face == "d":
        # шлифованная сталь + чёрно-белое граффити (как на референсе)
        s = math.sin(i * 1.15 + math.sin(j * 0.55) * 2.2) + math.sin(j * 0.62 + i * 0.9) \
            + 0.7 * math.sin(i * 2.3 - j * 0.35)
        base = chrome_px("u", i, j, w, h, 188)
        if s > 1.25:
            return rgb(14 + noise(i, j, 8, 5))
        if s < -1.55:
            return rgb(238)
        if abs(s - 1.0) < 0.12:
            return rgb(70)
        return base
    return chrome_px(face, i, j, w, h, 190)


MATS = {
    "chrome": chrome_px, "chrome_ring": ring_px, "stem": stem_px, "bar": bar_px, "grip": grip_px,
    "wheel": wheel_px, "hub": hub_px, "deck": deck_px,
}


def regions(p):
    """Регионы граней по стандартной раскладке Minecraft: (x, y, ширина, высота)."""
    w, h, d = p["size"]
    u, v = p["uv"]
    return {
        "w": (u, v + d, d, h),
        "n": (u + d, v + d, w, h),
        "e": (u + d + w, v + d, d, h),
        "s": (u + 2 * d + w, v + d, w, h),
        "u": (u + d, v, w, d),
        "d": (u + d + w, v, w, d),
    }


def build_texture():
    img = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))
    px = img.load()
    for p in PARTS:
        paint = MATS[p["mat"]]
        for face, (ox, oy, rw, rh) in regions(p).items():
            for j in range(rh):
                for i in range(rw):
                    px[ox + i, oy + j] = paint(face, i, j, rw, rh)
    return img


# --- Java -------------------------------------------------------------------------------------
def f(v):
    s = ("%.2f" % v).rstrip("0").rstrip(".")
    return s + "F"


def java_boxes(group):
    lines = []
    for p in PARTS:
        if p["group"] != group:
            continue
        x, y, z = p["pos"]
        w, h, d = p["size"]
        lines.append("            .texOffs(%d, %d).addBox(%s, %s, %s, %s, %s, %s)" % (
            p["uv"][0], p["uv"][1], f(x), f(y), f(z), f(w), f(h), f(d)))
    # комментарии с именами деталей — отдельным блоком, чтобы не ломать цепочку вызовов
    return "\n".join(lines)


JAVA = '''package ru.dfcraft.client;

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
@@ROOT@@,
            PartPose.ZERO);

        root.addOrReplaceChild("rear_wheel", CubeListBuilder.create()
@@REAR@@,
            PartPose.offset(@@RAX@@, @@RAY@@, @@RAZ@@));

        // Наклон руля назад — отдельная группа, чтобы поворот (steer) шёл вокруг НАКЛОННОЙ оси.
        PartDefinition tilt = root.addOrReplaceChild("tilt", CubeListBuilder.create(),
            PartPose.offsetAndRotation(@@FAX@@, @@FAY@@, @@FAZ@@, @@TILT@@, 0.0F, 0.0F));
        PartDefinition steer = tilt.addOrReplaceChild("steer", CubeListBuilder.create()
@@STEER@@,
            PartPose.ZERO);
        steer.addOrReplaceChild("front_wheel", CubeListBuilder.create()
@@FRONT@@,
            PartPose.ZERO);

        return LayerDefinition.create(mesh, @@TW@@, @@TH@@);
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
'''


def build_java():
    src = JAVA
    rep = {
        "@@ROOT@@": java_boxes("root"),
        "@@REAR@@": java_boxes("rear_wheel"),
        "@@STEER@@": java_boxes("steer"),
        "@@FRONT@@": java_boxes("front_wheel"),
        "@@RAX@@": f(REAR_AXLE[0]), "@@RAY@@": f(REAR_AXLE[1]), "@@RAZ@@": f(REAR_AXLE[2]),
        "@@FAX@@": f(FRONT_AXLE[0]), "@@FAY@@": f(FRONT_AXLE[1]), "@@FAZ@@": f(FRONT_AXLE[2]),
        "@@TILT@@": f(TILT), "@@TW@@": str(TEX_W), "@@TH@@": str(TEX_H),
    }
    for k, v in rep.items():
        src = src.replace(k, v)
    return src


# --- 3D-модель предмета -----------------------------------------------------------------------
def item_json():
    """Предмет без наклона руля (в блок-моделях угол поворота элемента кратен 22.5°)."""
    s = 0.56
    cz = 2.0  # центр самоката по z

    def tx(x): return 8 + x * s
    def ty(y): return 1.0 + (24 - y) * s
    def tz(z): return 8 + (z - cz) * s

    elements = []
    for p in PARTS:
        gx, gy, gz = {"root": (0, 0, 0), "rear_wheel": REAR_AXLE, "steer": FRONT_AXLE,
                      "front_wheel": FRONT_AXLE}[p["group"]]
        x0, y0, z0 = gx + p["pos"][0], gy + p["pos"][1], gz + p["pos"][2]
        w, h, d = p["size"]
        x1, y1, z1 = x0 + w, y0 + h, z0 + d
        faces = {}
        k = 16.0 / TEX_W
        regs = regions(p)
        for face, key in (("west", "w"), ("north", "n"), ("east", "e"), ("south", "s"),
                          ("up", "u"), ("down", "d")):
            ox, oy, rw, rh = regs[key]
            faces[face] = {"uv": [round(ox * k, 4), round(oy * k, 4),
                                  round((ox + rw) * k, 4), round((oy + rh) * k, 4)], "texture": "#0"}
        elements.append({
            "name": p["name"],
            "from": [round(tx(x0), 3), round(ty(y1), 3), round(tz(z0), 3)],
            "to": [round(tx(x1), 3), round(ty(y0), 3), round(tz(z1), 3)],
            "faces": faces,
        })
    return {
        "credit": "PRO 2025 stunt scooter (tools/gen_stunt_scooter.py)",
        "textures": {"0": "dfcraft:item/stunt_scooter_3d", "particle": "dfcraft:item/stunt_scooter_3d"},
        "elements": elements,
        "display": {
            "thirdperson_righthand": {"rotation": [0, -35, 0], "translation": [0, 1.5, 0], "scale": [0.55, 0.55, 0.55]},
            "firstperson_righthand": {"rotation": [0, -35, 0], "translation": [1, 1.5, 0], "scale": [0.62, 0.62, 0.62]},
            "gui": {"rotation": [12, -35, 0], "translation": [0, 0.6, 0], "scale": [0.95, 0.95, 0.95]},
            "ground": {"translation": [0, 2, 0], "scale": [0.6, 0.6, 0.6]},
        },
    }


def main():
    res = os.path.join(ROOT, "resources", "assets", "dfcraft")
    img = build_texture()
    os.makedirs(os.path.join(res, "textures", "entity"), exist_ok=True)
    img.save(os.path.join(res, "textures", "entity", "stunt_scooter.png"))
    img.save(os.path.join(res, "textures", "item", "stunt_scooter_3d.png"))
    with open(os.path.join(res, "models", "item", "cyber_scooter.json"), "w", encoding="utf-8") as fh:
        json.dump(item_json(), fh, indent=2)
        fh.write("\n")
    java = os.path.join(ROOT, "java", "ru", "dfcraft", "client", "StuntScooterModel.java")
    with open(java, "w", encoding="utf-8") as fh:
        fh.write(build_java())
    img.resize((TEX_W * 6, TEX_H * 6), Image.NEAREST).save("/tmp/stunt_scooter_preview.png")
    print("ok", len(PARTS), "parts")


if __name__ == "__main__":
    main()
