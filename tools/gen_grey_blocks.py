#!/usr/bin/env python3
"""Генерирует 16×16 текстуры «пепельных» блоков Серого мира без Pillow.

Блоки: `dfcraft:ash_gravel` (серый пепельный гравий) и `dfcraft:cracked_concrete`
(потрескавшийся бетон). Рисунок детерминированный (фиксированный seed), поэтому
повторный запуск даёт те же файлы — PNG можно хранить в git.

Запуск: python3 tools/gen_grey_blocks.py
"""
from __future__ import annotations

import random
import struct
import zlib
from pathlib import Path

TEX = Path(__file__).resolve().parent.parent / "forge-mod/src/main/resources/assets/dfcraft/textures/block"


def write_png(path: Path, pixels: list[list[tuple[int, int, int]]]) -> None:
    height = len(pixels)
    width = len(pixels[0])
    raw = bytearray()
    for row in pixels:
        raw.append(0)  # filter: none
        for r, g, b in row:
            raw.extend((r, g, b, 255))

    def chunk(tag: bytes, data: bytes) -> bytes:
        body = tag + data
        return struct.pack(">I", len(data)) + body + struct.pack(">I", zlib.crc32(body) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(bytes(raw), 9))
    png += chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def ash_gravel() -> list[list[tuple[int, int, int]]]:
    """Гравий, засыпанный пеплом: холодные серые камешки с редкими светлыми вкраплениями."""
    rng = random.Random(20261218)
    palette = [(78, 78, 82), (92, 92, 96), (108, 108, 112), (64, 64, 68), (124, 124, 128)]
    rows = []
    for y in range(16):
        row = []
        for x in range(16):
            # крупные «камешки» 2×2, чтобы рисунок читался как гравий, а не как шум
            cx, cy = x // 2, y // 2
            base = palette[(cx * 7 + cy * 13 + rng.randrange(2)) % len(palette)]
            if rng.random() < 0.06:
                base = (150, 150, 154)  # светлая крупинка пепла
            jitter = rng.randrange(-6, 7)
            row.append(tuple(max(0, min(255, c + jitter)) for c in base))
        rows.append(row)
    return rows


def cracked_concrete() -> list[list[tuple[int, int, int]]]:
    """Бетон с трещинами: ровный светло-серый фон и тёмные изломы."""
    rng = random.Random(777001)
    base = (142, 142, 146)
    rows = [[tuple(max(0, min(255, c + rng.randrange(-4, 5))) for c in base) for _ in range(16)] for _ in range(16)]
    # Трещины: ломаные линии с ответвлениями.
    for start_x, start_y, length in ((2, 1, 11), (11, 2, 10), (6, 6, 8), (13, 9, 6)):
        x, y = start_x, start_y
        for _ in range(length):
            if 0 <= x < 16 and 0 <= y < 16:
                rows[y][x] = (96, 96, 101)
                if rng.random() < 0.5 and x + 1 < 16:
                    rows[y][x + 1] = (108, 108, 113)
            x += rng.choice((0, 1, 1))
            y += rng.choice((1, 1, 1)) if rng.random() < 0.8 else rng.choice((-1, 0))
            x, y = min(15, x), max(0, min(15, y))
    return rows


def main() -> None:
    write_png(TEX / "ash_gravel.png", ash_gravel())
    write_png(TEX / "cracked_concrete.png", cracked_concrete())
    print("готово:", TEX / "ash_gravel.png", TEX / "cracked_concrete.png")


if __name__ == "__main__":
    main()
