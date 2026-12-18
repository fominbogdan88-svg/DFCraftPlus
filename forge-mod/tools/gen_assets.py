#!/usr/bin/env python3
"""
Генератор ассетов DFCraftPlus (Гелик с тонированными стёклами, серые «траки» Balenciaga Track) (нужен только Pillow:  pip install pillow).
Один источник правды: список кубов -> и текстура (PNG), и Java-код модели (UV совпадают автоматически).

Создаёт:
  textures/entity/gelik.png (256x320) + client/GelikModel.java — только с флагом --gelik:
      Гелик теперь делается в редакторе «DFcraft Gelik Studio» (1024x1024, 669 кубов),
      и этот скрипт перезапишет его старой версией, поэтому по умолчанию пропускается.
  textures/models/armor/cyber_sneakers_layer_1.png (64x64) + client/SneakerArmorModel.java
  textures/item/cyber_sneakers_3d.png + models/item/cyber_sneakers.json
  textures/entity/squirrel_man.png   (модель SquirrelManModel.java написана вручную под эти UV)
Запуск из папки forge-mod:  python tools/gen_assets.py
"""
import json, math, os, random
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
RES = os.path.join(ROOT, "src/main/resources/assets/dfcraft")
JAVA = os.path.join(ROOT, "src/main/java/ru/dfcraft/client")
random.seed(7)


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def shade(c, k):
    return tuple(max(0, min(255, int(c[i] * k))) for i in range(3)) + (c[3],)


def vgrad(img, x, y, w, h, c, top=1.12, bot=0.85):
    px = img.load()
    for j in range(h):
        k = top + (bot - top) * (j / max(1, h - 1))
        for i in range(w):
            px[x + i, y + j] = shade(c, k)


def hgrad(img, x, y, w, h, c0, c1):
    px = img.load()
    for i in range(w):
        t = i / max(1, w - 1)
        col = tuple(int(c0[n] + (c1[n] - c0[n]) * t) for n in range(4))
        for j in range(h):
            px[x + i, y + j] = col


def solid(c, top=1.08, bot=0.9):
    return lambda img, x, y, w, h: vgrad(img, x, y, w, h, c, top, bot)


def flat(c):
    return lambda img, x, y, w, h: ImageDraw.Draw(img).rectangle([x, y, x + w - 1, y + h - 1], fill=c)


def fur(c, spread=0.22):
    def f(img, x, y, w, h):
        px = img.load()
        for j in range(h):
            for i in range(w):
                px[x + i, y + j] = shade(c, 1 - spread / 2 + random.random() * spread)
    return f


def circle(rim, fill, bg=(0, 0, 0, 0), ring=1):
    """Круглая деталь: вне круга прозрачно (cutout) -> фара/колесо реально круглые."""
    def f(img, x, y, w, h):
        d = ImageDraw.Draw(img)
        d.rectangle([x, y, x + w - 1, y + h - 1], fill=bg)
        d.ellipse([x, y, x + w - 1, y + h - 1], fill=rim)
        d.ellipse([x + ring, y + ring, x + w - 1 - ring, y + h - 1 - ring], fill=fill)
    return f


GLYPHS = {"T": ["111", "010", "010", "010", "010"], "A": ["010", "101", "111", "101", "101"],
          "X": ["101", "101", "010", "101", "101"], "I": ["111", "010", "010", "010", "111"]}


def taxi_text(bg, fg):
    def f(img, x, y, w, h):
        d = ImageDraw.Draw(img)
        d.rectangle([x, y, x + w - 1, y + h - 1], fill=bg)
        cx, cy = x + (w - 15) // 2, y + (h - 5) // 2
        for n, ch in enumerate("TAXI"):
            for r, row in enumerate(GLYPHS[ch]):
                for q, bit in enumerate(row):
                    if bit == "1":
                        d.point((cx + n * 4 + q, cy + r), fill=fg)
    return f


def grille(frame, slat, dark):
    def f(img, x, y, w, h):
        d = ImageDraw.Draw(img)
        d.rectangle([x, y, x + w - 1, y + h - 1], fill=dark, outline=frame)
        for i in range(2, w - 2, 2):
            d.line([x + i, y + 1, x + i, y + h - 2], fill=slat)
        cx, cy = x + w // 2, y + h // 2
        d.ellipse([cx - 2, cy - 2, cx + 2, cy + 2], outline=frame, fill=dark)
        d.point((cx, cy), fill=frame)
    return f


def feather(c0, c1, edge, mirror=False):
    def f(img, x, y, w, h):
        a, b = (c1, c0) if mirror else (c0, c1)
        hgrad(img, x, y, w, h, a, b)
        tip = x if mirror else x + w - 1
        ImageDraw.Draw(img).line([tip, y, tip, y + h - 1], fill=edge)
    return f


def tyre_side(tire, rim, hub):
    def f(img, x, y, w, h):
        d = ImageDraw.Draw(img)
        d.rectangle([x, y, x + w - 1, y + h - 1], fill=tire)
        d.ellipse([x + 1, y + 1, x + w - 2, y + h - 2], fill=shade(tire, 1.35))
        d.ellipse([x + 2, y + 2, x + w - 3, y + h - 3], fill=rim)
        cx, cy = x + w // 2, y + h // 2
        for k in range(6):
            d.line([cx, cy, cx + (k - 2) * 2, y + 2], fill=shade(rim, .75))
        d.ellipse([cx - 1, cy - 1, cx + 1, cy + 1], fill=hub)
    return f


def paint_cube(img, u, v, w, h, d, faces):
    """Красит развёртку куба (формат Minecraft ModelPart.Cube) с началом в (u, v)."""
    regions = {
        "u": (u + d, v, w, d), "d": (u + d + w, v, w, d),
        "w": (u, v + d, d, h), "n": (u + d, v + d, w, h),
        "e": (u + d + w, v + d, d, h), "s": (u + 2 * d + w, v + d, w, h),
    }
    for key, (x, y, rw, rh) in regions.items():
        p = faces.get(key) or (faces.get("side") if key in "wnes" else None) or faces.get("all")
        (p or flat((255, 0, 255, 255)))(img, x, y, rw, rh)


class Sheet:
    def __init__(self, w, h):
        self.w, self.h = w, h
        self.img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
        self.x = self.y = self.row = 0
        self.pos = {}

    def alloc(self, w, h):
        w, h = int(math.ceil(w)), int(math.ceil(h))
        if self.x + w > self.w:
            self.x, self.y, self.row = 0, self.y + self.row, 0
        if self.y + h > self.h:
            raise SystemExit("текстурный лист переполнен")
        pos = (self.x, self.y)
        self.x += w
        self.row = max(self.row, h)
        return pos

    def plan(self, cubes):
        """Упаковка полками: сначала высокие развёртки — так лист не переполняется."""
        for c in sorted(cubes, key=lambda c: -(c[5] + c[4])):
            self.pos[id(c)] = self.cube(c[3], c[4], c[5], c[6])

    def cube(self, w, h, d, faces):
        # Размеры могут быть дробными (стёкла с зазором 0.05 от стоек), а пиксели — целые:
        # место на листе выделяем по ceil, развёртку рисуем по округлённым размерам.
        u, v = self.alloc(math.ceil(2 * d + 2 * w), math.ceil(d + h))
        paint_cube(self.img, u, v, int(round(w)), int(round(h)), int(round(d)), faces)
        return u, v


def num(n):
    return ("%g" % n if float(n) != int(n) else "%d.0" % n) + "F"


def box_java(sheet, c):
    x, y, z, w, h, d, faces = c
    u, v = sheet.pos[id(c)] if id(c) in sheet.pos else sheet.cube(w, h, d, faces)
    return ".texOffs(%d, %d).addBox(%s, %s, %s, %s, %s, %s)" % (u, v, num(x), num(y), num(z), num(w), num(h), num(d))


def cubes_code(S, cubes, indent="                        "):
    return "\n".join(indent + box_java(S, c) for c in cubes)


# =============================================================== G-CLASS (GELIK)
def build_gelik():
    S = Sheet(256, 320)
    G, PIV = 24.0, 12.0
    BLACK, CHROME, GLASS = hexc("11131a"), hexc("c4cbd6"), hexc("0a1118", 118)
    DARK, RED, AMBER = hexc("23262f"), hexc("d11d2a"), hexc("ffb327")
    NEON = hexc("27f0ff")
    body = []

    def B(x0, x1, h0, h1, z0, z1, faces):
        body.append((x0, G - h1 - PIV, z0, x1 - x0, h1 - h0, z1 - z0, faces))

    paint = solid(BLACK, 1.35, 0.95)
    glass = solid(GLASS, 1.5, 0.8)
    B(-14, 14, 6, 16, -29, 29, {"all": paint, "d": flat(hexc("0a0b0f"))})
    B(-13, 13, 16, 18, -29, -14, {"all": paint, "u": solid(hexc("1a1d26"), 1.25, 1.0)})      # капот
    B(-13, 13, 29, 31, -16, 27, {"all": paint})                                              # крыша
    for sx in (-13, 11):
        B(sx, sx + 2, 18, 29, -16, -14, {"all": paint})                                      # A-стойки
        B(sx, sx + 2, 18, 29, 24, 26, {"all": paint})                                        # C-стойки
    for sx in (-13, 12):
        B(sx, sx + 1, 18, 29, 3, 5, {"all": paint})                                          # B-стойки
    B(-13, 13, 16, 20, 25, 29, {"all": paint})
    seat = solid(hexc("3a3f4d"), 1.2, 0.9)                                                   # салон
    for sx in (-8, 2):
        B(sx, sx + 6, 16, 18, -2, 6, {"all": seat})
        B(sx, sx + 6, 18, 27, 6, 8, {"all": seat})
    B(-10, 10, 16, 18, 14, 22, {"all": seat})
    B(-10, 10, 18, 26, 22, 24, {"all": seat})
    B(-11, 11, 18, 21, -14, -9, {"all": solid(hexc("1b1d25"))})
    B(-8, -3, 20, 25, -8, -7, {"all": solid(hexc("2a2d37"), 1.4, 1.0)})
    chrome = solid(CHROME, 1.1, .8)
    B(-15, 15, 6, 10, -32, -29, {"all": chrome})
    B(-10, 10, 5, 6, -31, -29, {"all": flat(DARK)})
    B(-15, 15, 6, 10, 29, 32, {"all": chrome})
    B(-8, 8, 10, 15, -30, -29, {"all": flat(DARK), "n": grille(CHROME, hexc("4d5360"), hexc("07080b"))})
    for sx in (-13, 9):
        B(sx, sx + 4, 11, 15, -30, -29, {"all": flat(CHROME), "n": circle(CHROME, hexc("fff6c8"))})
        B(sx, sx + 4, 11, 15, 29, 30, {"all": flat(RED), "s": circle(hexc("5a0b11"), RED)})
    for sx in (-15, 12):
        B(sx, sx + 3, 7, 9, -32, -31, {"all": flat(AMBER)})
    for sx in (-17, 13):
        B(sx, sx + 4, 11, 13, -26, -13, {"all": solid(DARK, 1.3, 0.9)})
        B(sx, sx + 4, 11, 13, 12, 26, {"all": solid(DARK, 1.3, 0.9)})
    for sx in (-16, 14):
        B(sx, sx + 2, 6, 7, -9, 13, {"all": chrome})
    for sx in (-17, 14):
        B(sx, sx + 3, 21, 25, -17, -14, {"all": solid(BLACK, 1.3, 0.9), "s": flat(hexc("7ec8ff"))})
    for sx in (-15, 14):
        B(sx, sx + 1, 13, 14, -5, -1, {"all": chrome})
        B(sx, sx + 1, 13, 14, 13, 17, {"all": chrome})
        B(sx, sx + 1, 16, 17, -12, 24, {"all": solid(hexc("8e96a6"))})
    for sx in (-9, 8):
        B(sx, sx + 1, 31, 32, -12, 24, {"all": chrome})
    for z in (-4, 6, 16):
        B(-9, 9, 31, 32, z, z + 1, {"all": chrome})
    taxi = taxi_text(hexc("f4c21c"), hexc("14161c"))
    B(-8, 8, 32, 37, 3, 7, {"all": flat(hexc("f4c21c")), "n": taxi, "s": taxi, "u": flat(hexc("fff2a0"))})
    B(-11, -10, 31, 37, 20, 21, {"all": flat(BLACK)})
    B(-5, 5, 11, 21, 29, 33, {"all": flat(hexc("101114")), "s": tyre_side(hexc("101114"), CHROME, hexc("2b2f3a"))})

    # Тонированные стёкла (полупрозрачные, alpha ~46%): лобовое, заднее и по два боковых окна на сторону.
    # Рисуются последними, чтобы салон за ними был виден сквозь тонировку, а не отсекался по глубине.
    B(-11, 11, 18, 29, -15, -14, {"all": glass})                                             # лобовое
    B(-11, 11, 20, 29, 26, 27, {"all": glass})                                               # заднее стекло
    # Боковые стёкла утоплены на 0.05 внутрь относительно плоскостей стоек (x = -13/-12 и 12/13):
    # так грани стекла и стойки не лежат в одной плоскости и z-fighting невозможен.
    for sx in (-13, 12):
        B(sx + 0.05, sx + 0.95, 19, 28, -14, 3, {"all": glass})                              # передние боковые
        B(sx + 0.05, sx + 0.95, 19, 28, 5, 24, {"all": glass})                               # задние боковые

    wheels = {}
    tire = solid(hexc("0f1013"), 1.2, 0.9)
    for name, sx in (("WHEEL_FL", -1), ("WHEEL_FR", 1), ("WHEEL_RL", -1), ("WHEEL_RR", 1)):
        side = {"all": flat(CHROME), ("e" if sx > 0 else "w"): tyre_side(hexc("2a2d36"), CHROME, hexc("3a3f4d"))}
        wheels[name] = [(-2, -5.5, -3.5, 4, 11, 7, {"all": tire}), (-2, -3.5, -5.5, 4, 7, 11, {"all": tire}),
                        (-2, -4.5, -4.5, 4, 9, 9, {"all": tire}),
                        (2 if sx > 0 else -3, -3.0, -3.0, 1, 6, 6, side)]
    wings = {}
    for key, sgn in (("L", 1), ("R", -1)):
        inner, tip = [], []
        for i in range(5):
            z0, lt = -8 + 3 * i, [7, 6, 5, 4, 3][i]
            gp = feather(hexc("171b27"), hexc("2f3a57"), NEON, sgn < 0)
            gt = feather(hexc("2f3a57"), hexc("e8fcff"), NEON, sgn < 0)
            inner.append((0 if sgn > 0 else -12, 0, z0, 12, 1, 3, {"all": gp}))
            tip.append((0 if sgn > 0 else -lt, 0, z0, lt, 1, 3, {"all": gt}))
        wings[key] = (inner, tip)

    S.plan(body + [c for v in wheels.values() for c in v] + [c for w in wings.values() for part in w for c in part])
    java = GELIK_TEMPLATE.replace("@@BODY@@", cubes_code(S, body, "                "))
    for key in ("L", "R"):
        java = java.replace("@@W%s_IN@@" % key, cubes_code(S, wings[key][0]))
        java = java.replace("@@W%s_TIP@@" % key, cubes_code(S, wings[key][1]))
    for k, v in wheels.items():
        java = java.replace("@@%s@@" % k, cubes_code(S, v))
    return S.img, java


GELIK_TEMPLATE = r'''package ru.dfcraft.client;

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

/**
 * Mercedes G-Class («Гелик») с крыльями. ФАЙЛ СГЕНЕРИРОВАН tools/gen_assets.py: не правьте кубы руками,
 * правьте генератор (gelik.png и UV строятся оттуда же). Крылья на крыше машут, пока в машине кто-то
 * сидит или она едет, и лениво шевелятся на стоянке.
 */
public final class GelikModel extends HierarchicalModel<AbstractCarEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "gelik"), "main");

    private final ModelPart root;
    private final ModelPart bodyGroup;
    private final ModelPart wingL, wingLTip, wingR, wingRTip;
    private final ModelPart wheelFL, wheelFR, wheelRL, wheelRR;

    public GelikModel(ModelPart root) {
        this.root = root;
        this.bodyGroup = root.getChild("body_group");
        this.wingL = bodyGroup.getChild("wing_l");
        this.wingLTip = wingL.getChild("wing_l_tip");
        this.wingR = bodyGroup.getChild("wing_r");
        this.wingRTip = wingR.getChild("wing_r_tip");
        this.wheelFL = root.getChild("wheel_fl");
        this.wheelFR = root.getChild("wheel_fr");
        this.wheelRL = root.getChild("wheel_rl");
        this.wheelRR = root.getChild("wheel_rr");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition body = root.addOrReplaceChild("body_group",
                CubeListBuilder.create()
@@BODY@@,
                PartPose.offset(0.0F, 12.0F, 0.0F));

        PartDefinition wl = body.addOrReplaceChild("wing_l", CubeListBuilder.create()
@@WL_IN@@,
                PartPose.offset(13.0F, -18.0F, 5.0F));
        wl.addOrReplaceChild("wing_l_tip", CubeListBuilder.create()
@@WL_TIP@@,
                PartPose.offset(12.0F, 0.0F, 0.0F));
        PartDefinition wr = body.addOrReplaceChild("wing_r", CubeListBuilder.create()
@@WR_IN@@,
                PartPose.offset(-13.0F, -18.0F, 5.0F));
        wr.addOrReplaceChild("wing_r_tip", CubeListBuilder.create()
@@WR_TIP@@,
                PartPose.offset(-12.0F, 0.0F, 0.0F));

        root.addOrReplaceChild("wheel_fl", CubeListBuilder.create()
@@WHEEL_FL@@,
                PartPose.offset(-14.5F, 18.5F, -19.0F));
        root.addOrReplaceChild("wheel_fr", CubeListBuilder.create()
@@WHEEL_FR@@,
                PartPose.offset(14.5F, 18.5F, -19.0F));
        root.addOrReplaceChild("wheel_rl", CubeListBuilder.create()
@@WHEEL_RL@@,
                PartPose.offset(-14.5F, 18.5F, 19.0F));
        root.addOrReplaceChild("wheel_rr", CubeListBuilder.create()
@@WHEEL_RR@@,
                PartPose.offset(14.5F, 18.5F, 19.0F));

        return LayerDefinition.create(mesh, 256, 320);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(AbstractCarEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        float spin = entity.clientWheelSpin;
        wheelFL.xRot = spin;
        wheelFR.xRot = spin;
        wheelRL.xRot = spin;
        wheelRR.xRot = spin;

        float steer = entity.steerAngle();
        wheelFL.yRot = steer;
        wheelFR.yRot = steer;

        bodyGroup.xRot = entity.suspensionPitch();
        bodyGroup.zRot = entity.suspensionRoll();

        // Крылья: правое зеркально левому (zRot с обратным знаком), кончик гнётся с запаздыванием фазы.
        boolean busy = entity.isVehicle() || Math.abs(entity.carSpeed()) > 0.03F;
        float amp = busy ? 0.70F + Math.min(0.35F, Math.abs(entity.carSpeed()) * 0.6F) : 0.07F;
        float freq = busy ? 0.55F + Math.min(0.5F, Math.abs(entity.carSpeed()) * 0.8F) : 0.12F;
        float flap = Mth.sin(ageInTicks * freq) * amp;
        float bend = Mth.sin(ageInTicks * freq - 0.9F) * amp * 0.7F;
        wingL.zRot = flap;
        wingLTip.zRot = bend;
        wingR.zRot = -flap;
        wingRTip.zRot = -bend;
    }
}
'''

SNEAKER_TEMPLATE = r'''package ru.dfcraft.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import ru.dfcraft.DFcraft;

/** Носимая 3D-модель «Траков Назара»: объёмные кроссовки вместо ванильных сапог. ГЕНЕРИРУЕТСЯ tools/gen_assets.py. */
public final class SneakerArmorModel extends HumanoidModel<LivingEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "cyber_sneakers"), "main");

    public SneakerArmorModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
@@CUBES@@,
                PartPose.offset(-1.9F, 12.0F, 0.0F));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
@@CUBES@@,
                PartPose.offset(1.9F, 12.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 64);
    }
}
'''


def build_sneakers():
    """Траки Назара = серые массивные «траки» в стиле Balenciaga Track: многослойная подошва, сетчатый верх, петля на пятке."""
    S = Sheet(64, 64)
    WHITE, BLACK, DARK = hexc("eef0f3"), hexc("17181c"), hexc("383b43")
    LIGHT, MESH, MID = hexc("d0d3d9"), hexc("a3a8b1"), hexc("757b87")
    cubes = [
        (-3, 11, -4, 6, 1, 8, {"all": solid(BLACK, 1.1, .8)}),                               # резиновая подошва (протектор)
        (-3, 10, -4, 6, 1, 8, {"all": solid(WHITE, 1.0, .88)}),                              # слой 1 (белый)
        (-3, 9, -4, 6, 1, 8, {"all": solid(DARK, 1.15, .85)}),                               # слой 2 (тёмно-серый)
        (-3, 8, -4, 6, 1, 8, {"all": solid(WHITE, 1.0, .88)}),                               # слой 3 (белый)
        (-2.5, 5, -5, 5, 3, 2, {"all": solid(LIGHT, 1.1, .85)}),                             # носок
        (-2.5, 4, -3, 5, 4, 6, {"all": solid(MESH, 1.15, .85)}),                             # сетчатый верх
        (-3, 3, -3, 6, 2, 6, {"all": solid(MID, 1.1, .8), "u": flat(DARK)}),                 # манжета
        (-2.5, 4, 3, 5, 4, 1, {"all": solid(MID, 1.1, .85)}),                                # задник
        (-1.5, 2, 3, 3, 2, 1, {"all": flat(BLACK)}),                                         # петля на пятке
        (-1.5, 3, -3.5, 3, 4, 1, {"all": solid(LIGHT, 1.1, .85)}),                           # язычок / шнуровка
        (2.5, 5, -2, 1, 3, 4, {"all": solid(DARK, 1.1, .85)}),                               # боковая накладка справа
        (-3.5, 5, -2, 1, 3, 4, {"all": solid(DARK, 1.1, .85)}),                              # боковая накладка слева
    ]
    S.plan(cubes)
    return S.img, SNEAKER_TEMPLATE.replace("@@CUBES@@", cubes_code(S, cubes))


def build_item_model():
    """Палитра 16x16 (ячейки 2x2) + JSON: каждая грань берёт цвет из своей ячейки."""
    pal = ["eef0f3", "17181c", "383b43", "d0d3d9", "a3a8b1", "757b87", "5a5f69", "f8f9fb"]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    for i, c in enumerate(pal):
        d.rectangle([2 * i, 0, 2 * i + 1, 1], fill=hexc(c))
    W, K, D, L, G, M, N, H = range(8)

    def el(name, a, b, col, rot=None):
        uv = [2 * col + .2, .2, 2 * col + 1.8, 1.8]
        e = {"name": name, "from": a, "to": b,
             "faces": {f: {"uv": uv, "texture": "#0"} for f in ("north", "east", "south", "west", "up", "down")}}
        if rot:
            e["rotation"] = rot
        return e

    els = [
        el("outsole", [4.5, 0.5, 2.0], [11.5, 1.5, 14.0], K),
        el("midsole_1", [4.6, 1.5, 2.0], [11.4, 2.6, 14.0], W),
        el("midsole_2", [4.7, 2.6, 2.2], [11.3, 3.6, 13.8], D),
        el("midsole_3", [4.6, 3.6, 2.0], [11.4, 4.6, 14.0], W),
        el("toe_bumper", [4.9, 1.5, 1.7], [11.1, 4.6, 2.0], H),
        el("toe_cap", [5.0, 4.6, 2.2], [11.0, 6.5, 5.6], L),
        el("toe_mesh", [5.2, 4.6, 5.6], [10.8, 7.4, 9.0], G),
        el("vamp", [5.1, 4.6, 8.4], [10.9, 8.6, 11.0], L),
        el("heel_counter", [5.0, 4.6, 11.0], [11.0, 9.6, 14.0], M),
        el("side_panel_w", [4.9, 4.8, 6.0], [5.1, 7.6, 12.5], D),
        el("side_panel_e", [10.9, 4.8, 6.0], [11.1, 7.6, 12.5], D),
        el("collar", [4.9, 8.8, 10.0], [11.1, 11.2, 14.1], G),
        el("collar_inner", [5.4, 9.0, 10.4], [10.6, 11.3, 13.7], D),
        el("tongue", [5.8, 8.0, 6.5], [10.2, 11.2, 7.8], L, {"angle": -22.5, "axis": "x", "origin": [8, 8, 7]}),
        el("lace_1", [5.9, 8.3, 7.0], [10.1, 8.7, 7.7], H), el("lace_2", [5.9, 7.6, 8.3], [10.1, 8.0, 9.0], H),
        el("lace_3", [5.9, 7.2, 9.6], [10.1, 7.6, 10.3], H),
        el("pull_loop", [6.4, 9.2, 14.0], [9.6, 12.2, 14.7], K),
        el("heel_logo", [6.8, 5.8, 14.0], [9.2, 7.6, 14.25], H),
    ]
    for k, z in enumerate((3.2, 5.6, 8.0, 10.4, 12.4)):                       # протектор по бокам подошвы
        els.append(el("lug_w%d" % k, [4.25, 0.5, z], [4.5, 1.5, z + 1.2], N))
        els.append(el("lug_e%d" % k, [11.5, 0.5, z], [11.75, 1.5, z + 1.2], N))
    model = {
        "textures": {"0": "dfcraft:item/cyber_sneakers_3d", "particle": "dfcraft:item/cyber_sneakers_icon"},
        "elements": els,
        "display": {
            "thirdperson_righthand": {"rotation": [10, 0, 0], "translation": [0, 3, 1], "scale": [0.8, 0.8, 0.8]},
            "firstperson_righthand": {"rotation": [0, -35, 0], "translation": [1, 2.5, 0], "scale": [0.9, 0.9, 0.9]},
            "gui": {"rotation": [24, 140, 0], "translation": [0, -1, 0], "scale": [1.45, 1.45, 1.45]},
            "ground": {"translation": [0, 2, 0], "scale": [0.8, 0.8, 0.8]},
            "fixed": {"rotation": [0, 90, 0], "translation": [0, -1, 0], "scale": [1.3, 1.3, 1.3]},
        },
    }
    return img, model


def build_sneaker_icon():
    """16x16 иконка частиц/GUI-запасной вариант: серый трак."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    rows = {
        13: ("17181c", 2, 14), 12: ("eef0f3", 2, 14), 11: ("383b43", 2, 14), 10: ("eef0f3", 2, 14),
        9: ("d0d3d9", 2, 6), 8: ("a3a8b1", 2, 11), 7: ("a3a8b1", 6, 11), 6: ("757b87", 9, 13),
        5: ("757b87", 10, 13), 4: ("383b43", 10, 13),
    }
    for y, (col, x0, x1) in rows.items():
        for x in range(x0, x1):
            px[x, y] = hexc(col)
    for x in range(7, 10):
        px[x, 7] = hexc("f8f9fb")
    px[12, 3] = hexc("17181c")
    return img


def build_squirrel_texture():
    """Костюм белки 64x64. Раскладка игрока + свободные зоны под уши (0,48), морду (0,55), нос (48,48),
    сегменты хвоста (0,32) 5x8x5, (20,32) 6x8x6, (44,32) 5x7x5. SquirrelManModel.java использует те же UV."""
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    FUR, FUR_D, FUR_L = hexc("b8642a"), hexc("8a431a"), hexc("e8a463")
    BELLY, SUIT = hexc("f6e3c3"), hexc("3a2a22")
    paint_cube(img, 0, 0, 8, 8, 8, {"all": fur(FUR), "u": fur(FUR_D)})            # голова
    paint_cube(img, 32, 0, 8, 8, 8, {"all": fur(FUR_D)})                           # «шапка»
    fur(BELLY)(img, 10, 12, 4, 3)                                                  # светлая мордочка на лице
    d.rectangle([10, 10, 10, 11], fill=hexc("0d0d10")); d.rectangle([13, 10, 13, 11], fill=hexc("0d0d10"))  # глаза
    d.rectangle([10, 9, 11, 9], fill=hexc("2a1408")); d.rectangle([12, 9, 13, 9], fill=hexc("2a1408"))      # брови
    paint_cube(img, 16, 16, 8, 12, 4, {"all": fur(SUIT), "n": fur(SUIT)})          # торс-костюм
    fur(BELLY)(img, 20, 20, 8, 12)                                                 # пузо спереди
    d.rectangle([20, 20, 27, 20], fill=FUR_D)
    paint_cube(img, 40, 16, 4, 12, 4, {"all": fur(FUR)})                           # правая рука
    paint_cube(img, 32, 48, 4, 12, 4, {"all": fur(FUR)})                           # левая рука
    paint_cube(img, 0, 16, 4, 12, 4, {"all": fur(SUIT)})                           # правая нога
    paint_cube(img, 16, 48, 4, 12, 4, {"all": fur(SUIT)})                          # левая нога
    for ux, uy in ((40, 16), (32, 48)):
        for part in (0,):
            fur(BELLY)(img, ux + 4, uy + 4 + 8, 4, 4)                              # «лапки» (нижняя часть передней грани)
    # хвост — три сегмента, светлые полосы и кремовый кончик
    def tail(u, v, w, h, d, tip=False):
        paint_cube(img, u, v, w, h, d, {"all": fur(FUR)})
        px = img.load()
        for j in range(d + h):
            for i in range(2 * d + 2 * w):
                if (i + 2 * j) % 7 < 2:
                    px[u + i, v + j] = shade(FUR_L, 0.92 + random.random() * .12)
                elif (i * 3 + j) % 11 == 0:
                    px[u + i, v + j] = shade(FUR_D, 1.0)
        if tip:
            paint_cube(img, u, v, w, h, d, {"all": fur(hexc("f3dcb4"))})
    tail(0, 32, 5, 8, 5)
    tail(20, 32, 6, 8, 6)
    tail(44, 32, 5, 7, 5, tip=True)
    paint_cube(img, 0, 48, 3, 5, 2, {"all": fur(FUR_D), "n": fur(FUR_L)})          # ухо
    paint_cube(img, 0, 55, 4, 3, 3, {"all": fur(BELLY), "n": fur(BELLY)})          # морда
    paint_cube(img, 48, 48, 2, 1, 1, {"all": flat(hexc("2a1408"))})                # нос
    return img


def main():
    import sys
    want_gelik = "--gelik" in sys.argv
    os.makedirs(JAVA, exist_ok=True)
    for sub in ("textures/entity", "textures/models/armor", "textures/item", "models/item"):
        os.makedirs(os.path.join(RES, sub), exist_ok=True)
    if want_gelik:
        img, java = build_gelik()
        img.save(os.path.join(RES, "textures/entity/gelik.png"))
        open(os.path.join(JAVA, "GelikModel.java"), "w", encoding="utf-8").write(java)
    else:
        print("skip: gelik.png/GelikModel.java (Гелик из Gelik Studio; --gelik, чтобы перезаписать)")
    img, java = build_sneakers()
    img.save(os.path.join(RES, "textures/models/armor/cyber_sneakers_layer_1.png"))
    open(os.path.join(JAVA, "SneakerArmorModel.java"), "w", encoding="utf-8").write(java)
    pal, model = build_item_model()
    pal.save(os.path.join(RES, "textures/item/cyber_sneakers_3d.png"))
    build_sneaker_icon().save(os.path.join(RES, "textures/item/cyber_sneakers_icon.png"))
    json.dump(model, open(os.path.join(RES, "models/item/cyber_sneakers.json"), "w", encoding="utf-8"), indent=2)
    build_squirrel_texture().save(os.path.join(RES, "textures/entity/squirrel_man.png"))
    print("OK: cyber_sneakers_layer_1.png, cyber_sneakers_3d.png, cyber_sneakers.json, squirrel_man.png")


if __name__ == "__main__":
    main()
