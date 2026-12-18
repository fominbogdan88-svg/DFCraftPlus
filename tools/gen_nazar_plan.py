#!/usr/bin/env python3
"""Draws the top-down site plan of Nazar's dacha (the arena plot).

Coordinates are taken from `forge-mod/src/main/java/ru/dfcraft/NazarDachaBuilder.java` and the phase
gates from `NazarArena`, so the picture can be regenerated whenever the builder changes:

    python3 tools/gen_nazar_plan.py            # -> docs/nazar_dacha_plan.png

Requires Pillow (in the sandbox: /tmp/venv/bin/python tools/gen_nazar_plan.py).
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs" / "nazar_dacha_plan.png"

# ---------------------------------------------------------------- geometry from the builder
SIZE = 49            # plot is 0..48 on both axes, the yard floor is y=64
S = 15               # pixels per block
X0, Y0 = 56, 118     # origin of the map on the canvas
LEGEND_W = 440

# NazarDachaBuilder: RELAYS / FINAL_CORE / LECTERNS / PLAYER_SPAWN / BOSS_SPAWN (y опущен)
RELAYS = [(30, 4), (4, 21), (44, 26)]
LECTERNS = [(18, 4), (10, 20), (44, 20)]
CORE = (24, 30)
BOSS = (24, 21)
PLAYER = (24, 45)

# PLAN-таблица билдера {x1, z1, x2, z2}
HOUSE = (16, 2, 32, 14)
BATH = (3, 18, 11, 28)
SHED = (37, 18, 45, 28)
MANGAL = (3, 33, 13, 43)
POOL = (34, 32, 44, 41)
POOL_DECK = (32, 30, 46, 43)
PLAZA = (20, 26, 28, 34)
PAD = (22, 43, 26, 47)
GARDEN = (35, 3, 44, 12)
TREES = [(7, 6), (11, 11), (4, 13), (46, 14), (30, 46), (17, 46), (46, 46)]
LAMPS = [(22, 18), (26, 18), (22, 40), (26, 40), (17, 21), (17, 25), (31, 21), (31, 25)]

C = {
    "bg": "#0f1317",
    "grass": "#6f9c4a",
    "path": "#e9e6df",
    "quartz": "#efe9d8",
    "plaza": "#e2dcc6",
    "yellow": "#e8c832",
    "blue": "#79c7e6",
    "orange": "#e8822a",
    "red": "#c9423c",
    "water": "#2f9fd8",
    "pool": "#1f7fb4",
    "brick": "#9c5a45",
    "hay": "#e8c98a",
    "hedge": "#2f7038",
    "dirt": "#9a7a4e",
    "tree": "#3f8a44",
    "lamp": "#ffd964",
    "ink": "#f2f5f7",
    "dim": "#9fb0bd",
    "plate": "#10171bcc",
}


def font(size, bold=False):
    return ImageFont.truetype("DejaVuSans-Bold.ttf" if bold else "DejaVuSans.ttf", size)


def px(bx):
    return X0 + bx * S


def py(bz):
    return Y0 + bz * S


def rect(d, x1, z1, x2, z2, fill, outline=None, width=2):
    d.rectangle([px(x1), py(z1), px(x2 + 1) - 1, py(z2 + 1) - 1], fill=fill, outline=outline, width=width)


def text(d, s, x, y, f, fill, anchor="mm"):
    d.text((x, y), s, font=f, fill=fill, anchor=anchor)


def plate(d, s, cx, cz, f, fill, pad=(9, 5)):
    """Small rounded plate with centred text, keeps names readable on any fill."""
    x, y = px(cx + 0.5), py(cz + 0.5)
    box = d.textbbox((0, 0), s, font=f)
    w, h = box[2] - box[0] + pad[0] * 2, box[3] - box[1] + pad[1] * 2
    d.rounded_rectangle([x - w / 2, y - h / 2, x + w / 2, y + h / 2], 5, fill=C["plate"])
    text(d, s, x, y, f, fill)


def marker(d, s, bx, bz, color, f, shape="circle"):
    x, y = px(bx + 0.5), py(bz + 0.5)
    r = 11
    if shape == "circle":
        d.ellipse([x - r, y - r, x + r, y + r], fill=color, outline="#0d1114", width=2)
    else:
        d.polygon([(x, y - r - 1), (x + r + 1, y), (x, y + r + 1), (x - r - 1, y)], fill=color, outline="#0d1114")
    text(d, s, x, y + 1, f, "#0d1114")


def main():
    map_px = SIZE * S
    W = X0 * 2 + map_px + LEGEND_W + 24
    H = Y0 + map_px + 96
    img = Image.new("RGB", (W, H), C["bg"])
    d = ImageDraw.Draw(img, "RGBA")

    f_title = font(32, bold=True)
    f_sub = font(16)
    f_name = font(16, bold=True)
    f_small = font(13)
    f_tiny = font(12)
    f_leg = font(15)
    f_leg_b = font(17, bold=True)
    f_mark = font(13, bold=True)

    d.text((X0, 24), "Дача Батёка — схема участка 49×49", font=f_title, fill=C["ink"])
    d.text((X0, 64), "вид сверху, север вверху; локальные координаты x/z, пол двора — y=64",
           font=f_sub, fill=C["dim"])

    # ---- yard, paths, pads ----
    rect(d, 0, 0, 48, 48, C["grass"], "#1b2a20")
    rect(d, 23, 15, 25, 47, C["path"])            # север-юг: от крыльца дома до калитки
    rect(d, 12, 22, 36, 24, C["path"])            # запад-восток: баня <-> сарай
    rect(d, 14, 38, 22, 39, C["path"])            # к мангальной
    rect(d, 26, 36, 33, 37, C["path"])            # к бассейну
    rect(d, 39, 13, 39, 17, C["dirt"])            # тропа к грядкам
    rect(d, *PLAZA, C["plaza"], "#ffffff", 2)
    rect(d, 23, 29, 25, 31, "#d9cfae")            # резной кварц в центре площади
    rect(d, *PAD, C["quartz"], "#ffffff", 2)
    rect(d, *POOL_DECK, "#d7cdb4", "#8f8266", 1)  # терраса бассейна

    # ---- buildings ----
    rect(d, *HOUSE, C["yellow"], "#8a7414", 3)
    plate(d, "ЖЁЛТЫЙ ДОМ", 24, 7.5, f_name, "#ffffff")
    rect(d, 24, 14, 24, 14, "#b39a17")            # дверь в южной стене
    for wx in (19, 20, 28, 29):
        rect(d, wx, 2, wx, 2, "#b39a17", None, 0)
        rect(d, wx, 14, wx, 14, "#b39a17", None, 0)

    rect(d, *BATH, C["blue"], "#2c7d99", 3)
    plate(d, "БАНЯ", 7, 19.5, f_name, "#ffffff")
    rect(d, 5, 25, 7, 27, C["pool"], "#17638c", 2)          # купель предбанника
    rect(d, 4, 19, 9, 20, "#4f8fa8", "#2c7d99", 1)          # парная: полки
    rect(d, 11, 23, 11, 23, "#1f6d88")                      # дверь с востока

    rect(d, *SHED, C["orange"], "#8f4c14", 3)
    plate(d, "САРАЙ", 41, 21.3, f_name, "#ffffff")
    rect(d, 38, 19, 40, 20, C["hay"], "#8f6c26", 2)          # сено
    rect(d, 41, 19, 43, 19, "#b2733a", "#8f4c14", 1)         # верстак, стол, сундук
    rect(d, 37, 23, 37, 24, "#8f4c14")                       # двойные ворота

    rect(d, *MANGAL, C["red"], "#7c231f", 3)
    plate(d, "МАНГАЛ", 8, 35, f_name, "#ffffff")
    rect(d, 5, 37, 7, 39, C["brick"], "#5d3325", 2)          # очаг
    d.ellipse([px(5) + 6, py(37) + 6, px(8) - 7, py(40) - 7], fill="#e8a33c", outline="#5d3325")
    rect(d, 9, 36, 11, 36, "#a9603f", "#5d3325", 1)          # стол
    rect(d, 9, 40, 11, 40, "#a9603f", "#5d3325", 1)

    rect(d, *POOL, C["water"], "#ffffff", 3)
    rect(d, 35, 33, 43, 40, C["pool"])
    plate(d, "БАССЕЙН", 39, 36.5, f_name, "#ffffff")
    rect(d, 38, 33, 40, 33, "#bfe9ff", None, 0)              # ступени с севера

    rect(d, *GARDEN, "#7a5b3a", "#3d2d1c", 2)                # грядки
    for gz in (4, 6, 8, 10):
        rect(d, 36, gz, 43, gz, "#8b6a3f", None, 0)
    rect(d, 39, 12, 39, 12, "#b58a52")                       # калитка

    for fx1, fz1, fx2, fz2 in ((17, 16, 21, 17), (27, 16, 31, 17), (3, 45, 13, 46),
                               (0, 33, 1, 43), (47, 30, 48, 43), (14, 26, 18, 27), (30, 26, 34, 27)):
        rect(d, fx1, fz1, fx2, fz2, "#5c8a3a", "#3f6b28", 1)  # клумбы
    for tx, tz in TREES:
        d.ellipse([px(tx - 1), py(tz - 1), px(tx + 2) - 1, py(tz + 2) - 1], fill=C["tree"], outline="#1e4c26", width=2)
    for lx_, lz_ in LAMPS:
        d.ellipse([px(lx_) + 4, py(lz_) + 4, px(lx_) + 14, py(lz_) + 14], fill=C["lamp"], outline="#7a5a06")
    # забор по периметру, ворота на юге x23–25
    d.rectangle([px(0), py(0), px(49) - 1, py(49) - 1], outline="#3f2b16", width=3)
    rect(d, 23, 48, 25, 48, C["path"], "#3f2b16", 1)

    # ---- phase markers (drawn on top of every label) ----
    for i, (rx, rz) in enumerate(RELAYS, start=1):
        marker(d, f"R{i}", rx, rz, "#ffe066", f_mark)
    marker(d, "C", CORE[0], CORE[1], "#8ef0c6", f_mark)
    marker(d, "Б", BOSS[0], BOSS[1], "#ff9a8a", f_mark, shape="diamond")
    marker(d, "Я", PLAYER[0], PLAYER[1], "#a8c8ff", f_mark, shape="diamond")

    # ---- grid, axes, compass ----
    for v in range(0, SIZE + 1, 8):
        d.line([px(v), py(0), px(v), py(SIZE)], fill="#ffffff22", width=1)
        d.line([px(0), py(v), px(SIZE), py(v)], fill="#ffffff22", width=1)
        text(d, str(v), px(v), py(0) - 13, f_tiny, C["dim"], anchor="rm" if v == SIZE else "mm")
        text(d, str(v), px(0) - 13, py(v), f_tiny, C["dim"], anchor="rm")
    text(d, "x →", px(SIZE) + 6, py(0) - 13, f_tiny, C["dim"], anchor="lm")
    text(d, "z ↓", px(0) - 13, py(SIZE) + 12, f_tiny, C["dim"], anchor="rm")
    cx, cy = px(0) + 30, py(SIZE) - 30
    d.ellipse([cx - 18, cy - 18, cx + 18, cy + 18], fill="#10171bcc", outline="#ffffff44")
    d.polygon([(cx, cy - 12), (cx + 6, cy + 6), (cx, cy + 2), (cx - 6, cy + 6)], fill="#ff9a8a")
    text(d, "С", cx, cy + 11, f_tiny, C["dim"])

    # ---- legend ----
    lx = X0 + map_px + 36
    y = Y0 - 16
    text(d, "Обозначения", lx, y, font(21, bold=True), C["ink"], anchor="lm")
    y += 30
    rows = [
        (C["yellow"], "Жёлтый дом — x16–32, z2–14", "дверь в южной стене (24, 14), 8 окон"),
        (C["blue"], "Синяя баня — x3–11, z18–28", "дверь с востока (11, 23), купель 5–7 × 25–27"),
        (C["orange"], "Оранжевый сарай — x37–45, z18–28", "двойные ворота (37, 23–24), сено 38–40 × 19–20"),
        (C["red"], "Мангальная с верандой — x3–13, z33–43", "очаг 5–7 × 37–39, труба до y78, столы (10, 36) и (10, 40)"),
        (C["water"], "Бассейн — x34–44, z32–41", "вода 2 блока, ступени x38–40 с севера, терраса 32–46 × 30–43"),
        (C["dirt"], "Грядки — x35–44, z3–12", "пшеница, морковь, картофель, свёкла; калитка (39, 12)"),
        (C["path"], "Белые дорожки", "x23–25 по z, z22–24 по x, ветки к мангальной и бассейну"),
        (C["plaza"], "Кварцевая площадь — x20–28, z26–34", "ядро (24, 30) на резном кварце"),
    ]
    for color, head, sub in rows:
        d.rounded_rectangle([lx, y, lx + 20, y + 20], 4, fill=color, outline="#00000066")
        text(d, head, lx + 32, y + 2, f_leg, C["ink"], anchor="la")
        text(d, sub, lx + 32, y + 20, f_tiny, C["dim"], anchor="la")
        y += 40

    y += 12
    d.line([lx, y, lx + LEGEND_W - 40, y], fill="#ffffff33", width=1)
    y += 26
    text(d, "Ключевые точки", lx, y, f_leg_b, C["ink"], anchor="lm")
    y += 28
    points = [
        ("R1", "#ffe066", "реле №1 — (30, 4), внутри жёлтого дома"),
        ("R2", "#ffe066", "реле №2 — (4, 21), в парной бани"),
        ("R3", "#ffe066", "реле №3 — (44, 26), внутри сарая"),
        ("C", "#8ef0c6", "ядро — (24, 30), на площади"),
        ("Б", "#ff9a8a", "появление Батёка — (24, 21)"),
        ("Я", "#a8c8ff", "вход игрока — (24, 45), юг участка"),
    ]
    for mark, color, s in points:
        d.ellipse([lx, y - 10, lx + 20, y + 10], fill=color, outline="#0d1114")
        text(d, mark, lx + 10, y + 1, f_mark, "#0d1114")
        text(d, s, lx + 32, y, f_leg, C["ink"], anchor="lm")
        y += 27

    y += 16
    text(d, "Фазы боя", lx, y, f_leg_b, C["ink"], anchor="lm")
    y += 24
    for s in ("1) Батёк неуязвим, пока щит цел.",
              "2) HP ≤ 2/3 — выключить 3 реле (R1–R3).",
              "3) HP ≤ 1/3 — выключить ядро C."):
        text(d, s, lx, y, font(14), C["dim"], anchor="lm")
        y += 22

    # ---- notes under the map ----
    notes = [
        "Пол двора и зданий — y=64; всё, что стоит на полу (реле, кафедры, ядро), — y=65. Бассейн и купель — до y=62.",
        "Лектерны (фаза 2): (18, 4), (10, 20), (44, 20). Мировые координаты = origin игрока (PlotAllocator, шаг 64) + локальные x/z.",
    ]
    ny = py(SIZE) + 20
    for s in notes:
        text(d, s, px(0), ny, font(13), C["dim"], anchor="la")
        ny += 20

    OUT.parent.mkdir(parents=True, exist_ok=True)
    img.save(OUT, optimize=True)
    print("saved", OUT, img.size)


if __name__ == "__main__":
    main()
