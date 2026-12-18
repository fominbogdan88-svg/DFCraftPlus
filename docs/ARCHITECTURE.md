# Архитектура мода DFCraftPlus

## Где что лежит

| Слой | Пакет/файл | Ответственность |
|---|---|---|
| Регистрация | `DFcraft`, `ModItems`, `ModBlocks`, `ModEntities` | предметы и вкладка (`DFcraft`), предметы-классы (`ModItems`), блоки с BlockItem-ами (`ModBlocks`), типы сущностей (`ModEntities`) |
| Сервисы игрока | `PlayerTickService`, `PodikService`, `ChatService`, `DfCommands` | тик игрока, подики и дым, чаты телефона, регистрация команд; `DFcraft` держит только `@SubscribeEvent`-обёртки |
| Состояние игрока | `DFcraft.state(player)` → NBT-тег `DFcraftState` | сотни строковых ключей; версия схемы в `StateSchema` (F12) |
| Сеть | `PhoneNetwork` | канал `dfcraft:phone`: `Action` (клиент→сервер), `State`/`ExtraState` (сервер→клиент); rate-limit и белый список действий, dirty-sync |
| Телефон-UI | `client.PhoneScreen`, `client.PhoneAppsService` | экраны и обработчики приложений |
| Системы | `NutritionSystem`, `ProteinSystem`, `FatSystem`, `YouthSystems`, `MomoTaxiService`, `MathTutorService`, `DanilaService`, `KarinaService`, `SandevistanService` | еда/питание, молодёжные механики, сервисы |
| Миры | `AbandonedWorld`, `NazarArena`, `NazarDachaBuilder`, `PlotAllocator` | изолированные участки: смещение по UUID, строительство, правила |
| Видео/звук | `client.VideoFeed`, `client.DotaVideoPlayer`, `client.SpotifyPlayer`, `client.VideoAudioPlayer` | локальные файлы через ffmpeg/ffplay + OpenAL, DynamicTexture; клипы из ресурсов делятся по `category`, лента берёт только свою (`BundledVideos.forFeed`) |
| Ди и NPC | `DiRelapse`, `DiSummon`, `DiThunder`, `NpcDialogGate` | ложное излечение и рецидив, ритуальный призыв Ди, молния только после отказа, шлюз реплик NPC (`begin`/`say`/`schedule`/`finish`) |
| Заброшенные земли | `AbandonedLands`, `LandsSpawn`, `CryptEntrance`, `client.LandsFog` | три деревни (SavedData `dfcraft_lands`), спавн и респавн, вход в склеп под алтарём, туман |
| Галлюцинации | `DrugTripFx` и `FishTrip`/`client.FishCamera` | клиентские эффекты препаратов и «я рыба»; сервер только шлёт `DrugTripPacket`/`FishPacket` |
| Траки | `TraksGuard`, `client.TraksSoundFilter` | признак «в траках» и глушение страшных звуков |
| Доступ | `OwnerAccess`, `SecretAdmin`, `TestCommands`, `AdminCheats` | только флаг `SECRET_ADMIN`; скрытая разблокировка не регистрируется в Brigadier |
| Конфиг | `ServerConfig` (сервер), `ClientConfig` (клиент) | баланс и доступность |

## Правила, которых придерживается код

- Серверные классы не импортируют `net.minecraft.client.*`; клиентский код — только в `ru.dfcraft.client`
  и подключается через `DistExecutor`/`@EventBusSubscriber(Dist.CLIENT)`.
- Все числа баланса — в `ServerConfig` с `defineInRange` (минимум 1 для тиков/секунд).
- Тексты для игрока — `Component.translatable` с ключами в `ru_ru.json` и `en_us.json` (F14: все
  клиентские `Component.literal` с русским текстом переведены). Строки, которые сервер кладёт в
  состояние как обычный текст (`message()`, `putString`), намеренно не переводятся: `getString()`
  резолвит язык сервера, и все игроки получили бы английский.
- Идентификаторы предметов/блоков/сущностей и ключи NBT не переименовываются без миграции
  (`StateSchema`).

## Известные долги

- F23 сделано: `DFcraft.java` 2715 → 1964 строк. Вынесены `ModItems`, `ModBlocks`, `ModEntities`,
  `PlayerTickService`, `PodikService`, `ChatService`, `DfCommands`. Отдельного `ModEffects` не нужно:
  единственный реестр эффектов — `SandevistanService.EFFECTS`, он уже вне `DFcraft`. Осталось
  (не блокирует): сами `@SubscribeEvent`-обработчики (`login`, `logout`, `respawn`, `food`, `crafted`
  и т.п.) по-прежнему в `DFcraft` — их перенос требует смены регистрации подписчика, делать отдельным
  шагом с проверкой.
- F12: имена ключей состояния — строки; вынос в `DfKeys` не сделан.
- F13: участки арены/Серого мира не удаляются автоматически (генерация блоков требует отдельного
  дизайна).

