package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * «Ложное излечение». Игрок, который остался без помощи Ди (ударил его или отказался идти),
 * живёт под серым фильтром. Когда зависимость падает до нуля, фильтр снимается — но это
 * ненадолго: первое же открытие телефона возвращает зависимость, а вместе с ней и фильтр.
 *
 * Состояние хранится только в NBT игрока (ключи ниже), клиент ничего не знает о флаге:
 * сервер просто шлёт diBargain=false, пока флаг стоит (см. visibleBargain).
 */
final class DiRelapse {
    private static final String CURED = "diCuredNoFilter";
    private static final String PREV = "diRelapsePrev";
    private static final String SAVED_ADDICTION = "diRelapseSavedAddiction";
    private static final String SAVED_DOPAMINE = "diRelapseSavedDopamine";
    /** Минимум зависимости, которая вернётся при открытии телефона. */
    private static final int MIN_RELAPSE = 35;
    /** Дофамин, пока фильтр снят (иначе фильтр «низкого дофамина» <9 включится сам). */
    private static final int CURED_DOPAMINE = 40;

    private DiRelapse() { }

    /** Игрок остался без помощи Ди: ударил его или отказался от приглашения. Свободных это не касается. */
    static boolean eligible(CompoundTag s) {
        return !s.getBoolean(DfKeys.FREEDOM)
                && (s.getBoolean(DfKeys.DI_BARGAIN) || DiInvite.hasLeft(s));
    }

    static boolean isCured(CompoundTag s) { return s.getBoolean(CURED); }

    /** Что сообщать клиенту в поле State.diBargain (вместо прямого чтения DI_BARGAIN). */
    static boolean visibleBargain(CompoundTag s) {
        return s.getBoolean(DfKeys.DI_BARGAIN) && !s.getBoolean(CURED);
    }

    /** Раз в секунду, вне Заброшенного мира и арены. */
    static void tick(ServerPlayer p, CompoundTag s) {
        if (!eligible(s) || AbandonedWorld.inside(p) || NazarArena.inside(p)) return;
        int addiction = s.getInt(DfKeys.ADDICTION);
        if (s.getBoolean(CURED)) {
            // Зависимость выросла сама (приложения, наркотики): флаг больше не нужен.
            if (addiction > 0) {
                s.putBoolean(CURED, false);
                PhoneNetwork.sync(p);
            }
            s.putInt(PREV, addiction);
            return;
        }
        int prev = s.getInt(PREV);
        if (prev > 0 && addiction <= 0) cure(p, s, prev);
        s.putInt(PREV, addiction);
    }

    private static void cure(ServerPlayer p, CompoundTag s, int previousAddiction) {
        s.putInt(SAVED_ADDICTION, Math.max(MIN_RELAPSE, previousAddiction));
        s.putInt(SAVED_DOPAMINE, s.getInt(DfKeys.DOPAMINE));
        if (s.getInt(DfKeys.DOPAMINE) < CURED_DOPAMINE) s.putInt(DfKeys.DOPAMINE, CURED_DOPAMINE);
        s.putInt(DfKeys.DI_COUNTDOWN, 0);
        s.putInt(DfKeys.DI_GLIMPSE, 0);
        s.putBoolean(CURED, true);
        s.putInt(PREV, 0);
        PhoneNetwork.stopDiAftermath(p);
        p.sendSystemMessage(Component.translatable("dfcraft.di.cured")
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        PhoneNetwork.sync(p);
    }

    /** Вызывать, когда игрок открыл телефон (действие phone_opened, см. правки ниже). */
    static void onPhoneOpened(ServerPlayer p) {
        CompoundTag s = DFcraft.state(p);
        if (!s.getBoolean(CURED)) return;
        int addiction = Math.max(MIN_RELAPSE, s.getInt(SAVED_ADDICTION));
        s.putBoolean(CURED, false);
        s.putInt(DfKeys.ADDICTION, addiction);
        s.putInt(PREV, addiction);
        s.putInt(DfKeys.DOPAMINE, s.getInt(SAVED_DOPAMINE));
        s.putBoolean(DfKeys.ADDICTION_BAR_UNLOCKED, true);
        p.sendSystemMessage(Component.translatable("dfcraft.di.relapse")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        PhoneNetwork.sync(p);
    }
}
