# DF UI 3.0 «Neon Glass»

Единый визуальный язык интерфейса DFCraftPlus. Применён скриптом `apply_dfcraft_ui.py`.

* `client/UiKit.java` — палитра, панели, шкалы, кнопки, пиксельные иконки, виньетка.
* `client/NutritionHud.java` — карточка Vitals (дофамин, зависимость, K⁺, белок), предупреждение о белке.
* `client/YouthHud.java` — тосты телефона (детокс, батарея, звонок, сообщение, доставка) и карточка LIVE.
* `client/LipstickAlert.java` — тревога LIPSTICK (учитывает `reduceFlashes`).
* `client/TrialScreen.java` — экран испытания: чекбоксы, клавиши 1–5, Enter.
* `client/PhoneScreen.java` — рестайлинг телефона без изменения раскладки и сетевых действий.

Откат: `python3 apply_dfcraft_ui.py --revert`.
