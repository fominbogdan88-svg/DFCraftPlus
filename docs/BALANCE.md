# Баланс: значения по умолчанию

Все значения меняются в `config/dfcraft-server.toml` (см. `ServerConfig`). Минимумы заданы через
`defineInRange`, тики/секунды не могут быть нулём.

| Параметр | По умолчанию | Диапазон | Что делает |
|---|---|---|---|
| `dopamineDecayMultiplier` | 2.0 | 0.25–10 | скорость пассивного падения дофамина |
| `dopamineGainMultiplier` | 2.5 | 0.25–10 | множитель наград дофамина |
| `addictionGainMultiplier` | 1.67 | 0.25–10 | скорость роста зависимости |
| `batteryDrainSecondsPerPercent` | 6 | 1–120 | секунд работы приложения на 1% батареи |
| `detoxSafeDurationSeconds` | 180 | 15–3600 | блокировка телефона в Детокс-сейфе |
| `detoxSafeDecayMultiplier` | 3 | 1–20 | ускорение падения зависимости в сейфе |
| `noPhoneDrainTicks` | 10 | 1–200 | тиков на −1 дофамина без телефона |
| `clickerCooldownMs` | 90 | 40–2000 | минимальный интервал тапа ритм-игры |
| `clickerHourlyHcCap` | 600 | 0–20000 | общий потолок HC за скользящий час для **обеих** тап-игр: «Хайп Ритм» и «Крипта → ТАП» |
| `streamDailyLimitTicks` | 2000 | 200–24000 | лимит стрима на игровые сутки (по `gameTime`) |
| `mathTutorCallIntervalSeconds` | 240 | 30–3600 | средний интервал звонков репетитора |
| `mathTutorDopaminePenalty` | 6 | 1–50 | штраф за провал/игнор звонка |
| `proximityCravingRadius` | 12.0 | 2–64 | радиус «тяги» при тяге к чужому телефону |
| `proximityCravingCooldownSeconds` | 20 | 3–600 | кулдаун импульсов |
| `pvpDopamineStealAmount` | 15 | 1–100 | кража дофамина на PvP в аду Назара |
| `mamoFailsForBoss` | 3 | 1–20 | провалов до появления Батёка |
| `drugComedownLightWeaknessSeconds` | 12 | 1–600 | слабость после «Искры»/«Волны» |
| `drugComedownLightHungerSeconds` | 10 | 1–600 | голод после «Искры»/«Волны» |
| `drugComedownHeavyWeaknessSeconds` | 30 | 1–600 | слабость после «Чёрной» |
| `drugComedownHeavyHungerSeconds` | 20 | 1–600 | голод после «Чёрной» |
| `waveEnabled` | **false** | — | «Волна» в продаже и в инвентаре; false — везде «нет в наличии» (экстренное отключение) |
| `taxiFlightSpeedMultiplier` | 1.9 | 1.0–4.0 | множитель скорости полёта Момо такси |
| `upgraderShopEnabled` | true | — | продавать Upgrader (мод «Upgrader items») в «Магазине Крипты» |
| `upgraderItemId` | upgrader:upgrader | — | id предмета, который продаётся за DFC |

«Волна» (`sugar_wave`) по умолчанию **снята с продажи**: `drugs.waveEnabled=false`. Покупка отвечает
«Волны сейчас нет в наличии», кнопка в телефоне серая вместо цены, применение предмета из инвентаря
ничего не запускает (эффект и «я рыба» не начинаются). «Искра» и «Чёрная» не затронуты.
Уже оплаченный заказ «Волны» при первом же тике отменяется, DFC возвращаются.

Цена Upgrader — **1489 DFC** (константа `UpgraderCompat.PRICE_DFC`, её же показывает экран телефона).
Платится ТОЛЬКО DFC (крипта), ДК не принимаются.

Клиентские (`config/dfcraft-client.toml`): `greyWorldFilter`, `greyWorldIntensity`, `reduceFlashes`,
`reduceMotion`.
