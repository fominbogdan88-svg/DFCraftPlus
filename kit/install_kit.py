#!/usr/bin/env python3
"""
Установщик Sandevistan Kit для DFCraftPlus.

Использование (из корня репозитория DFCraftPlus, после распаковки архива поверх него):
    python kit/install_kit.py            # применить патчи и проверить
    python kit/install_kit.py --check    # только проверить, ничего не менять
    python kit/install_kit.py --root C:\\path\\to\\DFCraftPlus

Что делает:
  1. Проверяет, что все файлы кита на месте и PNG имеют нужный размер.
  2. Делает резервные копии изменяемых файлов в .sandevistan-backup/.
  3. Сливает ключи локализации (kit/lang_*.json) в forge-mod/.../lang/ru_ru.json и en_us.json.
  4. Регистрирует SandevistanAbilities в DFcraft.java (рядом с new SandevistanService()).
  5. Проверяет согласованность текстуры спины и модели.
Скрипт идемпотентен: повторный запуск ничего не ломает.
"""
import argparse
import json
import re
import shutil
import struct
import sys
from pathlib import Path

RES = "forge-mod/src/main/resources/assets/dfcraft"
JAVA = "forge-mod/src/main/java/ru/dfcraft"

PNG_SIZES = {
    f"{RES}/textures/item/sandevistan.png": (16, 16),
    f"{RES}/textures/mob_effect/sandevistan.png": (18, 18),
    f"{RES}/textures/entity/sandevistan_back.png": (64, 64),
    f"{RES}/textures/entity/sandevistan_back_glow.png": (64, 64),
    **{
        f"{RES}/textures/gui/sandevistan/{n}.png": (16, 16)
        for n in ("time_dilation", "afterimage", "overclock", "kinetic_strike", "kill_extend", "overload")
    },
}
JAVA_FILES = [
    f"{JAVA}/SandevistanAbilities.java",
    f"{JAVA}/client/SandevistanBackModel.java",
    f"{JAVA}/client/SandevistanBackLayer.java",
    f"{JAVA}/client/SandevistanAfterimages.java",
    f"{JAVA}/client/SandevistanClient.java",
]

ok = True


def fail(msg):
    global ok
    ok = False
    print("  ✘", msg)


def good(msg):
    print("  ✔", msg)


def png_size(path: Path):
    data = path.read_bytes()[:24]
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        return None
    return struct.unpack(">II", data[16:24])


def check_files(root: Path):
    print("[1] Проверка файлов кита")
    for rel, size in PNG_SIZES.items():
        p = root / rel
        if not p.exists():
            fail(f"нет файла {rel}")
        elif png_size(p) != size:
            fail(f"{rel}: размер {png_size(p)}, нужно {size}")
        else:
            good(f"{rel} {size[0]}x{size[1]}")
    for rel in JAVA_FILES:
        (good if (root / rel).exists() else fail)(rel if (root / rel).exists() else f"нет файла {rel}")


def backup(root: Path, rel: str):
    src = root / rel
    if not src.exists():
        return
    dst = root / ".sandevistan-backup" / rel
    if not dst.exists():
        dst.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(src, dst)


def merge_lang(root: Path, name: str, kit_file: str):
    rel = f"{RES}/lang/{name}.json"
    target = root / rel
    patch = json.loads((root / "kit" / kit_file).read_text(encoding="utf-8"))
    if not target.exists():
        fail(f"нет {rel}")
        return
    backup(root, rel)
    data = json.loads(target.read_text(encoding="utf-8"))
    changed = 0
    for k, v in patch.items():
        if data.get(k) != v:
            data[k] = v
            changed += 1
    target.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    good(f"{name}.json: обновлено ключей — {changed}")


def register_abilities(root: Path):
    rel = f"{JAVA}/DFcraft.java"
    p = root / rel
    if not p.exists():
        fail(f"нет {rel}")
        return
    text = p.read_text(encoding="utf-8")
    if "new SandevistanAbilities()" in text:
        good("SandevistanAbilities уже зарегистрирован")
        return
    pattern = re.compile(r"^([ \t]*)MinecraftForge\.EVENT_BUS\.register\(new SandevistanService\(\)\);[ \t]*$", re.M)
    m = pattern.search(text)
    if not m:
        fail("не нашёл строку MinecraftForge.EVENT_BUS.register(new SandevistanService()); "
             "— добавьте вручную: MinecraftForge.EVENT_BUS.register(new SandevistanAbilities());")
        return
    backup(root, rel)
    indent = m.group(1)
    new = m.group(0) + f"\n{indent}MinecraftForge.EVENT_BUS.register(new SandevistanAbilities());"
    p.write_text(text[: m.start()] + new + text[m.end():], encoding="utf-8")
    good("зарегистрирован SandevistanAbilities в DFcraft.java")


def check_model(root: Path):
    print("[4] Согласованность модели и текстуры")
    model = (root / f"{JAVA}/client/SandevistanBackModel.java").read_text(encoding="utf-8")
    if "LayerDefinition.create(mesh, 64, 64)" in model:
        good("LayerDefinition 64x64 совпадает с PNG 64x64")
    else:
        fail("LayerDefinition должен быть 64x64")
    layer = (root / f"{JAVA}/client/SandevistanBackLayer.java").read_text(encoding="utf-8")
    if "scale(0.5F, 0.5F, 0.5F)" in layer:
        good("слой масштабирует модель 0.5 (удвоенные единицы)")
    else:
        fail("в SandevistanBackLayer пропал poseStack.scale(0.5F, ...)")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=".")
    ap.add_argument("--check", action="store_true")
    args = ap.parse_args()
    root = Path(args.root).resolve()
    if not (root / "forge-mod").is_dir():
        sys.exit("Запустите скрипт из корня репозитория DFCraftPlus (рядом с папкой forge-mod) или укажите --root")

    check_files(root)
    if not args.check:
        print("[2] Локализация")
        merge_lang(root, "ru_ru", "lang_ru_ru.json")
        merge_lang(root, "en_us", "lang_en_us.json")
        print("[3] Регистрация способностей")
        register_abilities(root)
    check_model(root)

    print("\nГОТОВО" if ok else "\nЕСТЬ ОШИБКИ — см. ✘ выше")
    print("Дальше: cd forge-mod && ./gradlew build   (Java 21)")
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
