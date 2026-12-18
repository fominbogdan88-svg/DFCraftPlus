# Инструкция для ИИ-агента (Copilot / Cursor / Claude Code)

Цель: перенести исправления в `fominbogdan88-svg/DFCraftPlus` без потерь.

## Вариант A (лучший, без потерь): применить патч
```bash
git checkout -b fixes/ui-danila-gelik-sneakers
git apply --index --3way dfcraftplus-fixes.patch   # патч бинарный (PNG внутри)
cd forge-mod && ./gradlew build                    # Java 21
git commit -am "Fix phone routing, Danila crash, new Gelik/sneakers/squirrel, remove ringtones"
```
Если `git apply` ругается на конфликты — не теряйте изменения: откройте `FIXES_2026.md`
и перенесите каждую правку вручную (таблица ссылается на файл и причину).

## Вариант B: копировать файлы
Распакуйте `dfcraftplus-fixes-files.zip` в корень репозитория с заменой. Затем при желании
перегенерируйте ассеты: `pip install pillow && python forge-mod/tools/gen_assets.py`
(`GelikModel.java`, `SneakerArmorModel.java` и PNG создаются генератором — правьте генератор, а не кубы).

## Через Copilot
В Copilot Chat (agent mode) приложите `dfcraftplus-fixes.patch` и `FIXES_2026.md` и дайте промпт:
> Примени патч из dfcraftplus-fixes.patch к репозиторию. Не меняй логику вне патча. Затем выполни
> `cd forge-mod && ./gradlew build` и исправь ошибки компиляции, не откатывая изменения из FIXES_2026.md.

## Проверка после сборки (чек-лист)
1. Телефон → Telegram: «Позвонить Даниле» → сообщение «Данил уже выезжает», через ~6 с он появляется БЕЗ вылета.
2. Telegram: нет фейковых строк, кнопка «Чат: Дабл Воппер →».
3. Темы: нет рингтонов. Дом: при играющей музыке кнопка «■ Стоп» вверху, «Сейф» не перекрыт.
4. `/dfcraft help`, `/df status`, `/dfcraft call karina`, `/podik danila`, `/mamo status`.
5. Выпить Водку «Хаски»: белка подбегает и бьёт, кидает жёлуди.
6. Надеть «Траки Назара»: 3D-кроссовки, зелёная вонь, соседи слабеют.
7. Ребёнок: после шаурмы — затемнение у обоих игроков.
8. Такси Момо: Гелик, крылья машут, пока едет/в нём сидят.

## Если вылет повторится
Пришлите `logs/latest.log` и файл из `crash-reports/` — TLauncher-окно «Не удалось запустить мод-пак» причину не показывает.
