package ru.dfcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import ru.dfcraft.PhoneNetwork;

/** Renders LIVE Stream overlay (top-left) and compact Phone Battery / Detox / Call / Push status pills (top-right). */
public final class YouthHud {
    private YouthHud() { }

    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        PhoneNetwork.State state = PhoneClientState.get();
        PhoneNetwork.ExtraState ex = PhoneClientState.extra();
        int screenW = mc.getWindow().getGuiScaledWidth();

        // Top-right compact phone telemetry & alerts
        int pillX = screenW - 128;
        int pillY = 8;

        if (ex.detoxLockSeconds() > 0) {
            drawPill(g, mc, pillX, pillY, 120, 0xff29d4ff,
                "🔒 Детокс: " + formatSec(ex.detoxLockSeconds()), 0xffb8f6ff);
            pillY += 18;
        } else if (ex.battery() <= 20 || ex.charging()) {
            int col = ex.battery() <= 0 ? 0xffff3856 : ex.charging() ? 0xff36f0a5 : 0xffffc848;
            String label = ex.charging() ? "⚡ Зарядка " + ex.battery() + "%"
                : ex.battery() <= 0 ? "🪫 Батарея 0%!" : "🔋 Заряд " + ex.battery() + "%";
            drawPill(g, mc, pillX, pillY, 120, col, label, col);
            pillY += 18;
        }

        if (ex.mathCallActive()) {
            boolean pulse = (mc.player.tickCount / 5 & 1) == 0;
            drawPill(g, mc, screenW - 168, pillY, 160, pulse ? 0xffff4757 : 0xffffa502,
                "📞 Репик: " + ex.mathTutorName() + " (" + ex.mathTimeLeft() + "с)", 0xffffffff);
            pillY += 18;
        }

        if (ex.notifId() > 0 && !ex.mathCallActive()) {
            drawPill(g, mc, screenW - 156, pillY, 148, 0xff5a7aff,
                "🔔 " + ex.notifSender() + " — открой телефон", 0xffdce8ff);
            pillY += 18;
        }

        if (ex.deliverySeconds() > 0) {
            drawPill(g, mc, screenW - 156, pillY, 148, 0xffff9f43,
                "📦 Доставка: " + ex.deliverySeconds() + " с", 0xffffe5c2);
        }

        if (state.streamActive()) {
            int w = 172, h = 50;
            int x = 8;
            int y = VideoFeed.isYouTubeActive() ? 196 : 8;
            boolean pulse = (mc.player.tickCount / 10 & 1) == 0;
            int capSec = Math.max(0, 100 - ex.streamDailyTicksUsed() / 20);
            g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xffff3864);
            g.fill(x, y, x + w, y + h, 0xdc0d111f);
            g.drawString(mc.font, (pulse ? "● " : "○ ") + "LIVE · " + state.streamTimer() + "с (лимит " + capSec + "с)", x + 6, y + 5,
                pulse ? 0xffff4b6e : 0xffffa6b8, true);
            String viewers = "👁 " + state.streamViewers();
            g.drawString(mc.font, viewers, x + w - 6 - mc.font.width(viewers), y + 5, 0xff9ef7ff, true);
            g.drawString(mc.font, "Фолловеры: " + state.streamSubs(), x + 6, y + 18, 0xffd2b8ff, false);
            String chat = state.streamChat();
            if (mc.font.width(chat) > w - 12) {
                while (chat.length() > 3 && mc.font.width(chat + "…") > w - 12)
                    chat = chat.substring(0, chat.length() - 1);
                chat += "…";
            }
            g.drawString(mc.font, chat, x + 6, y + 33, 0xffffffff, false);
        }
    }

    private static void drawPill(GuiGraphics g, Minecraft mc, int x, int y, int w, int accent, String text, int textColor) {
        g.fill(x - 1, y - 1, x + w + 1, y + 15, accent);
        g.fill(x, y, x + w, y + 14, 0xd80b1020);
        g.drawString(mc.font, text, x + 6, y + 3, textColor, true);
    }

    private static String formatSec(int sec) {
        return (sec / 60) + ":" + String.format("%02d", sec % 60);
    }
}
