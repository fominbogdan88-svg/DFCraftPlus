#!/usr/bin/env python3
"""Static resource checks for the Forge mod: JSON, model->texture links, lang parity, sounds.

Runs without Minecraft, so CI catches broken assets before a player sees a missing texture.
Exit code 1 on errors, 0 when only warnings were printed (warnings are listed but do not fail).
"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent / "forge-mod/src/main/resources"
ASSETS = ROOT / "assets/dfcraft"
errors: list[str] = []
warnings: list[str] = []


def load(path: Path):
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except Exception as exc:  # noqa: BLE001
        errors.append(f"JSON не читается: {path.relative_to(ROOT)}: {exc}")
        return None


def check_json() -> None:
    for path in ROOT.rglob("*.json"):
        load(path)


def check_models() -> None:
    for path in sorted((ASSETS / "models").rglob("*.json")):
        data = load(path)
        if data is None:
            continue
        rel = path.relative_to(ASSETS / "models").as_posix()
        for tex in (data.get("textures") or {}).values():
            for ref in tex if isinstance(tex, list) else [tex]:
                if not isinstance(ref, str):
                    continue
                if ref.startswith("#") or ref.startswith("item/"):
                    continue
                ns, _, rest = ref.partition(":") if ":" in ref else ("dfcraft", "", ref)
                if ns != "dfcraft":
                    continue  # vanilla/other mod assets live in their own jars, nothing to check here
                base = ASSETS
                if rest == "":
                    rest = ref
                target = base / "textures" / f"{rest}.png"
                if not target.exists():
                    errors.append(f"модель {rel}: нет текстуры {ref}")
        parent = data.get("parent")
        if isinstance(parent, str) and not parent.startswith("builtin/"):
            ns, _, rest = parent.partition(":") if ":" in parent else ("minecraft", "", parent)
            if ns != "dfcraft":
                continue
            if not (ASSETS / "models" / f"{rest}.json").exists():
                warnings.append(f"модель {rel}: родитель {parent} не найден локально")


def check_lang() -> None:
    ru = load(ASSETS / "lang/ru_ru.json") or {}
    en = load(ASSETS / "lang/en_us.json") or {}
    missing_en = sorted(set(ru) - set(en))
    missing_ru = sorted(set(en) - set(ru))
    if missing_en:
        errors.append(f"нет в en_us ({len(missing_en)}): {', '.join(missing_en[:10])}")
    if missing_ru:
        warnings.append(f"нет в ru_ru ({len(missing_ru)}): {', '.join(missing_ru[:10])}")


def check_sounds() -> None:
    path = ASSETS / "sounds.json"
    if not path.exists():
        return
    data = load(path) or {}
    for key, entry in data.items():
        for sound in entry.get("sounds", []):
            name = sound if isinstance(sound, str) else sound.get("name", "")
            ns, _, rest = name.partition(":") if ":" in name else ("dfcraft", "", name)
            base = ASSETS if ns == "dfcraft" else ROOT / "assets" / ns
            if not (base / "sounds" / f"{rest}.ogg").exists():
                errors.append(f"sounds.json: {key} -> {name} (файла нет)")


def check_recipes_and_advancements() -> None:
    for folder in ("recipes", "advancements"):
        for path in sorted((ROOT / "data/dfcraft" / folder).rglob("*.json")):
            data = load(path)
            if data is None:
                continue
            text = json.dumps(data)
            for item in re.findall(r'"item":\s*"([a-z0-9_]+)"', text):
                pass  # item ids are checked by the game registry, not here


check_json()
check_models()
check_lang()
check_sounds()
check_recipes_and_advancements()

for warning in warnings:
    print(f"::warning::resources: {warning}")
for error in errors:
    print(f"::error::resources: {error}")
print(f"Ресурсы: ошибок {len(errors)}, предупреждений {len(warnings)}")
sys.exit(1 if errors else 0)
