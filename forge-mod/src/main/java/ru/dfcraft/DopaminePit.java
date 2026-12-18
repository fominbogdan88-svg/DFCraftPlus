package ru.dfcraft;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * «Дофаминовая яма».
 *
 * <p>Видео-приложения (TikTok, YouTube) и Dota 2 в телефоне открыты только игроку, который ещё не встречался
 * с Ди. Если игрок вышел из Серого мира, не пройдя испытания (ударил Ди, отказался идти за ним, был
 * выброшен страховкой {@link DimRescue}), он остаётся «в дофаминовой яме»: видео и Dota закрыты, а телефон
 * пишет, что сейчас это сделать нельзя. Яма снимается только прохождением испытаний — но это уже «Свобода»,
 * после которой телефон забирают и видео/Dota не открываются вовсе.
 *
 * <p>Сервер авторитетен (И-2): клиент получает лишь флаги для подсказки и отказывается запускать плеер
 * локально, но каждое действие всё равно проверяется здесь.
 */
final class DopaminePit {
    private DopaminePit() { }

    /** Игрок вышел из измерения, не пройдя испытания Ди. */
    static boolean in(CompoundTag s) {
        return !s.getBoolean(DfKeys.FREEDOM)
                && (s.getBoolean(DfKeys.DI_BARGAIN) || s.getBoolean(DfKeys.DOPAMINE_PIT) || DiInvite.hasLeft(s));
    }

    /** Игрок прошёл испытания Ди (получил «Свободу»). */
    static boolean passed(CompoundTag s) { return s.getBoolean(DfKeys.FREEDOM); }

    /** Видео и Dota закрыты: либо яма, либо испытания уже пройдены. */
    static boolean videoLocked(CompoundTag s) { return in(s) || passed(s); }

    /** Выход из Серого мира без завершённых испытаний (страховка, аварийный возврат). */
    static void markUnfinishedExit(CompoundTag s) {
        if (s.getBoolean(DfKeys.FREEDOM) || s.getInt(DfKeys.GREY_SOLVED) == 7) return;
        s.putBoolean(DfKeys.DOPAMINE_PIT, true);
        DFcraft.stopTikTokFeed(s);
        DFcraft.stopYouTubePlayback(s);
    }

    /** Действия телефона, которые открывают или продолжают видео и Dota. Остановка/закрытие разрешены всегда. */
    static boolean isVideoOrDotaAction(String action) {
        if (action.startsWith("dota")) return true;
        return switch (action) {
            case "tiktok", "tiktok_video_begin", "tiktok_video_complete", "tiktok_like",
                 "youtube", "youtube_video_begin", "youtube_video_complete" -> true;
            default -> false;
        };
    }

    /**
     * @return {@code true}, если действие отклонено (игрок в яме или уже свободен); игроку сообщено причиной,
     *         все запущенные ленты и сессии Dota остановлены.
     */
    static boolean deny(ServerPlayer p, CompoundTag s, String action) {
        if (!isVideoOrDotaAction(action) || !videoLocked(s)) return false;
        boolean pit = in(s);
        DFcraft.stopTikTokFeed(s);
        DFcraft.stopYouTubePlayback(s);
        CompoundTag sessions = s.getCompound(DfKeys.SESSIONS);
        if (sessions.contains(DfKeys.DOTA)) {
            sessions.remove(DfKeys.DOTA);
            s.put(DfKeys.SESSIONS, sessions);
            if (s.getString(DfKeys.SESSION).equals("dota")) {
                s.putString(DfKeys.SESSION, "");
                s.putInt(DfKeys.SESSION_TIMER, 0);
            }
        }
        DFcraft.message(p, pit
                ? "Вы в дофаминовой яме и не можете этого сделать сейчас."
                : "Вы прошли испытания Ди — вас больше не тянет в ленты и Dota.");
        p.displayClientMessage(Component.translatable(pit ? "dfcraft.pit.blocked" : "dfcraft.pit.passed"), true);
        return true;
    }
}
