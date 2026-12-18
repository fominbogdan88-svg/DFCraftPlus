#!/usr/bin/env python3
"""Обновить список команд в docs/COMMANDS.md.

Единственный источник правды — код: `PhoneNetwork.ACTIONS` (действия телефона, которые
принимает `/dfcraft <action>`) и регистрации Brigadier в `DfCommands`, `MamoService`,
`NazarArena`, `AbandonedWorld`, `TestCommands`, `SecretAdmin`.

Скрипт перезаписывает блок между маркерами `<!-- ACTIONS:BEGIN -->` и `<!-- ACTIONS:END -->`,
остальной документ (описания, админские команды) правится руками.

Запуск из корня репозитория:  python3 tools/gen_commands_doc.py
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
NETWORK = ROOT / "forge-mod/src/main/java/ru/dfcraft/PhoneNetwork.java"
DOC = ROOT / "docs/COMMANDS.md"

BEGIN = "<!-- ACTIONS:BEGIN -->"
END = "<!-- ACTIONS:END -->"

# Порядок и подписи групп; всё, что не попало ни в одну, уходит в «прочее».
GROUPS: list[tuple[str, str, str]] = [
    ("general", "Общие", ""),
    ("dota", "Dota 2", "dota"),
    ("tiktok", "TikTok", "tiktok"),
    ("youtube", "YouTube", "youtube"),
    ("spotify", "Spotify", "spotify"),
    ("shop", "Магазин и покупки", "shop"),
    ("delivery", "Доставка", "delivery"),
    ("math", "Репетитор", "math"),
    ("crypto", "Крипта", "crypto"),
    ("taxi", "Момо-такси", "taxi"),
    ("tg", "Telegram", "tg"),
    ("notif", "Уведомления", "notif"),
    ("upg", "Апгрейды", "upg"),
    ("surge", "Surge", "surge"),
    ("lipstick", "Lipstick", "lipstick"),
    ("stream", "Стрим", "stream"),
]


def read_actions() -> list[str]:
    src = NETWORK.read_text(encoding="utf-8")
    match = re.search(r"ACTIONS = java\.util\.Set\.of\((.*?)\);", src, re.S)
    if not match:
        raise SystemExit("не нашёл PhoneNetwork.ACTIONS — изменился код?")
    return re.findall(r'"([a-z0-9_]+)"', match.group(1))


def group_of(action: str) -> str:
    for key, _title, prefix in GROUPS:
        if key == "general":
            continue
        if action == prefix or action.startswith(prefix + "_"):
            return key
    return "general"


def render(actions: list[str]) -> str:
    lines: list[str] = []
    buckets: dict[str, list[str]] = {key: [] for key, _t, _p in GROUPS}
    buckets["other"] = []
    known = {key for key, _t, _p in GROUPS}
    for action in actions:
        key = group_of(action)
        (buckets[key] if key in known else buckets["other"]).append(action)
    for key, title, _prefix in GROUPS:
        items = buckets[key]
        if not items:
            continue
        lines.append(f"**{title}** ({len(items)})")
        lines.append("")
        lines.append("`" + "`, `".join(items) + "`")
        lines.append("")
    if buckets["other"]:
        lines.append(f"**Прочее** ({len(buckets['other'])})")
        lines.append("")
        lines.append("`" + "`, `".join(buckets["other"]) + "`")
        lines.append("")
    lines.append(f"Всего: **{len(actions)}** действий (считается по `PhoneNetwork.ACTIONS`).")
    return "\n".join(lines)


def main() -> int:
    actions = read_actions()
    body = render(actions)
    doc = DOC.read_text(encoding="utf-8")
    if BEGIN not in doc or END not in doc:
        print(f"в {DOC} нет маркеров {BEGIN} / {END}", file=sys.stderr)
        return 1
    head, rest = doc.split(BEGIN, 1)
    _old, tail = rest.split(END, 1)
    DOC.write_text(f"{head}{BEGIN}\n\n{body}\n\n{END}{tail}", encoding="utf-8")
    print(f"docs/COMMANDS.md: {len(actions)} действий")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
