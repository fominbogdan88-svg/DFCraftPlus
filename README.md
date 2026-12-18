# DFcraft — мод для Minecraft Forge 1.21.1

Экспериментальный мод про телефон, дофамин и «молодёжные» механики. Собирается в GitHub Actions;
**запуск в игре в песочнице не проверялся** — все проверки кода в отчётах помечены, что именно
проверено сборкой, а что требует прогона игры.

## Статус

- Сборка: `Build Forge mod` — артефакт `dfcraft-forge-1.21.1` в GitHub Actions.
- Smoke: `Forge server startup smoke` действительно запускает сервер, ждёт `Done (` и падает на
  фатальных ошибках в логе.
- Ресурсы: `tools/check_resources.py` проверяет JSON, ссылки моделей на текстуры, паритет `ru_ru`/`en_us`
  и файлы `sounds.json`.
- Аудит-правки: [CHANGELOG.md](CHANGELOG.md), отчёты по фазам — `REPORT_PHASE_0.md`, `REPORT_PHASE_1.md`,
  `REPORT_PHASE_2.md`, `REPORT_PHASE_3.md`.

## Сборка

```bash
cd forge-mod
./gradlew build          # jar в forge-mod/build/libs
```

Нужна Java 21 и доступ к репозиториям Forge/Mojang. Локальная сборка требует ~3 ГБ памяти
(`org.gradle.jvmargs=-Xmx3G`).

## Установка

Мод ставится и на сервер, и на клиент одной версии. Не используйте экспериментальные сборки на
важном мире без резервной копии.

## Администрирование

- `/dfcraft_admin` — доступ по op 2 или по UUID в `adminUuids` (конфиг сервера).
- Тестовые команды (`/dfcraft_admin test kit|all|spawn|arena|…`) **выключены по умолчанию**: включите
  `debugCommands=true` в `config/dfcraft-server.toml`. Они выдают предметы и спавнят сущности.
- Числа баланса и их диапазоны: [docs/BALANCE.md](docs/BALANCE.md).

## Возрастная маркировка и содержание

Мод содержит игровые отсылки к алкоголю («Водка Хаски»), вейпам (подики), психоактивным веществам
(«Искра», «Волна», «Чёрная»), приложение 18+ и полноэкранные предупреждения с вспышками.
Это игровая условность, а не модель реального поведения и не медицинская рекомендация.
Для чувствительных к вспышкам включите `reduceFlashes=true` в `config/dfcraft-client.toml`.

## Ассеты и лицензии

Происхождение текстур, звука и видео: [ASSETS_LICENSES.md](ASSETS_LICENSES.md). Часть файлов помечена
как требующая подтверждения прав — до публикации их нужно заменить или получить разрешение.

## Документы

- [docs/CONSTITUTION.md](docs/CONSTITUTION.md) — **конституция проекта**: инварианты, все системы,
  правила, что и как должно работать.
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — карта кода и правила.
- [docs/MECHANICS.md](docs/MECHANICS.md) — как работают механики сейчас.
- [docs/BALANCE.md](docs/BALANCE.md) — параметры конфига.
- [docs/COMMANDS.md](docs/COMMANDS.md) — полный список команд и действий телефона.
- [docs/COMPAT.md](docs/COMPAT.md) — совместимость (JEI/REI, OptiFine/Iris, клиент/сервер).
- [forge-mod/README.md](forge-mod/README.md) — детали по модулю (частично устарел, см. docs/).

Старый датапак-прототип удалён из корня и остаётся только в истории git.
