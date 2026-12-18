# Команды DFCraftPlus

Полный список команд мода (Forge 1.21.1). Часть команд доступна всем, часть — только владельцу
после скрытой разблокировки (`/traxbatka <код>`), одна команда вообще не регистрируется в Brigadier
и перехватывается вручную.

Список действий телефона (`/dfcraft <action>`) генерируется из кода:
`python3 tools/gen_commands_doc.py` (источник — `PhoneNetwork.ACTIONS`). Остальное правится руками.

## Обычные команды

| Команда | Что делает |
|---|---|
| `/dfcraft` | подсказка «мод загружен» + как открыть телефон |
| `/dfcraft help` | краткая справка по командам (ключ `dfcraft.help.commands`) |
| `/dfcraft status` | дофамин в процентах, зависимость (если шкала открыта) |
| `/dfcraft call danila` | позвонить Данилу (то же, что кнопка в Telegram) |
| `/dfcraft call karina` | позвать Карину |
| `/dfcraft <action>` | любое действие телефона без телефона в руках (список ниже, с автодополнением) |
| `/df` | короткий алиас `/dfcraft` (редирект на тот же узел) |
| `/dfcraft lands [vyselki\|pogost\|kamenka]` | войти в заброшенные земли (деревни живут в сером измерении Ди) |
| `/dfcraft lands home` | вернуться из земель туда, откуда вошёл (или на спавн) |
| `/octochat <текст>` | сообщение OCTOPUS в телефоне (приватный сценарный чат) |
| `/wopper <текст>` | сообщение в «Двойной Воппер»: текст заменяется на мем, капсом идёт дофамин |
| `/podik` | карточка контакта Данила в телефоне |
| `/podik danila` | заказать подик у Данила (то же, что сделка чекушкой) |
| `/sandevistan` | включить/выключить Сандевистан (чип должен стоять в слоте нагрудника) |
| `/mamo task` | напомнить задание Мамо |
| `/mamo apologize` | извиниться перед Мамо |
| `/mamo refuse` | отказаться от задания |
| `/mamo status` | состояние ветки Мамо → Батёк |
| `/batyok start` | начать встречу с Батёком (арена) |
| `/batyok join <ник>` | войти в уже идущую встречу (хост — указанный игрок) |
| `/batyok` | без аргумента: подсказка, как начать/войти |
| `/nazar …` | старый корень, полностью повторяет `/batyok` (совместимость) |
| `/di_return` | уйти из Серого мира, пока Ди держит его открытым |
| `/di_invite` | позвать Ди (ритуал/приглашение) |
| `/di_answer <ответ>` | ответить Ди на его вопрос |

`/podik danila`, `/podik`, `/sandevistan` работают только от игрока (не из консоли).

## `/dfcraft <action>` — действия телефона

Любое действие, которое делает кнопка в телефоне, можно вызвать командой: `/dfcraft tiktok`,
`/dfcraft taxi`, `/dfcraft shop_energy` и т. д. Аргумент подсказывается Tab-ом.

<!-- ACTIONS:BEGIN -->

**Общие** (72)

`add`, `adult`, `air_jump`, `app`, `apple`, `baked_potato`, `banana`, `beetroot`, `beetroot_soup`, `buy_black`, `buy_spark`, `buy_wave`, `cake`, `cancel`, `carrot`, `clicker`, `clicker_open`, `cooked_cod`, `cooked_salmon`, `cookie`, `dismiss_status`, `dopamine`, `dried_kelp`, `energy`, `ffmpeg`, `format`, `glow_berries`, `golden_apple`, `golden_carrot`, `group`, `group_message`, `healthy`, `home`, `honey_block`, `honey_bottle`, `hype_shop`, `karina`, `karina_signal`, `mamo`, `melon_slice`, `menu`, `momo`, `mushroom_stew`, `nazar`, `nazar_start`, `netherite`, `no`, `octo_message`, `octopus`, `order`, `order_no`, `order_yes`, `perks`, `phone_opened`, `powerbank`, `pumpkin_pie`, `rabbit_stew`, `rest`, `shawarma`, `skins`, `slime_block`, `son`, `sponge`, `squirrel`, `summon_scooter`, `sweet_berries`, `sync`, `trial_answer`, `vodka`, `wendis`, `wet_sponge`, `yes`

**Dota 2** (20)

`dota`, `dota_archer`, `dota_buy_aghs`, `dota_buy_blink`, `dota_buy_midas`, `dota_fight_backdoor`, `dota_fight_save`, `dota_fight_ult`, `dota_lane_farm`, `dota_lane_gank`, `dota_lane_stack`, `dota_mag`, `dota_new`, `dota_ogrmag`, `dota_other`, `dota_pick_invoker`, `dota_pick_ogrmag`, `dota_pick_pudge`, `dota_pick_sf`, `dota_replay`

**TikTok** (6)

`tiktok`, `tiktok_like`, `tiktok_video_abort`, `tiktok_video_begin`, `tiktok_video_complete`, `tiktok_video_stop`

**YouTube** (7)

`youtube`, `youtube_pause`, `youtube_resume`, `youtube_video_abort`, `youtube_video_begin`, `youtube_video_complete`, `youtube_video_stop`

**Spotify** (7)

`spotify`, `spotify_heartbeat`, `spotify_pause`, `spotify_resume`, `spotify_start`, `spotify_stop`, `spotify_track_normal`

**Магазин и покупки** (7)

`shop`, `shop_crate`, `shop_detox`, `shop_energy`, `shop_scooter`, `shop_sneakers`, `shop_upgrader`

**Доставка** (7)

`delivery`, `delivery_banana`, `delivery_energy`, `delivery_healthy`, `delivery_powerbank`, `delivery_shawarma`, `delivery_vodka`

**Репетитор** (2)

`math_answer`, `math_ignore`

**Крипта** (4)

`crypto`, `crypto_buy`, `crypto_sell`, `crypto_upgrade`

**Момо-такси** (3)

`taxi`, `taxi_cancel`, `taxi_request`

**Telegram** (3)

`tg`, `tg_call_danila`, `tg_call_karina`

**Уведомления** (3)

`notif_block`, `notif_ignore`, `notif_reply`

**Апгрейды** (3)

`upg_exchange`, `upg_exchange_all`, `upg_wheel`

**Surge** (5)

`surge`, `surge_axe`, `surge_pickaxe`, `surge_shovel`, `surge_sword`

**Lipstick** (3)

`lipstick_heartbeat`, `lipstick_resume`, `lipstick_start`

**Стрим** (2)

`stream`, `stream_start`

Всего: **154** действий (считается по `PhoneNetwork.ACTIONS`).

<!-- ACTIONS:END -->

## Админские команды (`/dfcraft_admin`, только владелец)

Доступ закрыт, пока владелец не разблокировал его скрытой командой; проверка — `OwnerAccess`.
`/dfcraft_admin` без подкоманды печатает справку.

### `/dfcraft_admin test …` — тестовый набор

| Команда | Что делает |
|---|---|
| `test` / `test help` | список тестовых подкоманд |
| `test all` | прогнать всё сразу |
| `test kit` | выдать тестовый набор предметов |
| `test needs` | закрыть потребности (голод/вода/сон) |
| `test crafting` | проверить крафты |
| `test family` | прогнать семейную ветку |
| `test happiness` | подкрутить «счастье» |
| `test aftermath` | посмотреть состояние после боя |
| `test spawn karina\|momo\|mamo\|son\|squirrel` | заспавнить NPC рядом |
| `test mathcall` | репетитор звонит прямо сейчас |
| `test mathstatus` | диагностика репетитора (`phone=`, `battery=`, `lastSkip=`, `spawnFailures=`) |
| `test danila` | вызвать Данила |
| `test sandevistan` | положить Сандевистан в слот нагрудника |
| `test arena` | построить арену Батёка |
| `test clear` | убрать тестовые спавны |
| `test reset` | сбросить тестовое состояние |

### `/dfcraft_admin …` — прочее

| Команда | Что делает |
|---|---|
| `phone` | вернуть потерянный телефон |
| `status [player]` | состояние игрока (дофамин/зависимость/флаги) |
| `reset_timers [player]` | сбросить кулдауны |
| `escape <player>` | аварийно вытащить игрока из Серого мира или арены |
| `lipstick_alert` | проиграть «lipstick»-уведомление |
| `taxi <x> <z>` | такси Момо по координатам |
| `taxi_cancel` | отменить такси |
| `dopamine set\|add <0..100> [player]` | выставить/добавить дофамин |
| `addiction set\|add <0..100> [player]` | выставить/добавить зависимость |
| `views set\|add <0..100> [player]` | выставить/добавить счётчик просмотров TikTok |

## Скрытая команда

| Команда | Что делает |
|---|---|
| `/traxbatka <код>` | разблокировать админский доступ владельца (в Brigadier не регистрируется: перехват `CommandEvent`, неверный ввод выглядит как несуществующая команда, три промаха — тихая блокировка на 60 с) |
| `/traxbatka off` | снова закрыть админский доступ |

## Что не является командой

Кнопки телефона (`PhoneNetwork`), клавиши мода (`P` — телефон, `V` — Сандевистан, `H`/`L` — гудок и
фары в машине, `Пробел` — двойной прыжок в Траках) и клики по блокам (реле арены, алтарь Погоста)
командами не дублируются — они ходят через свои пакеты.
