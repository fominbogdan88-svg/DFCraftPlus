package ru.dfcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import ru.dfcraft.PhoneNetwork;

/**
 * DF UI 3.0 — телеметрия телефона (стопка «тостов» справа сверху) и карточка LIVE-стрима слева сверху.
 * Вместо эмодзи (шрифт Minecraft их не рисует) используются пиксельные иконки {@link UiKit}.
 */
public final class YouthHud {
    private static final int TOAST_H = 18;
    private static final int TOAST_GAP = 3;

    private YouthHud() { }

    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        PhoneNetwork.State state = PhoneClientState.get();
        PhoneNetwork.ExtraState ex = PhoneClientState.extra();
        Font font = mc.font;
        int screenW = mc.getWindow().getGuiScaledWidth();
        boolean steady = UiKit.reduceFlashes();
        boolean pulse = steady || (mc.player.tickCount / 5 & 1) == 0;
        int y = 6;

        if (ex.detoxLockSeconds() > 0) {
            y = toast(g, font, screenW, y, UiKit.CYAN, UiKit.LOCK, "Детокс", formatSec(ex.detoxLockSeconds()), -1f, false);
        } else if (ex.battery() <= 20 || ex.charging()) {
            int col = ex.battery() <= 0 ? UiKit.RED : ex.charging() ? 0xff36f0a5 : UiKit.AMBER;
            String label = ex.charging() ? "Зарядка" : ex.battery() <= 0 ? "Батарея разряжена" : "Низкий заряд";
            y = toast(g, font, screenW, y, col, UiKit.BOLT, label, ex.battery() + "%",
                ex.battery() / 100f, ex.battery() <= 0 && pulse);
        }

        if (ex.mathCallActive()) {
            y = toast(g, font, screenW, y, pulse ? UiKit.RED : UiKit.AMBER, UiKit.CALL,
                "Репетитор: " + ex.mathTutorName(), ex.mathTimeLeft() + " с", -1f, pulse);
        }

        if (ex.notifId() > 0 && !ex.mathCallActive()) {
            y = toast(g, font, screenW, y, 0xff5a7aff, UiKit.BELL,
                ex.notifSender() + " \u2014 открой телефон", null, -1f, false);
        }

        if (ex.deliverySeconds() > 0) {
            y = toast(g, font, screenW, y, 0xffff9f43, UiKit.BOX, "Доставка", ex.deliverySeconds() + " с", -1f, false);
        }

        if (state.streamActive()) drawLive(g, mc, font, state, ex, pulse);
    }

    /** Рисует тост у правого края, возвращает Y следующего. */
    private static int toast(GuiGraphics g, Font font, int screenW, int y, int accent, String[] icon,
                             String text, String right, float progress, boolean strong) {
        int rightW = right == null ? 0 : font.width(right) + 8;
        int w = Math.min(190, Math.max(112, 26 + font.width(text) + rightW + 6));
        int x = screenW - 6 - w;
        String shown = UiKit.ellipsize(font, text, w - 26 - rightW - 6);
        if (strong) UiKit.glow(g, x, y, x + w, y + TOAST_H, accent, 3);
        UiKit.rr(g, x, y, x + w, y + TOAST_H, UiKit.fade(accent, strong ? 1f : 0.65f));
        UiKit.rr(g, x + 1, y + 1, x + w - 1, y + TOAST_H - 1, 0xf00b1020);
        UiKit.rr(g, x + 2, y + 2, x + 16, y + TOAST_H - 2, UiKit.fade(accent, 0.28f));
        UiKit.bitmap(g, x + 5 + (icon.length > 0 && icon[0].length() < 7 ? 1 : 0), y + 5, icon, accent);
        g.drawString(font, shown, x + 21, y + 5, 0xffeaf2ff, true);
        if (right != null) g.drawString(font, right, x + w - 6 - font.width(right) + 1, y + 5, accent, false);
        if (progress >= 0f) {
            int pw = Math.round((w - 6) * Math.clamp(progress, 0f, 1f));
            g.fill(x + 3, y + TOAST_H - 3, x + w - 3, y + TOAST_H - 2, 0x40000000);
            if (pw > 0) g.fill(x + 3, y + TOAST_H - 3, x + 3 + pw, y + TOAST_H - 2, accent);
        }
        return y + TOAST_H + TOAST_GAP;
    }

    private static void drawLive(GuiGraphics g, Minecraft mc, Font font, PhoneNetwork.State state,
                                 PhoneNetwork.ExtraState ex, boolean pulse) {
        int w = 176, h = 56;
        int x = 8;
        int y = VideoFeed.isYouTubeActive() ? 196 : 8;
        int capSec = Math.max(0, 100 - ex.streamDailyTicksUsed() / 20);
        UiKit.glow(g, x, y, x + w, y + h, UiKit.PINK, 3);
        UiKit.panel(g, x, y, x + w, y + h, UiKit.PINK);
        // бейдж LIVE
        UiKit.rr(g, x + 5, y + 5, x + 36, y + 16, pulse ? 0xffff2d55 : 0xff8f1a33);
        g.fill(x + 9, y + 9, x + 12, y + 12, 0xffffffff);
        g.drawString(font, "LIVE", x + 14, y + 7, 0xffffffff, false);
        g.drawString(font, state.streamTimer() + " с", x + 41, y + 7, 0xffffc2d1, true);
        String viewers = Integer.toString(state.streamViewers());
        int vx = x + w - 6 - font.width(viewers);
        g.drawString(font, viewers, vx, y + 7, 0xff9ef7ff, true);
        UiKit.bitmap(g, vx - 13, y + 8, UiKit.EYE, 0xff9ef7ff);
        // подписчики и остаток лимита
        g.drawString(font, "Фолловеры: " + state.streamSubs(), x + 6, y + 21, 0xffd2b8ff, false);
        UiKit.meter(g, x + w - 56, y + 23, 50, 4, capSec, 0xffff3864, 0xffffa6b8, 0);
        // чат
        UiKit.rr(g, x + 5, y + 33, x + w - 5, y + h - 5, 0xaa05070e);
        g.drawString(font, UiKit.ellipsize(font, state.streamChat(), w - 18), x + 9, y + 38, 0xffffffff, false);
    }

    private static String formatSec(int sec) {
        return (sec / 60) + ":" + String.format("%02d", sec % 60);
    }
}
