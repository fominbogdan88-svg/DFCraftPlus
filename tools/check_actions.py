#!/usr/bin/env python3
"""Статическая проверка проводки действий телефона: клиент -> сеть -> серверный обработчик.

Зачем: действие, которое клиент отправляет, но которого нет в `PhoneNetwork.ACTIONS`,
тихо отбрасывается сервером (кнопка «не работает»); действие из `ACTIONS` без обработчика —
«проглоченный» клик; дубликат строки в `Set.of` роняет игру прямо в статическом инициализаторе.
Все три класса ошибок не ловятся компилятором, зато ловятся здесь — без Minecraft и JDK.

Запуск из корня репозитория:  python3 tools/check_actions.py
Код возврата 1 при ошибках, 0 если только предупреждения.
"""
from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "forge-mod/src/main/java/ru/dfcraft"
NETWORK = SRC / "PhoneNetwork.java"
DOC = ROOT / "docs/COMMANDS.md"

# Файлы, где живут серверные обработчики действий.
HANDLER_FILES = [
    "PhoneNetwork.java",
    "DFcraft.java",
    "YouthSystems.java",
    "PhoneAppsService.java",
    "AdminCheats.java",
    "MathTutorService.java",
    "MomoTaxiService.java",
]

errors: list[str] = []
warnings: list[str] = []

ACTION_RE = re.compile(r'"([a-z][a-z0-9_]{1,31})"')


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def parse_actions() -> list[str]:
    """Строки `PhoneNetwork.ACTIONS` в порядке объявления (дубликаты сохраняются)."""
    text = read(NETWORK)
    start = text.find("Set.of(", text.find("ACTIONS ="))
    if start < 0:
        errors.append("PhoneNetwork: не найден блок ACTIONS = Set.of(...)")
        return []
    depth, i, end = 0, start, -1
    while i < len(text):
        if text[i] == "(":
            depth += 1
        elif text[i] == ")":
            depth -= 1
            if depth == 0:
                end = i
                break
        i += 1
    if end < 0:
        errors.append("PhoneNetwork: не закрывается скобка в ACTIONS")
        return []
    return ACTION_RE.findall(text[start:end])


def parse_prefixes() -> list[str]:
    text = read(NETWORK)
    m = re.search(r"ACTION_PREFIXES\s*=\s*\{(.*?)\};", text, re.S)
    if not m:
        warnings.append("PhoneNetwork: не найден ACTION_PREFIXES")
        return []
    return ACTION_RE.findall(m.group(1))


def parse_handlers() -> tuple[set[str], set[str]]:
    """Метки case + сравнения action.equals(...) и префиксы action.startsWith(...)."""
    labels: set[str] = set()
    prefixes: set[str] = set()
    for name in HANDLER_FILES:
        path = SRC / name
        if not path.exists():
            warnings.append(f"нет файла обработчика: {name}")
            continue
        text = read(path)
        # case "a" -> / case "a", "b" -> (мульти-метки)
        for group in re.findall(r'case\s+((?:"[a-z][a-z0-9_]*"\s*,\s*)*"[a-z][a-z0-9_]*")\s*(?:->|:)', text):
            labels.update(re.findall(r'"([a-z][a-z0-9_]*)"', group))
        labels.update(re.findall(r'(?:action|act)\s*\.\s*equals\("([a-z][a-z0-9_]*)"\)', text))
        prefixes.update(re.findall(r'(?:action|act)\s*\.\s*startsWith\("([a-z][a-z0-9_]*)"\)', text))
    return labels, prefixes


def parse_pages() -> set[str]:
    """Страницы телефона, которые открываются только на клиенте (навигация, не действие)."""
    pages: set[str] = set()
    for path in sorted((SRC / "client").glob("PhoneScreen*.java")):
        text = read(path)
        pages.update(re.findall(r'\bgo\("([a-z][a-z0-9_]*)"', text))
        pages.update(re.findall(r'page\s*\.\s*equals\("([a-z][a-z0-9_]*)"\)', text))
        pages.update(re.findall(r'case "([a-z][a-z0-9_]*)"', text))
    return pages


def parse_client_sends() -> set[str]:
    sent: set[str] = set()
    for path in sorted((SRC / "client").glob("*.java")):
        text = read(path)
        sent.update(re.findall(r'\bsend\("([a-z][a-z0-9_]*)"', text))
        sent.update(re.findall(r'PhoneNetwork\.send\("([a-z][a-z0-9_]*)"', text))
    return sent


def parse_docs() -> set[str]:
    text = read(DOC)
    m = re.search(r"<!-- ACTIONS:BEGIN -->(.*?)<!-- ACTIONS:END -->", text, re.S)
    if not m:
        warnings.append("docs/COMMANDS.md: нет блока ACTIONS:BEGIN/END")
        return set()
    return set(re.findall(r'`([a-z][a-z0-9_]{1,31})`', m.group(1)))


def known(action: str, actions: set[str], prefixes: list[str]) -> bool:
    return action in actions or any(action.startswith(p) for p in prefixes)


def main() -> int:
    declared = parse_actions()
    actions = set(declared)
    prefixes = parse_prefixes()
    labels, handler_prefixes = parse_handlers()
    prefixes = prefixes + sorted(handler_prefixes - set(prefixes))
    sends = parse_client_sends()
    pages = parse_pages()

    # 1. Дубликат в Set.of роняет игру при инициализации класса.
    seen: set[str] = set()
    for action in declared:
        if action in seen:
            errors.append(f"PhoneNetwork.ACTIONS: дубликат \"{action}\" — Set.of бросит исключение при загрузке класса")
        seen.add(action)

    # 2. Клиент отправляет действие, которого сервер не знает -> клик уходит в пустоту.
    for action in sorted(sends):
        if not known(action, actions, prefixes):
            errors.append(f"client: send(\"{action}\") — действия нет в PhoneNetwork.ACTIONS, сервер его отбросит")

    # 3. Информационно: что в ACTIONS не имеет явной метки обработчика (часть разрешается
    #    через реестр предметов/NPC по id, поэтому это не ошибка — печатается только с --verbose).
    unmarked = []
    for action in sorted(actions):
        if action in labels or action in pages or action in {"sync", "cancel", "dismiss_status"}:
            continue
        if any(action.startswith(p) for p in handler_prefixes):
            continue
        unmarked.append(action)

    # 4. Обработчик есть, но действие не объявлено: доступно только через /dfcraft, но не с телефона.
    for action in sorted(labels):
        if known(action, actions, prefixes):
            continue
        warnings.append(f"обработчик \"{action}\" не объявлен в ACTIONS — с телефона недостижим (только /dfcraft)")

    # 5. Доки расходятся с кодом (перегенерация: python3 tools/gen_commands_doc.py).
    docs = parse_docs()
    if docs:
        missing = sorted(actions - docs)
        extra = sorted(docs - actions)
        if missing:
            errors.append(f"docs/COMMANDS.md: нет действий {missing} — запустите tools/gen_commands_doc.py")
        if extra:
            errors.append(f"docs/COMMANDS.md: лишние действия {extra} (удалены из кода?) — запустите tools/gen_commands_doc.py")

    print(f"действий в ACTIONS: {len(declared)} (уникальных {len(actions)}), префиксов: {len(prefixes)}")
    print(f"меток обработчиков: {len(labels)}, страниц телефона: {len(pages)}, "
          f"действий из клиента: {len(sends)}, в доке: {len(docs)}")
    if "--verbose" in sys.argv:
        print(f"INFO  без явной метки обработчика ({len(unmarked)}): {' '.join(unmarked)}")
    for w in warnings:
        print(f"WARN  {w}")
    for e in errors:
        print(f"ERROR {e}")
    if errors:
        print(f"\n{len(errors)} ошибок, {len(warnings)} предупреждений")
        return 1
    print(f"\nошибок нет, предупреждений: {len(warnings)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
