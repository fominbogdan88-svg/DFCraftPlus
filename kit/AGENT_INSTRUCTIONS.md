# Sandevistan Kit — инструкция для агента (DFCraftPlus, Forge 1.21.1, Java 21)

Цель: заменить временные плейсхолдеры Сандевистана на готовые текстуры, добавить позвоночный
имплант на спину игрока, послеобразы и набор из 6 способностей. Код проекта на русском — комментарии и
сообщения игроку тоже на русском.

## 0. Что уже есть в репозитории (не ломать)
- `SandevistanItem` (слот нагрудника), `SandevistanService` (V / `/sandevistan`, 10 с, перезарядка 45 с,
  эффект `dfcraft:sandevistan`, привязка к слоту, поле времени для игроков, падение).
- Клиент: `SandevistanClient` (клавиша V, HUD), `SandevistanBackLayer` + `SandevistanBackModel` (слой на спине).
- Ресурсы: `textures/item/sandevistan.png`, `textures/mob_effect/sandevistan.png`,
  `textures/entity/sandevistan_back.png` и `_glow.png`, `models/item/sandevistan.json`, lang ru_ru/en_us.

### Найденные проблемы старой версии (исправлены в ките)
1. Бокс спины был по Y от −10 до 0 — **над** телом (тело в системе part `body` занимает Y 0..12). Теперь спина по Y 0..24 в удвоенных единицах.
2. `LayerDefinition.create(mesh, 32, 16)` при PNG 64×32 → искажённые UV. Теперь 64×64 и PNG 64×64.
3. Слой не масштабировался, текстура была 7×10 пикселей. Теперь модель в «удвоенных единицах» + `scale(0.5)`.
4. Поле времени замедляло только игроков (`lvl.players()`), мобы не замедлялись.
5. Стрелки замедлялись экспоненциально (`×0.8` каждые 4 тика → почти остановка). Теперь ограничение максимальной скорости.

## 1. Установка (один раз)
```bash
# из корня репозитория, после распаковки архива sandevistan-kit.zip поверх него
python kit/install_kit.py --check     # только проверка
python kit/install_kit.py             # патч lang + регистрация SandevistanAbilities
cd forge-mod && ./gradlew build       # Java 21
```
Архив уже содержит файлы по правильным путям. **Перезаписываются** (старые копии в `.sandevistan-backup/` создаются только для файлов, которые правит скрипт, остальное — через git):
- `forge-mod/src/main/resources/assets/dfcraft/textures/item/sandevistan.png` (16×16)
- `.../textures/mob_effect/sandevistan.png` (18×18)
- `.../textures/entity/sandevistan_back.png` и `sandevistan_back_glow.png` (**64×64**, было 64×32)
- `.../textures/gui/sandevistan/{time_dilation,afterimage,overclock,kinetic_strike,kill_extend,overload}.png` (16×16, новые)
- `.../java/ru/dfcraft/client/SandevistanBackModel.java`, `SandevistanBackLayer.java`, `SandevistanClient.java`
- **Новые:** `.../java/ru/dfcraft/SandevistanAbilities.java`, `.../client/SandevistanAfterimages.java`

## 2. Если установщик не нашёл строку регистрации
В `DFcraft.java` рядом с `MinecraftForge.EVENT_BUS.register(new SandevistanService());` добавить:
```java
MinecraftForge.EVENT_BUS.register(new SandevistanAbilities());
```
`SandevistanAfterimages` и `SandevistanClient` регистрируются сами через `@Mod.EventBusSubscriber` — ничего добавлять не нужно.

## 3. Модель спины — как устроена (менять осторожно)
| Часть | Размер (w×h×d) | UV (u,v) | Где на спине |
|---|---|---|---|
| Шея | 8×3×2 | 0,0 | y 0..3 |
| Позвонок ×4 | 6×4×3 | 0,6 | y = 3 + 5·i |
| Крылья ×4 | 12×2×2 | 0,18 | y + 1 |
| Болты ×8 | 2×2×1 | 0,23 | по бокам, z 6..7 |
| Соединители ×3 | 3×1×2 | 0,14 | между позвонками |
| Шар | 3×2×3 | 0,27 | y 22..24 |

- Единицы удвоенные: 1 единица = 1/32 блока; слой делает `poseStack.scale(0.5F)` после `body.translateAndRotate`.
- Спина игрока = плоскость z = +4. Весь «рюкзак» сдвинут `PartPose.offset(0,0,0.6)` — чтобы не мигать внутри слоя куртки (z = 4.5).
- Задняя грань бокса в PNG = регион `(u + 2d + w, v + d)` размером `w×h`. Пример: у позвонка (12,9) 6×4.
- Светящиеся пиксели лежат в `sandevistan_back_glow.png` по тем же координатам. Слой рисует их `RenderType.eyes` с тоном: покой — тусклый зелёный, активен — яркий бирюзовый с пульсацией.
- Если меняете размеры боксов — синхронно правьте PNG (иначе UV поедут). Генератор текстур: `node kit/gen-textures.mjs` из корня репозитория (перезапишет PNG).

## 4. Способности (баланс — константы вверху `SandevistanAbilities`)
| # | Имя | Иконка | Реализация |
|---|---|---|---|
| 1 | Дилатация времени | `time_dilation` | Медлительность IV всем `LivingEntity` кроме владельца в радиусе 24 (каждые 4 тика); чужие снаряды ограничены 0.35 бл/тик |
| 2 | Послеобразы | `afterimage` | Клиент: `SandevistanAfterimages`, силуэт каждые 2 тика, 14 тиков жизни, бирюзовый → зелёный |
| 3 | Нейроразгон | `overclock` | Уже в `SandevistanService`: скорость, атака, шаг, −6 урона от падения |
| 4 | Кинетический удар | `kinetic_strike` | `LivingHurtEvent`: ближний урон × (1 + min(0.6, скорость·1.5)) |
| 5 | Жатва | `kill_extend` | `LivingDeathEvent`: +2 с за убийство, потолок остатка 16 с |
| 6 | Перегрузка | `overload` | «Жар»: +1 за активацию (сброс через 5 мин). С 3 — тошнота после отката, с 4 — урон (никогда не убивает) |

Иконки отображаются в HUD над шкалой (`SandevistanClient`): активны — яркие, откат — тусклые; «Перегрузка» горит только в откате.

## 5. Чек-лист проверки (локально, клиент Forge 1.21.1)
1. `./gradlew build` — без ошибок. Если API отличается (Forge 52.x): сверить `EntityRenderersEvent.AddLayers#getSkins/getPlayerSkin/getEntityModels`, `RenderPlayerEvent.Post#getPartialTick`, `GuiGraphics#blit`, `RenderType.eyes`.
2. `/give @s dfcraft:sandevistan`, надеть в слот нагрудника → на спине виден позвоночник, шея под затылком, 4 позвонка вдоль спины, светятся тусклым зелёным.
3. Присесть и повернуться — спина следует за телом. Надеть куртку-слой скина — спина не мерцает.
4. F5: вид сзади и сбоку; у slim-скина (Alex) тоже есть слой.
5. Нажать V: свечение становится бирюзовым и пульсирует, за игроком тянутся силуэты, мобы рядом замедлены, стрелы летят медленно.
6. Убить моба в активном режиме: над хотбаром «⚡ +2 с».
7. Включить 4 раза за 5 минут: сообщения о жаре, тошнота, урон при откате (HP не падает ниже 1).
8. Мультиплеер: второй игрок видит и спину, и послеобразы (всё считается по `hasSand`, который синхронизируется эффектом).

## 6. Если что-то не так
- Спина «летает» над телом → проверьте, что `PartPose.offset` и Y-координаты не изменены, а `scale(0.5F)` на месте.
- Текстура размазана → в `LayerDefinition.create(mesh, 64, 64)` числа должны совпадать с размером PNG.
- Нет свечения в тёмной пещере → слой должен использовать `RenderType.eyes` и `packedLight = 0xF000F0`.
- Силуэты чёрные/в скине → в ванили нет `textures/misc/white.png`: замените на собственный белый 1×1 PNG в ресурсах мода.
- Нет иконок в HUD → пути `textures/gui/sandevistan/<name>.png`, размер строго 16×16, `blit(..., 16, 16, 16, 16)`.
- Не коммитьте `.sandevistan-backup/` (добавьте в `.gitignore`).
