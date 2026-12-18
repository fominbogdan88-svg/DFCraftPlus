# Инструкция для ИИ-агента — пакет патчей P1–P8

Репозиторий `fominbogdan88-svg/DFCraftPlus`, ветка `main`. Мод Forge 1.21.1, Java 21.
Новая ветка: `arena/patch-p1-p8`. Патч-файлы лежат рядом с этим документом (раздел «Файлы»).

## 0. Правила (из `.github/copilot-instructions.md` и `docs/CONSTITUTION.md`)

1. Серверный код не трогает `net.minecraft.client.*`. Клиентский — только в `ru.dfcraft.client`.
2. Числа баланса — в `ServerConfig`. Тексты — через `Component.translatable` + `ru_ru`/`en_us`
   (в этом пакете часть строк литералами, как и в остальном коде; при желании вынесите).
3. **NBT-ключи не переименовывать.** Новый ключ только один: `guideBookGiven` (`DfKeys.GUIDE_BOOK_GIVEN`).
4. Игру в песочнице не запустить. Всё, что проверено только сборкой, помечайте `[CI]`, остальное — «в игре не проверено».
   **Патч писался без компиляции** (проверен лишь синтаксис парсером) — первым делом соберите.

## 1. Порядок работы

```bash
git checkout -b arena/patch-p1-p8 origin/main
git apply --index --3way dfcraftplus-p1-p8.patch          # всё сразу
# либо по одному: p1-companions.patch, p2-tutors.patch, p3-p4-taxi.patch, p5-squirrel.patch,
#                 p6-wave-kick.patch, p7-sandevistan.patch, p8-guide-book.patch, p9-docs.patch
cd forge-mod && ./gradlew build                            # Java 21, ~3 ГБ памяти
python3 ../tools/check_resources.py && python3 ../tools/check_actions.py
```

Если сборка падает — чините минимально, не меняя поведения. Вероятные места (написано «вслепую»):

| Файл | Что проверить |
|---|---|
| `SquirrelManEntity` | `Entity#broadcastToPlayer(ServerPlayer)` — сигнатура и `@Override`; `ServerLevel#sendParticles(ServerPlayer, T, boolean, …)`; `ClientboundGameEventPacket.GUARDIAN_ELDER_EFFECT` |
| `MomoTaxiEntity` | `canAddPassenger` (protected); `startRiding(entity, true)` не проверяет `canAddPassenger` — лимит мест держит `mobInteract` |
| `GuideBook` | `WrittenBookContent` конструктор `(Filterable<String>, String, int, List<Filterable<Component>>, boolean)`, пакет `net.minecraft.server.network.Filterable`; заголовок ≤ 32 символов |
| `SandevistanAfterimages` | `RenderLevelStageEvent.Stage.AFTER_ENTITIES`, `event.getCamera()`, `mc.renderBuffers().bufferSource()`; `EntityModel` поля `attackTime/riding/young` |
| `TestCommands` | тернарник `MOMO.create : KARINA.create` — тип `KarinaEntity`; `teleportTo(ServerLevel, …, Set.of(), …)` |

## 2. Что делает каждый патч и как это проверить

### P1 — Момо и Карина идут за РАЗНЫМИ игроками
- **Жалоба:** «Момо с Кариной дублируются на игроков, надо чтобы за одним шла Момо, за другим Карина».
- **Причина:** тестовые команды (`test all`, `test spawn karina|momo`) создавали новую пару для каждого, кто их запустил, а в обычной игре и Карина (случайный игрок), и Момо (победитель Батька) могли выбрать одного и того же человека.
- **Изменения:** `KarinaService` — `followTargetsOfKind`, `pickTargetAvoidingOther`, `rebalance` (+ слушатель входа); `MomoService` — после появления `rebalance`; `KarinaEntity.tickFollowing` — при потере цели выбирает «свободного» игрока; `TestCommands` — одна тестовая Карина и один Момо на сервер.
- **Проверка (2 игрока):** оба заходят → Карина идёт за одним. Победа над Батьком у второго → Момо идёт за вторым. `test all` у обоих → нет 4 спутников, а только 1 Карина + 1 Момо. Один игрок на сервере → оба за ним (единственный вариант).

### P2 — Репики звонят всем
- **Жалоба:** «задание от репиков только у одного, должно у двух или у всех».
- **Причина:** таймер звонка был у каждого игрока свой (`base + rand(60)`), без синхронизации.
- **Изменения:** `MathTutorService.startGroupCall` — срабатывание таймера у любого запускает `startCall` всем, у кого `skipReason == null`; таймеры выравниваются.
- **Проверка:** 2 игрока с зарядкой телефона → звонок у обоих одновременно, у каждого свой репик. Игрок без телефона/в креативе — пропущен, в логе `групповой звонок: … reason=…`.

### P3 — Такси вызывается где угодно
- `MomoTaxiService.request`: убраны `findSafeSurface` и проверка `|Δy| > 4`; новый `placeTaxiAnywhere` ищет свободную точку (шаг вперёд/в стороны/вверх), в крайнем случае — на игроке. Если игрок в транспорте — `stopRiding()`.
- **Проверка:** вызвать такси стоя на воде, в пещере, в воздухе (элитры), на склоне — всегда приезжает.

### P4 — Подсесть к другу в такси
- `MomoTaxiEntity`: `canAddPassenger` (2 места), `mobInteract` (ПКМ гостя при условии «владелец уже в машине и такси едет»), `ejectGuests` (arrive/failTrip/cancelRide/dismiss), медленное падение попутчику.
- **Проверка:** A заказал такси, B делает ПКМ → сидит справа; A отменяет/приезжает → оба высажены; B нажимает Shift в полёте → не разбивается.

### P5 — Белка видна и бьёт только одного
- `SquirrelManEntity`: `broadcastToPlayer` (сущность не отправляется другим игрокам), цель — только владелец, `doHurtTarget`/`hurt`/жёлуди — только владелец, `scare()` — `ClientboundGameEventPacket.GUARDIAN_ELDER_EFFECT` (лицо Древнего стража + звук, **без** эффекта усталости), исчезает при смерти/выходе владельца, частицы и звуки — только владельцу. `VodkaHuskyItem` — частица появления только ему.
- **Проверка (2 игрока):** пьёт A — B белку не видит, боссбара нет, урона нет; A получает удар и «морду» на экране, эффектов нет; A умер → белки нет.

### P6 — «Волна» выкидывала гостя
- **Причина (по коду, в игре не воспроизводилось):** телепорт-спам `connection.teleport` каждый тик в `FishTrip`/`BlackTrip` → залипший `clientIsFloating` → кик «Flying is not enabled» через 80 тиков. У хоста LAN `isFlightAllowed()==true`, поэтому у него работало.
- **Изменения:** новый `TripFreeze` (горизонтальный допуск 1,5 блока, пауза 10 тиков между телепортами, вертикаль не трогаем); `FishTrip`, `BlackTrip` его используют.
- **Проверка:** выделенный сервер, `allow-flight=false`, гость принимает «Волну» и «Чёрную», стоит 35 с на земле и в воздухе → в логе нет `kicked for floating`.
- Если кик остался — возьмите строку `Disconnecting …` из `logs/latest.log` сервера и ищите реальную причину (возможные кандидаты: `ServerboundMovePlayerPacket` слишком быстрый «moved too quickly», сетевая ошибка пакета `FishPacket`).

### P7 — Сандевистан
- **Жалобы:** нет остаточных изображений; другие игроки «странно замедляются».
- **Остаточные образы:** `SandevistanAfterimages` теперь рисует силуэты в `RenderLevelStageEvent.AFTER_ENTITIES`, а не внутри `RenderLivingEvent.Post` владельца (от первого лица игрока не рендерят — события не было). Силуэты хранят ссылку на сущность и рисуют её модель белой текстурой.
- **Модель (уже была, закреплена документацией):** активный владелец двигается, бьёт и оставляет след; все остальные в радиусе 40 блоков заморожены (`TimeStop`), включая игроков **без** чипа; игрок **с** чипом, нажав V, входит в сессию и двигается как владелец (лимит = остаток у владельца).
- **Про «странное замедление»:** в коде проекта замедления чужих игроков нет — только полная заморозка (`LivingTickEvent` отменяется) и после окончания у самого пользователя Slowness II 5 с. Если после патча замедление всё ещё видно — снимите видео и проверьте `TimeStopClient.onRenderLiving` (рендер замороженных с `partialTick=0`) и маркер `time_frozen` (длительность 10 тиков, перевыдача при `<4`).
- **Проверка:** A включает V → ему видны синие силуэты при беге (и от первого, и от третьего лица); B без чипа не может двигаться; C с чипом жмёт V и бегает; урон по замороженным проходит.

### P8 — Книга «для идиотов»
- `GuideBook` (выдача при первом входе, `/guide`), `DfKeys.GUIDE_BOOK_GIVEN`, регистрация в `DFcraft`. Текст в двух местах: `GuideBook.PAGES` и `docs/BOOK_FOR_IDIOTS.md` — править синхронно. Заголовок ≤ 32 символа.

### P9 — документация
- `docs/BOOK_FOR_IDIOTS.md`, этот файл, запись в `CHANGELOG.md`, исправлен §15 `docs/CONSTITUTION.md` (описывал старое «поле замедления» вместо остановки времени).

## 3. Что обязательно написать в PR

- По каждому патчу: `[CI]` (собралось/проверено скриптами) и «в игре не проверено».
- Запись `Fxx` в `CHANGELOG.md` на каждый пункт (уже добавлена одной секцией — разнесите, если принято иначе).

## 4. Короткий промт (вставить как есть)

```
Репозиторий fominbogdan88-svg/DFCraftPlus, main. Forge 1.21.1, Java 21. Прочитай docs/AGENT_PROMPT_PATCH_2.md и .github/copilot-instructions.md.
Ветка arena/patch-p1-p8. Примени dfcraftplus-p1-p8.patch (git apply --index --3way), собери ./gradlew build в forge-mod,
исправь ошибки компиляции минимально (список «вероятных мест» в доке), запусти tools/check_resources.py и tools/check_actions.py.
Не переименовывай NBT-ключи. Каждый патч P1..P9 — отдельный коммит. В PR отметь [CI] и «в игре не проверено».
Если кик «Волны» у гостя останется — запроси logs/latest.log сервера и найди реальную причину, не гадай.
```
