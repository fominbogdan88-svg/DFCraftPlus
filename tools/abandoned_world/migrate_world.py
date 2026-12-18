#!/usr/bin/env python3
"""Скрипт перехода с Серого мира на Заброшенный мир Ди (dfcraft:abandoned_world).

Команды (Python 3.8+, без внешних библиотек):

  apply <файл.patch> [--repo ДИР]   проверить и применить патч к репозиторию (git am, с откатом)
  audit [--repo ДИР]                найти остатки старого мира в коде и данных (код выхода 1, если есть)
  wipe-world <ПАПКА_МИРА> [--yes]   удалить сохранённые чанки старых измерений grey_pit / grey_world
  gen                               заново собрать карту и план (нужны node и Pillow)

`wipe-world` без --yes ничего не удаляет, а только показывает, что будет удалено. Перед удалением
делается zip-копия в <ПАПКА_МИРА>/../abandoned_world_backup_<время>.zip (отключается --no-backup).
ОСТАНОВИТЕ СЕРВЕР перед wipe-world. Игроки, сохранённые в удалённом измерении, при заходе
оказываются в обычном мире (ваниль), флаг испытания их при этом не тянет назад: см. DimRescue.
"""
import argparse
import re
import shutil
import subprocess
import sys
import time
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
OLD_DIMENSIONS = ("grey_pit", "grey_world")

# что считаем «остатками старого мира»
PATTERNS = [
    (re.compile(r"""["']grey_pit["']|dfcraft:grey_pit|dimension/grey_pit"""), "измерение grey_pit"),
    (re.compile(r"""dfcraft:grey_world(?!\.json)(?![\w/])(?<!type")"""), "измерение grey_world"),
    (re.compile(r"\bGreyWorld\b(?!\w)"), "класс GreyWorld"),
    (re.compile(r"\bGreyPitFog\b"), "класс GreyPitFog"),
    (re.compile(r"DI_GREY_WORLD"), "документ DI_GREY_WORLD"),
    (re.compile(r"GREY_VILLAGE_VERSION|greyVillageVersion"), "ключ greyVillageVersion"),
    (re.compile(r"LEGACY_GREY_WORLD"), "legacy-константа"),
]
# файлы, где упоминания допустимы (история, тип измерения арены, серый фильтр Ди, сами инструменты)
ALLOW = (
    "tools/abandoned_world/", "CHANGELOG.md", "docs/ABANDONED_WORLD.md", "maps/abandoned_world/",
    "docs/CONSTITUTION.md", "CRYPT_REPORT.md", ".git/",
    # серый фильтр Ди (шейдер) и тип измерения арены Батёка носят имя grey_world, но это не мир Ди
    "forge-mod/src/main/resources/assets/dfcraft/shaders/",
    "forge-mod/src/main/resources/data/dfcraft/dimension/nazar_arena.json",
    "forge-mod/src/main/resources/data/dfcraft/dimension_type/grey_world.json",
)
SKIP_SUFFIX = {".png", ".jpg", ".ogg", ".mp4", ".jar", ".class", ".dat", ".zip", ".ttf", ".webm", ".mp3", ".wav"}


def run(cmd, cwd, check=True):
    return subprocess.run(cmd, cwd=cwd, check=check, text=True, capture_output=True)


def cmd_apply(a):
    repo, patch = Path(a.repo).resolve(), Path(a.patch).resolve()
    if not patch.is_file():
        sys.exit(f"нет файла патча: {patch}")
    if run(["git", "status", "--porcelain"], repo).stdout.strip():
        sys.exit("в репозитории есть незакоммиченные изменения — закоммитьте или уберите их (git stash) и повторите")
    mailbox = patch.read_text(encoding="utf-8", errors="replace").startswith("From ")
    check = run(["git", "apply", "--check", str(patch)], repo, check=False)
    if check.returncode:
        sys.exit("патч не накладывается на эту ревизию:\n" + check.stderr)
    branch = "feat/abandoned-world"
    run(["git", "checkout", "-b", branch], repo)
    res = run(["git", "am", "--3way", str(patch)] if mailbox else ["git", "apply", "--index", str(patch)], repo, check=False)
    if res.returncode:
        if mailbox:
            run(["git", "am", "--abort"], repo, check=False)
        sys.exit("не удалось применить патч:\n" + res.stderr)
    print(f"готово: патч применён в ветке {branch}. Дальше: python3 tools/abandoned_world/migrate_world.py audit")


def cmd_audit(a):
    repo = Path(a.repo).resolve()
    hits = []
    for path in repo.rglob("*"):
        if not path.is_file() or path.suffix.lower() in SKIP_SUFFIX:
            continue
        rel = path.relative_to(repo).as_posix()
        if any(rel.startswith(x) or rel == x for x in ALLOW):
            continue
        try:
            text = path.read_text(encoding="utf-8")
        except (UnicodeDecodeError, OSError):
            continue
        for n, line in enumerate(text.splitlines(), 1):
            for rx, what in PATTERNS:
                if rx.search(line):
                    hits.append(f"{rel}:{n}: {what}: {line.strip()[:110]}")
    for d in OLD_DIMENSIONS:
        for f in (repo / "forge-mod/src/main/resources/data/dfcraft/dimension").glob(d + ".json"):
            hits.append(f"{f.relative_to(repo).as_posix()}: файл старого измерения")
    if hits:
        print("\n".join(hits))
        print(f"\nнайдено остатков: {len(hits)}")
        sys.exit(1)
    print("остатков старого мира не найдено (тип измерения grey_world у nazar_arena и серый фильтр Ди — не мир, оставлены)")


def cmd_wipe(a):
    world = Path(a.world).resolve()
    if not (world / "level.dat").is_file():
        sys.exit(f"{world} не похоже на папку мира (нет level.dat)")
    if (world / "session.lock").is_file() and not a.force:
        print("предупреждение: найден session.lock — убедитесь, что сервер остановлен (или добавьте --force)")
        sys.exit(2)
    targets = []
    for d in OLD_DIMENSIONS:
        for cand in (world / "dimensions" / "dfcraft" / d, world / f"DIM_dfcraft_{d}"):
            if cand.exists():
                targets.append(cand)
    if not targets:
        print("сохранённых данных старых измерений не найдено — ничего не делаю")
        return
    size = sum(f.stat().st_size for t in targets for f in t.rglob("*") if f.is_file())
    for t in targets:
        print(("удалю: " if a.yes else "[пробный запуск] удалил бы: ") + str(t))
    print(f"итого {size / 1048576:.1f} МБ")
    if not a.yes:
        print("добавьте --yes, чтобы выполнить")
        return
    if not a.no_backup:
        zpath = world.parent / f"abandoned_world_backup_{time.strftime('%Y%m%d_%H%M%S')}.zip"
        with zipfile.ZipFile(zpath, "w", zipfile.ZIP_DEFLATED) as z:
            for t in targets:
                for f in t.rglob("*"):
                    if f.is_file():
                        z.write(f, f.relative_to(world).as_posix())
        print("резервная копия:", zpath)
    for t in targets:
        shutil.rmtree(t)
    print("готово. Новый мир построится при ближайшем входе игрока в dfcraft:abandoned_world.")


def cmd_gen(_a):
    subprocess.check_call(["node", str(ROOT / "tools/abandoned_world/gen_map.mjs")], cwd=ROOT)
    subprocess.check_call([sys.executable, str(ROOT / "tools/abandoned_world/render_plan.py")], cwd=ROOT)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)
    p = sub.add_parser("apply"); p.add_argument("patch"); p.add_argument("--repo", default=str(ROOT)); p.set_defaults(fn=cmd_apply)
    p = sub.add_parser("audit"); p.add_argument("--repo", default=str(ROOT)); p.set_defaults(fn=cmd_audit)
    p = sub.add_parser("wipe-world"); p.add_argument("world"); p.add_argument("--yes", action="store_true")
    p.add_argument("--no-backup", action="store_true"); p.add_argument("--force", action="store_true"); p.set_defaults(fn=cmd_wipe)
    p = sub.add_parser("gen"); p.set_defaults(fn=cmd_gen)
    a = ap.parse_args()
    a.fn(a)


if __name__ == "__main__":
    main()
