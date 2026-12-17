# Архитектура мода DFCraftPlus

## Где что лежит

| Слой | Пакет/файл | Ответственность |
|---|---|---|
| Регистрация | `ru.dfcraft.DFcraft` | предметы, блоки, сущности, эффекты, вкладка, команды, тик игрока — исторически всё в одном классе (~2700 строк, см. F23) |
| Состояние игрока | `DFcraft.state(player)` → NBT-тег `DFcraftState` | сотни строковых ключей; версия схемы в `StateSchema` (F12) |
| Сеть | `PhoneNetwork` | канал `dfcraft:phone`: `Action` (клиент→сервер), `State`/`ExtraState` (сервер→клиент); rate-limit и белый список действий, dirty-sync |
| Телефон-UI | `client.PhoneScreen`, `client.PhoneAppsService` | экраны и обработчики приложений |
| Системы | `NutritionSystem`, `ProteinSystem`, `FatSystem`, `YouthSystems`, `MomoTaxiService`, `MathTutorService`, `DanilaService`, `KarinaService`, `SandevistanService` | еда/питание, молодёжные механики, сервисы |
| Миры | `GreyWorld`, `NazarArena`, `NazarDachaBuilder`, `PlotAllocator` | изолированные участки: смещение по UUID, строительство, правила |
| Видео/звук | `client.VideoFeed`, `client.DotaVideoPlayer`, `client.SpotifyPlayer`, `client.VideoAudioPlayer` | локальные файлы через ffmpeg/ffplay + OpenAL, DynamicTexture |
| Доступ | `OwnerAccess`, `TestCommands` | op 2 / `adminUuids`; тестовые команды только при `debugCommands=true` |
| Конфиг | `ServerConfig` (сервер), `ClientConfig` (клиент) | баланс и доступность |

## Правила, которых придерживается код

- Серверные классы не импортируют `net.minecraft.client.*`; клиентский код — только в `ru.dfcraft.client`
  и подключается через `DistExecutor`/`@EventBusSubscriber(Dist.CLIENT)`.
- Все числа баланса — в `ServerConfig` с `defineInRange` (минимум 1 для тиков/секунд).
- Тексты — `Component.translatable` с ключами в `ru_ru.json` и `en_us.json` (перевод начат, см. F14).
- Идентификаторы предметов/блоков/сущностей и ключи NBT не переименовываются без миграции
  (`StateSchema`).

## Известные долги

- F23: `DFcraft.java` — «божественный класс»; план разбиения: `ModItems`, `ModBlocks`, `ModEntities`,
  `ModEffects`, `PlayerTickService`, `PodikService`, `ChatService`, `DfCommands`, шаг = перенос без
  изменения логики + зелёная сборка.
- F12: имена ключей состояния — строки; вынос в `DfKeys` не сделан.
- F13: участки арены/Серого мира не удаляются автоматически (генерация блоков требует отдельного
  дизайна).
