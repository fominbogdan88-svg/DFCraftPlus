#!/usr/bin/env python3
"""Генератор скина Батька (64x64) под BatyokBossModel.

Запуск:  python tools/gen_batyok_skin.py   (нужен Pillow)
Пишет:   forge-mod/src/main/resources/assets/dfcraft/textures/entity/batyok_boss.png
         forge-mod/src/main/resources/assets/dfcraft/textures/entity/batyok_boss_emissive.png

Раскладка UV (см. BatyokBossModel):
  голова 0,0 | шапка(волосы) 32,0 | тело 16,16 | пр.рука 40,16 | пр.нога 0,16
  лев.нога 16,48 | лев.рука 32,48
  куртка 16,32 | рукав пр. 40,32 | рукав лев. 48,48 | наплечник 0,52
  борода 0,48 | пряжка 56,32 | киберглаз 56,36
"""
import os
import random
from PIL import Image

OUT = os.environ.get("OUT") or os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "forge-mod", "src", "main",
                   "resources", "assets", "dfcraft", "textures", "entity")
random.seed(1488)

SKIN = (219, 168, 130)
SKIN_D = (190, 140, 106)
SKIN_L = (232, 184, 146)
NAVY = (24, 28, 44)
NAVY_L = (34, 40, 62)
NAVY_D = (15, 18, 30)
WHITE = (236, 236, 240)
GREY = (150, 152, 160)
RED = (200, 30, 40)
RED_L = (255, 70, 70)
GOLD = (244, 190, 44)
GOLD_D = (178, 132, 24)
BELT = (74, 48, 26)
HAIR = (30, 22, 18)
BEARD = (38, 28, 22)
SNEAKER = (232, 232, 236)
SOLE = (90, 90, 100)

img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
glow = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
px = img.load()
gx = glow.load()


def put(x, y, c, a=255):
    if 0 <= x < 64 and 0 <= y < 64:
        px[x, y] = (c[0], c[1], c[2], a)


def jitter(c, n=7):
    d = random.randint(-n, n)
    return tuple(max(0, min(255, v + d)) for v in c)


def rect(x, y, w, h, c, noise=0):
    for j in range(h):
        for i in range(w):
            put(x + i, y + j, jitter(c, noise) if noise else c)


def box(u, v, w, h, d):
    """Прямоугольники граней бокса w*h*d с UV-началом (u,v)."""
    return {
        "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h),
    }


def glow_put(x, y, c):
    gx[x, y] = (c[0], c[1], c[2], 255)


# ------------------------------------------------------------------ ГОЛОВА
h = box(0, 0, 8, 8, 8)
for k, r in h.items():
    rect(*r, SKIN, 6)
fx, fy, _, _ = h["front"]
for yy in range(5, 8):
    for xx in range(8):
        if random.random() < (0.55 if yy < 7 else 0.8):
            put(fx + xx, fy + yy, SKIN_D)
for side in ("right", "left"):
    sx, sy, sw, sh = h[side]
    for yy in range(3, 8):
        for xx in range(sw):
            if random.random() < 0.6:
                put(sx + xx, sy + yy, SKIN_D)
# брови — густые, насупленные
for xx in (1, 2, 5, 6):
    put(fx + xx, fy + 2, HAIR)
    put(fx + xx, fy + 3, HAIR)
put(fx + 2, fy + 3, (12, 8, 6))
put(fx + 5, fy + 3, (12, 8, 6))
# глаза
put(fx + 1, fy + 4, WHITE); put(fx + 2, fy + 4, (60, 40, 25))
put(fx + 5, fy + 4, (60, 40, 25)); put(fx + 6, fy + 4, WHITE)
# нос и рот
put(fx + 3, fy + 5, SKIN_D); put(fx + 4, fy + 5, SKIN_D)
put(fx + 3, fy + 6, (170, 100, 90)); put(fx + 4, fy + 6, (170, 100, 90))
# шрам через левую бровь
put(fx + 6, fy + 1, (170, 90, 80))
rect(*h["top"], SKIN_L, 5)

# ВОЛОСЫ (слой «шапка» 32,0): короткий ёжик + виски, лицо остаётся прозрачным
hat = box(32, 0, 8, 8, 8)
rect(*hat["top"], HAIR, 5)
for side in ("right", "left", "back"):
    sx, sy, sw, sh = hat[side]
    rect(sx, sy, sw, 3 if side != "back" else 5, HAIR, 5)
    if side != "back":
        rect(sx, sy + 3, 1, 2, HAIR, 5)  # бачки
hx, hy, _, _ = hat["front"]
rect(hx, hy, 8, 1, HAIR, 5)
for xx in (0, 1, 6, 7):
    put(hx + xx, hy + 1, HAIR)

# ------------------------------------------------------------------ ТЕЛО (майка + ремень)
b = box(16, 16, 8, 12, 4)
for k, r in b.items():
    rect(*r, WHITE, 5)
bx, by, _, _ = b["front"]
for kk in ("front", "right", "left", "back"):
    sx, sy, sw, sh = b[kk]
    rect(sx, sy + 9, sw, 2, BELT)
    rect(sx, sy + 11, sw, 1, NAVY)
# цепь на груди
for (xx, yy) in [(2, 1), (3, 2), (4, 2), (5, 1), (3, 3), (4, 3)]:
    put(bx + xx, by + yy, GOLD)
put(bx + 3, by + 4, GOLD_D); put(bx + 4, by + 4, GOLD)
put(bx + 3, by + 5, GOLD); put(bx + 4, by + 5, GOLD_D)
for _ in range(8):
    put(bx + random.randint(2, 5), by + random.randint(6, 8), (200, 200, 205))

# ------------------------------------------------------------------ РУКИ (кожа + татуировка)
for (u, v) in ((40, 16), (32, 48)):
    a = box(u, v, 4, 12, 4)
    for k, r in a.items():
        rect(*r, SKIN, 6)
    fx_, fy_, fw, fh = a["front"]
    for _ in range(10):
        put(fx_ + random.randint(0, 3), fy_ + random.randint(5, 11), SKIN_D)
    put(fx_ + 1, fy_ + 7, (50, 70, 120)); put(fx_ + 2, fy_ + 7, (50, 70, 120))
    put(fx_ + 1, fy_ + 8, (50, 70, 120)); put(fx_ + 2, fy_ + 9, (50, 70, 120))

# ------------------------------------------------------------------ НОГИ (штаны + кроссовки)
for (u, v, outer) in ((0, 16, "right"), (16, 48, "left")):
    l = box(u, v, 4, 12, 4)
    for k, r in l.items():
        if k in ("top", "bottom"):
            rect(*r, NAVY_D)
            continue
        x0, y0, w0, h0 = r
        rect(x0, y0, w0, 9, NAVY, 4)
        rect(x0, y0 + 9, w0, 2, SNEAKER, 3)
        rect(x0, y0 + 11, w0, 1, SOLE)
    x0, y0, w0, h0 = l[outer]
    for yy in range(0, 9):
        put(x0 + (w0 // 2), y0 + yy, WHITE)
    for k in ("front", "back"):
        x0, y0, w0, h0 = l[k]
        rect(x0, y0 + 5, w0, 1, NAVY_L)

# ------------------------------------------------------------------ КУРТКА (оверлей тела 16,32)
j = box(16, 32, 8, 12, 4)
rect(*j["top"], NAVY_L)
rect(*j["bottom"], NAVY)
for k in ("right", "left", "back"):
    x0, y0, w0, h0 = j[k]
    rect(x0, y0, w0, 9, NAVY, 4)
    if k in ("right", "left"):
        for yy in range(0, 9):
            put(x0 + w0 // 2, y0 + yy, WHITE)
    rect(x0, y0 + 9, w0, 1, NAVY_L)
bx0, by0, bw0, bh0 = j["back"]
for (xx, yy) in [(3, 2), (4, 2), (2, 3), (3, 3), (4, 3), (5, 3), (2, 4), (3, 4), (4, 4), (5, 4), (3, 5), (4, 5)]:
    put(bx0 + xx, by0 + yy, RED)
put(bx0 + 3, by0 + 3, WHITE); put(bx0 + 4, by0 + 3, WHITE)
for xx in (1, 6):
    for yy in range(0, 9):
        put(bx0 + xx, by0 + yy, WHITE)
fx0, fy0, fw0, fh0 = j["front"]
rect(fx0, fy0, 8, 9, NAVY, 4)
rect(fx0, fy0 + 9, 8, 1, NAVY_L)
for yy in range(0, 7):
    put(fx0 + 3, fy0 + yy, NAVY, 0)
    put(fx0 + 4, fy0 + yy, NAVY, 0)
    put(fx0 + 2, fy0 + yy, WHITE)
    put(fx0 + 5, fy0 + yy, WHITE)
for yy in range(7, 9):
    put(fx0 + 3, fy0 + yy, GREY); put(fx0 + 4, fy0 + yy, NAVY_D)
put(fx0 + 3, fy0 + 8, GOLD)
for yy in range(0, 9):
    put(fx0 + 0, fy0 + yy, WHITE)
    put(fx0 + 7, fy0 + yy, WHITE)
rect(fx0, fy0, 8, 1, NAVY_L)

# ------------------------------------------------------------------ РУКАВА (закатаны до локтя)
for (u, v, outer) in ((40, 32, "right"), (48, 48, "left")):
    s = box(u, v, 4, 12, 4)
    for k, r in s.items():
        x0, y0, w0, h0 = r
        if k == "top":
            rect(*r, NAVY, 3)
        elif k == "bottom":
            continue
        else:
            rect(x0, y0, w0, 6, NAVY, 4)
            rect(x0, y0 + 6, w0, 1, NAVY_L)
    x0, y0, w0, h0 = s[outer]
    for yy in range(0, 6):
        put(x0 + w0 // 2, y0 + yy, WHITE)

# ------------------------------------------------------------------ НАПЛЕЧНИК (0,52) 4x2x4
p = box(0, 52, 4, 2, 4)
for k, r in p.items():
    rect(*r, NAVY_L, 3)
for k in ("front", "back", "right", "left"):
    x0, y0, w0, h0 = p[k]
    rect(x0, y0 + 1, w0, 1, RED)
# ------------------------------------------------------------------ БОРОДА (0,48) 6x3x1
bd = box(0, 48, 6, 3, 1)
for k, r in bd.items():
    rect(*r, BEARD, 5)
x0, y0, w0, h0 = bd["front"]
put(x0 + 2, y0, (150, 90, 80)); put(x0 + 3, y0, (150, 90, 80))
# ------------------------------------------------------------------ ПРЯЖКА (56,32) 3x2x1
bk = box(56, 32, 3, 2, 1)
for k, r in bk.items():
    rect(*r, GOLD, 4)
x0, y0, w0, h0 = bk["front"]
put(x0 + 1, y0, GOLD_D); put(x0 + 1, y0 + 1, GOLD_D)
# ------------------------------------------------------------------ КИБЕРГЛАЗ (56,36) 3x2x1
cy = box(56, 36, 3, 2, 1)
for k, r in cy.items():
    rect(*r, (58, 60, 70), 4)
x0, y0, w0, h0 = cy["front"]
put(x0, y0, (30, 32, 40)); put(x0 + 2, y0, (30, 32, 40))
put(x0 + 1, y0 + 1, RED_L); put(x0, y0 + 1, RED); put(x0 + 2, y0 + 1, RED)
put(x0 + 1, y0, (255, 190, 190))

# ================================================================== СВЕЧЕНИЕ (emissive)
x0, y0, w0, h0 = cy["front"]
for xx in range(3):
    glow_put(x0 + xx, y0 + 1, RED_L)
glow_put(x0 + 1, y0, (255, 200, 200))
for k in ("front", "back", "right", "left"):
    x1, y1, w1, h1 = p[k]
    for xx in range(w1):
        glow_put(x1 + xx, y1 + 1, RED_L)
for (xx, yy) in [(3, 2), (4, 2), (2, 3), (5, 3), (2, 4), (5, 4), (3, 5), (4, 5)]:
    glow_put(bx0 + xx, by0 + yy, RED_L)

os.makedirs(OUT, exist_ok=True)
img.save(os.path.join(OUT, "batyok_boss.png"))
glow.save(os.path.join(OUT, "batyok_boss_emissive.png"))
print("ok")
