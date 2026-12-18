#!/usr/bin/env python3
"""Генератор модели и скина Батька — «Кибер-медведь в адидасе» (BatyokBearModel).

Запуск:  python tools/gen_batyok_bear.py   (нужен Pillow)

Единственный источник правды по геометрии и UV. Пишет:
  forge-mod/src/main/resources/assets/dfcraft/textures/entity/batyok_bear.png
  forge-mod/src/main/resources/assets/dfcraft/textures/entity/batyok_bear_emissive.png
  forge-mod/src/main/java/ru/dfcraft/client/BatyokBearLayout.java   (createBodyLayer — НЕ править руками)
  $JSON_OUT (если задан)                                            (JSON геометрии для веб-превью)

Система координат — как у ванильных моделей: y вниз, земля на y=24, перёд — это -z.
Размеры кубов только целые (иначе раскладка UV «плывёт»).
"""
import json
import os
import random

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
TEX_OUT = os.environ.get("TEX_OUT") or os.path.join(
    ROOT, "forge-mod", "src", "main", "resources", "assets", "dfcraft", "textures", "entity")
JAVA_OUT = os.environ.get("JAVA_OUT") or os.path.join(
    ROOT, "forge-mod", "src", "main", "java", "ru", "dfcraft", "client", "BatyokBearLayout.java")
JSON_OUT = os.environ.get("JSON_OUT")  # необязательно: JSON геометрии для веб-превью

TW, TH = 256, 128
random.seed(1488)

# ----------------------------------------------------------------------------- ГЕОМЕТРИЯ
PARTS = []  # {name,parent,pivot,cubes}


def part(name, parent, pivot, cubes):
    PARTS.append({"name": name, "parent": parent, "pivot": pivot, "cubes": cubes})


def cube(name, mat, origin, size, inflate=0.0):
    assert all(isinstance(s, int) for s in size), name
    return {"name": name, "mat": mat, "origin": list(origin), "size": list(size), "inflate": inflate}


# ноги: бёдра на высоте 14 пикселей
for side, sx in (("r", -8), ("l", 8)):
    part(f"leg_{side}", "root", (sx, 10, 2), [
        cube(f"pants_{side}", "pants", (-4, 0, -4), (8, 11, 8)),
        cube(f"sneaker_{side}", "sneaker", (-4.5, 11, -8), (9, 3, 12)),
    ])

# торс: наклонён вперёд (угол — в коде анимации), жилетка-«адидас» поверх шерсти
part("torso", "root", (0, 8, 2), [
    cube("body", "torso", (-12, -20, -8), (24, 22, 16)),
    cube("vest", "vest", (-12, -20, -8), (24, 14, 16), 0.6),
    cube("chain_bar", "gold", (-5, -13, -9.3), (10, 1, 1)),
    cube("chain_l", "gold", (-5, -15, -9.3), (1, 2, 1)),
    cube("chain_r", "gold", (4, -15, -9.3), (1, 2, 1)),
    cube("pendant", "gold", (-2, -12, -9.4), (4, 4, 1)),
])
part("tail", "torso", (0, -0.5, 7.5), [
    cube("tail", "fur", (-2.5, -2.5, 0), (5, 5, 5)),
])

part("head", "torso", (0, -15, -6), [
    cube("skull", "skull", (-6, -8, -10), (12, 11, 11)),
    cube("brow", "brow", (-7, -5, -11), (14, 2, 2)),
    cube("snout", "snout", (-3.5, -1, -16), (7, 5, 6)),
    cube("nose", "nose", (-2, -1.5, -16.8), (4, 3, 1)),
    cube("fang_r", "tooth", (-3.5, 4, -15.5), (1, 2, 1)),
    cube("fang_l", "tooth", (2.5, 4, -15.5), (1, 2, 1)),
])
# глаза — отдельные части с пивотом в центре: пульсируют масштабом
part("eye_r", "head", (-3, -1.5, -10.4), [cube("eye_r", "eye", (-2, -1.5, -0.5), (4, 3, 1))])
part("eye_l", "head", (3, -1.5, -10.4), [cube("eye_l", "eye", (-2, -1.5, -0.5), (4, 3, 1))])
part("antenna", "head", (0, -8, -2), [
    cube("antenna", "steel", (-0.5, -4, -0.5), (1, 4, 1)),
    cube("antenna_tip", "tip", (-0.5, -6, -0.5), (1, 2, 1)),
])
part("jaw", "head", (0, 3.5, -1), [
    cube("jaw", "jaw", (-3, 0, -14), (6, 2, 13)),
    cube("lower_fang_r", "tooth", (-3, -1.5, -13.5), (1, 2, 1)),
    cube("lower_fang_l", "tooth", (2, -1.5, -13.5), (1, 2, 1)),
])
part("ear_r", "head", (-5, -7.5, -3), [
    cube("ear_r", "ear", (-2, -3.5, -1), (4, 4, 2)),
    cube("earring", "gold", (-2.8, -0.5, -0.5), (1, 3, 1)),
])
part("ear_l", "head", (5, -7.5, -3), [
    cube("ear_l", "ear", (-2, -3.5, -1), (4, 4, 2)),
])

# руки: рукав-«адидас» + голая лапа в стальном бронебраслете и когти
for side, sx in (("r", -15), ("l", 15)):
    part(f"arm_{side}", "torso", (sx, -15, -1), [
        cube(f"shoulder_pad_{side}", "pad", (-5.5, -4.5, -5.5), (11, 4, 11)),
        cube(f"sleeve_{side}", "sleeve", (-4, -3, -4), (8, 14, 8)),
    ])
    part(f"forearm_{side}", f"arm_{side}", (0, 11, 0), [
        cube(f"forearm_{side}", "fur", (-4.5, 0, -4.5), (9, 11, 9)),
        cube(f"bracer_{side}", "bracer", (-5, 2, -5), (10, 6, 10)),
    ])
    part(f"fist_{side}", f"forearm_{side}", (0, 11, 0), [
        cube(f"fist_{side}", "fist", (-5, 0, -5), (10, 5, 10)),
        cube(f"claw_a_{side}", "claw", (-4, 1.5, -8), (2, 2, 3)),
        cube(f"claw_b_{side}", "claw", (-1, 1.5, -8), (2, 2, 3)),
        cube(f"claw_c_{side}", "claw", (2, 1.5, -8), (2, 2, 3)),
    ])

# миномёты на спине («дачные петарды»)
for side, sx in (("r", -8), ("l", 8)):
    part(f"mortar_{side}", "torso", (sx, -17, 7), [
        cube(f"tube_{side}", "tube", (-2.5, -12, -2.5), (5, 12, 5)),
        cube(f"tube_base_{side}", "steel", (-3, -1, -3), (6, 2, 6)),
    ])

# гребень на спине
for i, (z, h) in enumerate(((-3, 4), (2, 5), (7, 3))):
    part(f"fin_{i + 1}", "torso", (0, -19, z), [
        cube(f"fin_{i + 1}", "fin", (-1, -h, -2), (2, h, 4)),
        cube(f"fin_tip_{i + 1}", "tip", (-1, -h - 2, -1), (2, 2, 2)),
    ])

# ----------------------------------------------------------------------------- UV-УПАКОВКА
ALL = [c for p in PARTS for c in p["cubes"]]
for c in ALL:
    w, h, d = c["size"]
    c["_rw"], c["_rh"] = 2 * d + 2 * w, d + h

order = sorted(ALL, key=lambda c: (-c["_rh"], -c["_rw"], c["name"]))
x = y = shelf = 0
for c in order:
    if x + c["_rw"] > TW:
        x, y, shelf = 0, y + shelf, 0
    c["uv"] = [x, y]
    x += c["_rw"]
    shelf = max(shelf, c["_rh"])
assert y + shelf <= TH, f"текстура не влезает: {y + shelf} > {TH}"


def faces(c):
    u, v = c["uv"]
    w, h, d = c["size"]
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
            "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


# ----------------------------------------------------------------------------- ЦВЕТА / ПРИМИТИВЫ
FUR = (122, 80, 48)
FUR_D = (78, 50, 32)
FUR_L = (170, 122, 84)
NAVY = (26, 32, 60)
NAVY_L = (40, 48, 86)
WHITE = (236, 236, 242)
RED = (214, 34, 44)
RED_L = (255, 90, 70)
GOLD = (244, 190, 44)
GOLD_D = (178, 132, 24)
STEEL = (98, 106, 126)
STEEL_D = (54, 60, 76)
BONE = (232, 224, 202)
ORANGE = (255, 150, 30)

SHADE = {"top": 1.12, "front": 1.0, "right": 0.92, "left": 0.92, "back": 0.84, "bottom": 0.68}

img = Image.new("RGBA", (TW, TH), (0, 0, 0, 0))
glow = Image.new("RGBA", (TW, TH), (0, 0, 0, 0))
PX, GX = img.load(), glow.load()


def sh(col, k, n=0):
    d = random.randint(-n, n) if n else 0
    return tuple(max(0, min(255, int(v * k) + d)) for v in col)


def fill(r, col, noise=0, k=1.0, canvas=PX):
    x0, y0, w, h = r
    for j in range(h):
        for i in range(w):
            canvas[x0 + i, y0 + j] = sh(col, k, noise) + (255,)


def pix(r, i, j, col, canvas=PX):
    x0, y0, w, h = r
    if 0 <= i < w and 0 <= j < h:
        canvas[x0 + i, y0 + j] = tuple(col[:3]) + (255,)


def hline(r, j, col, i0=0, i1=None, canvas=PX):
    for i in range(i0, (r[2] if i1 is None else i1)):
        pix(r, i, j, col, canvas)


def vline(r, i, col, j0=0, j1=None, canvas=PX):
    for j in range(j0, (r[3] if j1 is None else j1)):
        pix(r, i, j, col, canvas)


def base(c, col, noise=6, skip=()):
    fc = faces(c)
    for name, r in fc.items():
        if name not in skip:
            fill(r, col, noise, SHADE[name])
    return fc


def fur_streaks(r, dark, density=0.22, length=(2, 5)):
    for i in range(r[2]):
        if random.random() < density:
            j0 = random.randint(0, max(0, r[3] - 1))
            for j in range(j0, min(r[3], j0 + random.randint(*length))):
                pix(r, i, j, sh(dark, random.uniform(0.9, 1.1)))


# ----------------------------------------------------------------------------- МАТЕРИАЛЫ


def paint_fur(c, col=FUR, dark=FUR_D):
    fc = base(c, col, 8)
    for k in ("front", "right", "left", "back"):
        fur_streaks(fc[k], dark)
    return fc


def paint_torso(c):
    fc = paint_fur(c)
    # живот и штаны: верх закрыт жилеткой, низ — спортивные штаны
    for k in ("front", "right", "left", "back"):
        r = fc[k]
        for j in range(14, 17):
            hline(r, j, sh(FUR_L, SHADE[k], 6) if k == "front" else sh(FUR, SHADE[k], 6))
        for j in range(17, r[3]):
            hline(r, j, sh(NAVY, SHADE[k], 3))
    f = fc["front"]
    vline(f, 12, WHITE, 17, 20)  # шнурок
    vline(f, 11, STEEL, 17, 19)
    fill(fc["bottom"], NAVY, 2, SHADE["bottom"])
    # спина: тёмный хребет
    b = fc["back"]
    for j in range(0, 14):
        for i in (10, 11, 12, 13):
            pix(b, i, j, sh(FUR_D, 0.9, 4))


def paw(r, cx, cy, col):
    for dx, dy in ((0, 1), (1, 1), (-1, 1), (0, 0)):
        pix(r, cx + dx, cy + dy, col)
    for dx, dy in ((-2, -1), (-1, -2), (1, -2), (2, -1)):
        pix(r, cx + dx, cy + dy, col)
    pix(r, cx, cy + 2, col)


def paint_vest(c):
    fc = base(c, NAVY, 3)
    f, b = fc["front"], fc["back"]
    # молния, воротник, лого-лапа
    vline(f, 11, STEEL, 0, 14)
    vline(f, 12, sh(STEEL, 1.2), 0, 14)
    hline(f, 0, NAVY_L, 0, 24)
    hline(f, 1, NAVY_L, 0, 24)
    for i in range(15, 20):
        pix(f, i, 4, RED)
    paw(f, 17, 7, RED)
    # белые полосы по бокам и по плечам
    for k in ("right", "left"):
        r = fc[k]
        for j in (2, 4, 6):
            hline(r, j, WHITE)
        hline(r, 13, NAVY_L)
    for j in (3, 5, 7):
        hline(f, j, WHITE, 0, 4)
        hline(f, j, WHITE, 20, 24)
        hline(b, j, WHITE, 0, 4)
        hline(b, j, WHITE, 20, 24)
    # на спине большая красная лапа
    for dx in range(-4, 5):
        for dy in range(-3, 4):
            if dx * dx + dy * dy < 14:
                pix(b, 12 + dx, 6 + dy, RED)
    paw(b, 12, 6, NAVY)
    hline(b, 13, NAVY_L, 0, 24)
    fill(fc["top"], NAVY_L, 3)
    fill(fc["bottom"], sh(NAVY, 0.6))


def paint_sleeve(c):
    fc = base(c, NAVY, 3)
    for k in ("front", "right", "left", "back"):
        r = fc[k]
        for i in (1, 3, 5):
            vline(r, i, WHITE, 0, r[3] - 3)
        hline(r, r[3] - 1, sh(NAVY, 0.7))
        hline(r, r[3] - 2, NAVY_L)
    fill(fc["top"], NAVY_L, 2)


def paint_pad(c):
    fc = base(c, (52, 58, 86), 4)
    t = fc["top"]
    for i in range(t[2]):
        pix(t, i, 0, RED)
        pix(t, i, t[3] - 1, RED)
    for j in range(t[3]):
        pix(t, 0, j, RED)
        pix(t, t[2] - 1, j, RED)
    for (i, j) in ((2, 2), (8, 2), (2, 8), (8, 8)):
        pix(t, i, j, STEEL)
    for k in ("front", "right", "left", "back"):
        hline(fc[k], 0, sh(STEEL, 1.1))


def paint_skull(c):
    fc = paint_fur(c, (130, 86, 52))
    f = fc["front"]  # 12 x 11
    # тёмный лоб, светлые щёки
    for j in range(0, 3):
        hline(f, j, sh(FUR_D, 1.05, 4))
    for j in range(7, 11):
        for i in range(2, 10):
            pix(f, i, j, sh(FUR_L, 1.0, 6))
    # шрам через левый (с точки зрения зрителя — правый) глаз
    for k in range(7):
        pix(f, 8 + (k // 3), 1 + k, (196, 98, 92))
    for (i, j) in ((8, 3), (9, 5)):
        pix(f, i, j, WHITE)
    # кибер-накладки у глаз
    for (i, j) in ((1, 4), (1, 5), (10, 6)):
        pix(f, i, j, STEEL)
    fill(fc["top"], FUR_D, 6, SHADE["top"])
    fur_streaks(fc["top"], FUR, 0.3)


def paint_brow(c):
    fc = base(c, FUR_D, 5)
    f = fc["front"]
    for i in range(f[2]):
        if i % 3 == 0:
            pix(f, i, 1, (30, 20, 14))


def paint_eye(c):
    fc = base(c, STEEL_D, 3)
    f = fc["front"]  # 4x3
    fill(f, (120, 8, 16))
    fill(f, (255, 40, 40), 0, 1.0, GX)
    for i in range(4):
        pix(f, i, 0, (30, 8, 10))
        pix(f, i, 0, (255, 120, 90), GX)
    pix(f, 1, 1, WHITE)
    pix(f, 1, 1, WHITE, GX)
    pix(f, 2, 1, (255, 200, 160))
    pix(f, 2, 1, (255, 200, 160), GX)
    for k in ("right", "left", "top"):
        fill(fc[k], (200, 20, 30), 0, 1.0, GX)


def paint_snout(c):
    fc = base(c, FUR_L, 8)
    f = fc["front"]  # 7x5
    for (i, j) in ((1, 1), (5, 1), (2, 2), (4, 2)):
        pix(f, i, j, sh(FUR_D, 1.0))
    hline(f, 4, (60, 30, 24), 1, 6)
    fill(fc["bottom"], (110, 30, 36), 4, 0.8)
    for i in range(0, 7, 2):
        vline(fc["bottom"], i, (160, 60, 60), 0, 6)
    fur_streaks(fc["right"], FUR)
    fur_streaks(fc["left"], FUR)


def paint_nose(c):
    fc = base(c, (18, 16, 20), 2)
    pix(fc["front"], 1, 0, (90, 90, 110))
    pix(fc["front"], 2, 0, (70, 70, 90))
    pix(fc["top"], 1, 0, (90, 90, 110))


def paint_jaw(c):
    fc = base(c, FUR_L, 8)
    t = fc["top"]  # 6x13 — рот изнутри
    fill(t, (150, 36, 46), 5)
    for j in range(2, 11):
        pix(t, 2, j, (225, 120, 130))
        pix(t, 3, j, (225, 120, 130))
    for j in range(0, 13, 3):
        pix(t, 0, j, BONE)
        pix(t, 5, j, BONE)
    hline(fc["front"], 1, sh(FUR_D, 1.2))


def paint_tooth(c):
    base(c, BONE, 4)


def paint_ear(c):
    fc = paint_fur(c)
    f = fc["front"]
    for j in range(1, 3):
        for i in range(1, 3):
            pix(f, i, j, (170, 100, 90))
    pix(fc["top"], 0, 0, FUR_D)


def paint_gold(c):
    fc = base(c, GOLD, 6)
    for r in fc.values():
        if r[2] > 1 and r[3] > 1:
            pix(r, 0, 0, sh(GOLD, 1.15))
            pix(r, r[2] - 1, r[3] - 1, GOLD_D)


def paint_steel(c):
    fc = base(c, STEEL, 5)
    for r in fc.values():
        hline(r, 0, sh(STEEL, 1.25))


def paint_tip(c):
    fc = base(c, RED, 3)
    for r in fc.values():
        fill(r, RED_L, 0, 1.0, GX)
        fill(r, RED_L)


def paint_bracer(c):
    fc = base(c, STEEL_D, 4)
    for k in ("front", "right", "left", "back"):
        r = fc[k]
        hline(r, 0, STEEL)
        hline(r, r[3] - 1, STEEL)
        hline(r, 2, RED)
        hline(r, 2, RED_L, 0, r[2], GX)
        hline(r, 3, (90, 10, 16))
        for i in range(1, r[2], 4):
            pix(r, i, 4, STEEL)
    fill(fc["top"], STEEL_D, 3)


def paint_fist(c):
    fc = paint_fur(c, FUR_D, (46, 30, 20))
    f = fc["front"]
    hline(f, 0, STEEL)
    for i in range(1, 10, 3):
        pix(f, i, 1, STEEL)
        pix(f, i, 2, sh(STEEL, 0.7))


def paint_claw(c):
    base(c, BONE, 5)


def paint_pants(c):
    fc = base(c, NAVY, 3)
    for k in ("right", "left"):
        r = fc[k]
        vline(r, 3, WHITE)
        vline(r, 4, WHITE)
    for k in ("front", "back"):
        r = fc[k]
        vline(r, 3, sh(NAVY, 0.8), 0, 9)
        hline(r, r[3] - 1, sh(NAVY, 0.7))
        hline(r, r[3] - 2, NAVY_L)
    fill(fc["top"], NAVY, 2)


def paint_sneaker(c):
    fc = base(c, (232, 232, 238), 4)
    for k in ("front", "right", "left", "back"):
        r = fc[k]
        hline(r, r[3] - 1, (90, 92, 104))
    back = fc["back"]
    for i in range(back[2]):
        pix(back, i, 0, RED)
        pix(back, i, 1, sh(RED, 0.85))
    t = fc["top"]
    for j in range(2, 8, 2):
        hline(t, j, (160, 160, 172), 2, t[2] - 2)
    for k in ("right", "left"):
        r = fc[k]
        for i in range(2, r[2] - 2):
            pix(r, i, 1, RED)
    fill(fc["bottom"], (70, 72, 82), 4, 1.0)


def paint_tube(c):
    fc = base(c, (60, 64, 76), 4)
    for k in ("front", "right", "left", "back"):
        r = fc[k]
        for j in range(0, 3):
            for i in range(r[2]):
                pix(r, i, j, (240, 200, 30) if (i + j) % 4 < 2 else (22, 22, 26))
        hline(r, r[3] - 1, STEEL_D)
        hline(r, 5, STEEL, 0, r[2])
    t = fc["top"]
    fill(t, ORANGE)
    fill(t, ORANGE, 0, 1.0, GX)
    pix(t, 2, 2, (30, 10, 6))
    pix(t, 2, 2, (0, 0, 0), GX)
    for i in range(t[2]):
        pix(t, i, 0, (120, 50, 10))
        pix(t, i, t[3] - 1, (120, 50, 10))
        pix(t, i, 0, (0, 0, 0), GX)
        pix(t, i, t[3] - 1, (0, 0, 0), GX)


def paint_fin(c):
    fc = base(c, (34, 38, 66), 3)
    for r in fc.values():
        hline(r, 0, (80, 88, 130))


PAINT = {
    "fur": paint_fur, "torso": paint_torso, "vest": paint_vest, "sleeve": paint_sleeve, "pad": paint_pad,
    "skull": paint_skull, "brow": paint_brow, "eye": paint_eye, "snout": paint_snout, "nose": paint_nose,
    "jaw": paint_jaw, "tooth": paint_tooth, "ear": paint_ear, "gold": paint_gold, "steel": paint_steel,
    "tip": paint_tip, "bracer": paint_bracer, "fist": paint_fist, "claw": paint_claw, "pants": paint_pants,
    "sneaker": paint_sneaker, "tube": paint_tube, "fin": paint_fin,
}
for c in ALL:
    PAINT[c["mat"]](c)

os.makedirs(TEX_OUT, exist_ok=True)
img.save(os.path.join(TEX_OUT, "batyok_bear.png"))
glow.save(os.path.join(TEX_OUT, "batyok_bear_emissive.png"))

# ----------------------------------------------------------------------------- JSON ДЛЯ ПРЕВЬЮ
spec = {"texture": [TW, TH], "parts": [
    {"name": p["name"], "parent": p["parent"], "pivot": list(p["pivot"]), "cubes": [
        {"name": c["name"], "mat": c["mat"], "origin": c["origin"], "size": c["size"],
         "inflate": c["inflate"], "uv": c["uv"]} for c in p["cubes"]]} for p in PARTS]}
if JSON_OUT:
    os.makedirs(os.path.dirname(os.path.abspath(JSON_OUT)), exist_ok=True)
    with open(JSON_OUT, "w", encoding="utf-8") as fh:
        json.dump(spec, fh, ensure_ascii=False, indent=1)


# ----------------------------------------------------------------------------- JAVA
def fl(v):
    s = ("%.2f" % v).rstrip("0").rstrip(".")
    return s + "F"


lines = []
for p in PARTS:
    var = "p_" + p["name"]
    parent = "root" if p["parent"] == "root" else "p_" + p["parent"]
    chain = "CubeListBuilder.create()"
    for c in p["cubes"]:
        o, s = c["origin"], c["size"]
        deform = f", new CubeDeformation({fl(c['inflate'])})" if c["inflate"] else ""
        chain += (f"\n            .texOffs({c['uv'][0]}, {c['uv'][1]})"
                  f".addBox({fl(o[0])}, {fl(o[1])}, {fl(o[2])}, {fl(s[0])}, {fl(s[1])}, {fl(s[2])}{deform})")
    pv = p["pivot"]
    lines.append(f"        PartDefinition {var} = {parent}.addOrReplaceChild(\"{p['name']}\",\n            {chain},\n"
                 f"            PartPose.offset({fl(pv[0])}, {fl(pv[1])}, {fl(pv[2])}));")

java = f"""package ru.dfcraft.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * АВТОГЕНЕРАЦИЯ: tools/gen_batyok_bear.py. Геометрию и UV правьте там, а не здесь.
 * Текстура {TW}x{TH}; земля на y=24, перёд — -z.
 */
final class BatyokBearLayout {{
    private BatyokBearLayout() {{ }}

    static LayerDefinition createBodyLayer() {{
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

{chr(10).join(lines)}

        return LayerDefinition.create(mesh, {TW}, {TH});
    }}
}}
"""
os.makedirs(os.path.dirname(JAVA_OUT), exist_ok=True)
with open(JAVA_OUT, "w", encoding="utf-8") as fh:
    fh.write(java)

print("ok: кубов", len(ALL), "| текстура занята до y =", y + shelf, "из", TH)
