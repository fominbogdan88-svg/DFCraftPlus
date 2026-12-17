# Отчёт v2

Батч правок v2 применён к ветке `arena/4a9acd3c-dfcraftplus` с адаптацией под фактический API
Forge 52.1.2 / Minecraft 1.21.1. Патч пришёл только текстом (файла `dfcraftplus-v2.patch` в
рабочей папке нет), поэтому каждый хунк переносился вручную, а хунки-дубли уже сделанных
фиксов компиляции пропущены.

## Что вошло

| Блок | Реализация |
| --- | --- |
| Кликер → ритм-игра | 120 BPM (`BEAT_MS = 500`), окна ≤90 мс `PERFECT` ×3, ≤170 мс `В РИТМ` ×2, мимо ×1, комбо до 30; видимая дорожка с маркерами и линией удара в `PhoneScreen.drawClickerRhythm` |
| `PhoneVault` | новый класс: ценность по редкости/стаку/зачарованиям, `VALUE_PER_DOPAMINE = 8`, `VAULT_CAP = 100_000`, `WITHDRAW_PORTION = 20`, `forbidden()` (телефон, сандевистан, шалкеры) |
| Сейф в телефоне | плитка «Сейф», список слотов инвентаря, `⇉` = весь стак, кнопка «Забрать 20% → дофамин» |
| Протокол | `PhoneNetwork.ExtraState` + `flags`/`vault`, `networkProtocolVersion(21)` |
| Telegram | страница `tg`: `tg_call_danila` → `DanilaService.call`, `tg_call_karina` → новый `KarinaService.callTo` |
| Сандевистан | `DURATION 20*15`, `COOLDOWN 20*35`, `TIME_FIELD_RADIUS 28`, атрибуты (скорость ×2.2, attack speed +5, урон ×1.0, step 0.6, safe_fall 12, jump 0.25), подкласс `SandEffect`, замедление всех `LivingEntity` + гашение снарядов |
| Призраки | новый `SandevistanGhosts` — 6 затухающих копий игрока в `RenderLevelStageEvent.AFTER_ENTITIES` |
| Аудио | новый `SandevistanSlowAudio` (×0.55 на все каналы, восстановление после эффекта) + пинч в `SpotifyPlayer`/`VideoAudioPlayer` |
| Гелик | новые `GelikModel`/`GelikRenderer`, текстура `textures/entity/gelik.png` (полосы: кузов/стекло/хром/крылья/шины/фары), самокат — стоя (`shouldRiderSit = false`, поза `+0.12`) |
| Радио | выключено в `AbstractCarEntity`, `SportsCarEntity`, `MomoTaxiEntity`; `CarClientController.RADIO_KEY` убран из регистрации |
| Броня для толстяков | `FatSystem.FAT_MODEL_ID = 7421` + `CustomModelData` на перешитых нагрудниках, `isFatFit()`, 6 моделей `dfcraft:item/fat_*_chestplate`, 6 переопределений ванильных `*_chestplate.json`, `BellyLayer.ARMOR_LAYER` + текстура `item/fat_overlay.png` |
| HUD | `NutritionHud` переписан: K⁺/Белок в левом верхнем углу, сегментированные пиксельные полосы |
| Видео | `BundledVideos` читает `videos/index.json` (категория/название/кадры/fps), добавлены `forCategory()`, `categories()`; `tools/add_video.py` собирает zip и обновляет индекс |
| Данила | `isPickable = true`, больше не исчезает без машины, `DanilaService.tick` идёт по снимку списка с try/catch на сущность |
| Прочее | пердёж кроссовок `YouthSystems.fart()` при приземлении после air-jump, плакат Октапуса убран из creative-таба и worldgen, Сандевистан добавлен в таб, дешевле крафт (`GDG/RSR/GEG`) |

## Пропущено как дубли уже сделанных фиксов

`SoundSource` в `talk()`/`startBrewing()`/`startDanila()`, `sp` вместо `player`,
`refreshDay`/`podsBrewedToday`, публичные `read`/`addAdditionalSaveData`, `isPickable` у Данилы
(базовый фикс), `*_CONCRETE_STAIRS` у `NazarDachaBuilder`, тестовые `sendSuccess`,
FQN-правки `SandevistanBackLayer`, а также дефектные вставки `if (true) return;` /
`if (false && ...)` в автомобилях — они сведены к минимальным guard-строкам с комментарием.

## Ресурсы

`gelik.png` (256×256) и `fat_overlay.png` (16×16) нарисованы заново по той же раскладке полос —
бинарники из текста патча восстановить нельзя. Zip-видео не добавлялись: индекс пуст и
подхватывает встроенный список клипов.

## Открытые вопросы

1. Взрыв белка оставляет `player.hurt(..., 1000.0f)` — игрок гарантированно умирает; нужно решить,
   оставляем ли летальный исход.
2. `INITIAL_POTASSIUM_MG = 2500` отменяет прежнюю логику «новый игрок толстый» — уточнить баланс.
