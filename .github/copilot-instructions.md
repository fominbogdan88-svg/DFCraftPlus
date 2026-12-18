# Инструкции для GitHub Copilot — DFCraftPlus

Проект: мод Minecraft **Forge 1.21.1** (Java 21, ForgeGradle 6, официальные маппинги), каталог `forge-mod/`.
Пакет `ru.dfcraft`; клиентский код — только в `ru.dfcraft.client`.

## Жёсткие правила
1. Серверный код не импортирует `net.minecraft.client.*`. Клиентские вызовы из общих классов — только
   через `DistExecutor.unsafeRunWhenOn` / `@Mod.EventBusSubscriber(value = Dist.CLIENT)`.
2. Сервер авторитетен: всё, что пришло из пакета `PhoneNetwork.Action`, считается недоверенным
   (проверка расстояния, владельца, кулдауна, лимита). Новые действия добавляются в `PhoneNetwork.ACTIONS`.
3. Любое начисление HC / дофамина должно проходить через общие лимиты: `PhoneAppsService.reserveHourlyHc`,
   `DFcraft.addToleratedDopamine`, `YouthSystems.addHypeCoins`. Прямой `putInt(HYPE_COINS, …)` без лимита — баг.
4. Ключи NBT не переименовывать без шага миграции в `StateSchema` (поднять `CURRENT`).
5. Числа баланса — только в `ServerConfig` (`defineInRange`, минимум 1 для тиков/секунд) + строка в `docs/BALANCE.md`.
6. Тексты игроку — `Component.translatable` + ключи в `ru_ru.json` **и** `en_us.json`
   (`python3 tools/check_resources.py` должен давать 0 ошибок).
7. Не использовать `System.currentTimeMillis()` для игровой логики, которая должна идти в игровом времени
   (используйте `level.getGameTime()`); wall-clock допустим только для анти-спам кулдаунов.
8. Ничего не запускается в игре в песочнице: в отчёте помечайте `[CI]` (сборка) и «в игре не проверено».
9. Один пункт аудита = один коммит + запись в `CHANGELOG.md` (формат `Fxx`).

## Проверка
- `cd forge-mod && ./gradlew build` (Java 21, ~3 ГБ памяти).
- `python3 tools/check_resources.py`.
- `python3 tools/check_actions.py` (проводка действий телефона: клиент → `ACTIONS` → серверный `case` → доки).
- Сервер-смоук: workflow `Forge server startup smoke`.

## Актуальная задача (см. docs/AGENT_PROMPT.md)
Патч `dfcraftplus-latest-pr.patch` на базе PR #7: гром у Ди, фильтр после «Свободы», наркота с эффектами (`DrugFx`), арбуз ножницами (`MelonShears`),
Момо-гелик с тонированными стёклами и крыльями, удаление старых машин, серые «траки» (Balenciaga Track). Ассеты гелика/траков генерируются
`forge-mod/tools/gen_assets.py` (нужен Pillow) — не правь `GelikModel.java`/`SneakerArmorModel.java` руками.
