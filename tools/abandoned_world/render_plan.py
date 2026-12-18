#!/usr/bin/env python3
"""Рисует план сверху «Заброшенного мира» (dfcraft:abandoned_world) по файлу карты.

    python3 tools/abandoned_world/render_plan.py     # -> maps/abandoned_world/plan.png

Источник данных — `forge-mod/src/main/resources/dfcraft_maps/abandoned_world_v1.json`
(тот же файл, который строит игра), поэтому картинка не расходится с миром.
Нужен Pillow (`pip install pillow`).
"""
import json
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
MAP = ROOT / "forge-mod/src/main/resources/dfcraft_maps/abandoned_world_v1.json"
OUT = ROOT / "maps/abandoned_world/plan.png"

S = 14            # пикселей на блок
X0, Y0 = 48, 96   # начало карты на холсте
LEGEND_W = 330

BASE = {
    "grass_block": "#6b8148", "podzol": "#5c4731", "coarse_dirt": "#7b5d40", "dirt": "#85613f",
    "moss_block": "#56733a", "moss_carpet": "#5c7a3e", "gravel": "#8b8683", "mud": "#4e4641",
    "clay": "#8f98a8", "stone": "#7d7d7d", "cobblestone": "#757575", "mossy_cobblestone": "#66795c",
    "andesite": "#8a8a88", "polished_andesite": "#8c8d8a", "stone_bricks": "#7b7b7b",
    "cracked_stone_bricks": "#747474", "mossy_stone_bricks": "#6d7a62", "bricks": "#98574b",
    "spruce_planks": "#6b5030", "dark_oak_planks": "#40301b", "oak_planks": "#9c8049",
    "stripped_oak_log": "#a68b52", "dark_oak": "#3b2c1a", "spruce": "#5a4326", "iron_bars": "#6e7175",
    "iron_block": "#c9c9c9", "glass": "#a9d4e0", "tinted_glass": "#4a4458", "terracotta": "#9a5c43",
    "weathered_cut_copper": "#5f9479", "oxidized_cut_copper": "#4fa58c", "cut_copper": "#b9724c",
    "smooth_stone": "#9a9a9a", "bookshelf": "#7a5a35", "barrel": "#6f5230", "cobweb": "#e6e6e6",
    "dead_bush": "#7d5f33", "short_grass": "#5f7a3b", "fern": "#4f7a3b", "lectern": "#d9a441",
    "ladder": "#8a6b3a", "bell": "#e0b83a", "chain": "#2c2c34", "lantern": "#ffcf5c", "candle": "#e9dfc5",
    "crafting_table": "#8a6638", "furnace": "#6d6d6d", "cauldron": "#33343a", "campfire": "#5b4a2d",
    "gray_wool": "#7b7f82", "red_stained_glass": "#b04a4a", "purple_stained_glass": "#7d4aa8",
}
COLORS = {
    "white": "#e4e8e9", "light_gray": "#8f908a", "gray": "#4b4f54", "black": "#16171c", "brown": "#6c4a2c",
    "red": "#a8332f", "orange": "#d8782a", "yellow": "#e8b82a", "lime": "#6fb42a", "green": "#4a6b1f",
    "cyan": "#157d8c", "light_blue": "#3b9ad0", "blue": "#37399c", "purple": "#7a2eaa", "magenta": "#b248a8",
    "pink": "#d07090",
}
INVISIBLE = ("barrier", "light")


def color_of(block: str) -> str:
    name = block.split(":", 1)[-1].split("[", 1)[0]
    for suffix in ("_slab", "_stairs", "_wall", "_fence", "_pane", "_carpet"):
        if name.endswith(suffix):
            name = name[: -len(suffix)]
    for key in BASE:
        if name == key:
            return BASE[key]
    for prefix, hexv in COLORS.items():
        if name.startswith(prefix + "_concrete") or name == prefix + "_concrete":
            return hexv
        if name.startswith(prefix + "_terracotta") or name == prefix + "_terracotta":
            return hexv
        if name.startswith(prefix + "_stained_glass"):
            return hexv
    if name.endswith("_log"):
        return BASE.get(name[:-4], "#3b2c1a")
    if name.endswith("_planks"):
        return BASE.get(name, "#6b5030")
    return "#808080"


def shade(hexv: str, f: float) -> tuple:
    r, g, b = (int(hexv[i : i + 2], 16) for i in (1, 3, 5))
    return tuple(max(0, min(255, int(c * f))) for c in (r, g, b))


def font(size, bold=False):
    return ImageFont.truetype("DejaVuSans-Bold.ttf" if bold else "DejaVuSans.ttf", size)


def main():
    data = json.loads(MAP.read_text(encoding="utf-8"))
    meta, pal = data["meta"], data["palette"]
    w, d = meta["size"]
    top = [[None] * d for _ in range(w)]  # (y, block) самого верхнего видимого блока
    for p, x1, y1, z1, x2, y2, z2 in data["fills"]:
        block = pal[p]
        if any(t in block for t in INVISIBLE):
            continue
        for x in range(x1, x2 + 1):
            for z in range(z1, z2 + 1):
                if top[x][z] is None or y2 >= top[x][z][0]:
                    top[x][z] = (y2, block)

    W = X0 + w * S + 24 + LEGEND_W
    H = Y0 + d * S + 56
    img = Image.new("RGB", (W, H), "#11151a")
    dr = ImageDraw.Draw(img, "RGBA")

    dr.text((X0, 22), "Заброшенный мир Ди — план сверху", font=font(26, True), fill="#f2f5f7")
    dr.text((X0, 58), f"dfcraft:abandoned_world · {w}×{d} блоков · земля y={meta['groundY']} · север сверху",
            font=font(14), fill="#9fb0bd")

    for x in range(w):
        for z in range(d):
            t = top[x][z]
            if not t:
                continue
            y, block = t
            f = 0.78 + min(max(y - meta["groundY"], 0), 24) * 0.012
            dr.rectangle([X0 + x * S, Y0 + z * S, X0 + (x + 1) * S - 1, Y0 + (z + 1) * S - 1], fill=shade(color_of(block), f))

    # сетка каждые 8 блоков
    for i in range(0, w + 1, 8):
        dr.line([X0 + i * S, Y0, X0 + i * S, Y0 + d * S], fill=(255, 255, 255, 38))
        dr.line([X0, Y0 + i * S, X0 + w * S, Y0 + i * S], fill=(255, 255, 255, 38))
        dr.text((X0 + i * S - 6, Y0 - 18), str(i), font=font(11), fill="#9fb0bd")
        dr.text((X0 - 28, Y0 + i * S - 7), str(i), font=font(11), fill="#9fb0bd")

    # зоны
    kinds = {"building": (255, 210, 120), "landmark": (120, 220, 255), "plaza": (255, 255, 255), "spawn": (140, 255, 160)}
    for zn in meta["zones"]:
        c = kinds.get(zn["kind"], (255, 255, 255))
        box = [X0 + zn["x1"] * S, Y0 + zn["z1"] * S, X0 + (zn["x2"] + 1) * S, Y0 + (zn["z2"] + 1) * S]
        dr.rectangle(box, outline=c + (230,), width=2)
        label = zn["name"]
        tw = dr.textlength(label, font=font(12, True))
        lx = (box[0] + box[2]) / 2 - tw / 2
        ly = box[1] + 4
        dr.rounded_rectangle([lx - 4, ly - 2, lx + tw + 4, ly + 16], 4, fill=(10, 14, 18, 190))
        dr.text((lx, ly), label, font=font(12, True), fill="#f2f5f7")

    # метки
    for poi in meta["pois"]:
        cx, cy = X0 + poi["x"] * S, Y0 + poi["z"] * S
        kind = poi.get("kind")
        if kind == "lectern":
            dr.ellipse([cx - 9, cy - 9, cx + 9, cy + 9], fill="#d9a441", outline="#10171b", width=2)
            dr.text((cx - 4, cy - 8), poi["id"][-1], font=font(14, True), fill="#10171b")
        elif kind == "spawn":
            dr.polygon([(cx, cy - 11), (cx - 9, cy + 8), (cx + 9, cy + 8)], fill="#6dff8a", outline="#10171b")
        else:
            dr.ellipse([cx - 4, cy - 4, cx + 4, cy + 4], fill="#7fe0ff", outline="#10171b")

    # компас
    dr.text((X0 + w * S + 10, Y0), "С ↑", font=font(18, True), fill="#f2f5f7")

    # легенда
    lx = X0 + w * S + 24
    y = Y0 + 36
    dr.text((lx, y), "Легенда", font=font(16, True), fill="#f2f5f7"); y += 30
    for color, text in [("#d9a441", "Кафедра с заданием (1–3)"), ("#6dff8a", "Точка появления игрока"), ("#7fe0ff", "Ориентир")]:
        dr.ellipse([lx, y, lx + 14, y + 14], fill=color); dr.text((lx + 24, y - 1), text, font=font(13), fill="#dfe7ee"); y += 24
    y += 8
    for kind, text in [("building", "Здание"), ("landmark", "Ориентир-сооружение"), ("plaza", "Площадь"), ("spawn", "Въезд")]:
        dr.rectangle([lx, y, lx + 14, y + 14], outline=kinds[kind] + (255,), width=2); dr.text((lx + 24, y - 1), text, font=font(13), fill="#dfe7ee"); y += 24
    y += 14
    dr.text((lx, y), "Кафедры", font=font(16, True), fill="#f2f5f7"); y += 28
    for i, l in enumerate(meta["lecterns"], 1):
        dr.text((lx, y), f"{i}. {l['name']} — ({l['x']}, {l['y']}, {l['z']})", font=font(13), fill="#dfe7ee"); y += 22
    y += 12
    sp = meta["spawn"]
    dr.text((lx, y), f"Спавн: ({sp['x']}, {sp['y']}, {sp['z']}), взгляд на север", font=font(13), fill="#dfe7ee"); y += 34
    for line in ["Мировые координаты = origin игрока", "из PlotAllocator + локальные x/z.", "Периметр: развалины стены и", "невидимый барьер (barrier)."]:
        dr.text((lx, y), line, font=font(12), fill="#9fb0bd"); y += 18

    OUT.parent.mkdir(parents=True, exist_ok=True)
    img.save(OUT)
    print("saved", OUT, img.size)


if __name__ == "__main__":
    main()
