package ru.dfcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import ru.dfcraft.DFcraft;
import ru.dfcraft.PhoneNetwork;

/** Renders the DF Watch smartwatch telemetry widget (top-right) and LIVE Stream overlay (top-left). */
public final class YouthHud {
    private YouthHud() { }

    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        PhoneNetwork.State state = PhoneClientState.get();

        boolean hasWatch = mc.player.getOffhandItem().is(DFcraft.SMART_WATCH.get()) ||
            mc.player.getInventory().items.stream().anyMatch(s -> s.is(DFcraft.SMART_WATCH.get()));

        int screenW = mc.getWindow().getGuiScaledWidth();

        if (hasWatch) {
            int w = 114, h = 42;
            int x = screenW - w - 8;
            int y = 8;
            g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xff2de2e6);
            g.fill(x, y, x + w, y + h, 0xd80b1020);
            long dayTime = (mc.level.getDayTime() + 6000L) % 24000L;
            int hours = (int) (dayTime / 1000L);
            int mins = (int) ((dayTime % 1000L) * 60L / 1000L);
            String clock = String.format("%02d:%02d", hours, mins);
            g.drawString(mc.font, "⌚ " + clock, x + 5, y + 4, 0xff69f0ff, true);
            String streak = "🔥" + state.watchStreak();
            g.drawString(mc.font, streak, x + w - 5 - mc.font.width(streak), y + 4, 0xffffa858, true);
            g.drawString(mc.font, "Шаги: " + state.watchSteps() + "/500", x + 5, y + 16, 0xffd7fff0, false);
            g.drawString(mc.font, "◈ " + state.hypeCoins() + " HC", x + 5, y + 28, 0xffffe066, false);
        }

        if (state.streamActive()) {
            int w = 166, h = 48;
            int x = 8;
            int y = VideoFeed.isYouTubeActive() ? 196 : 8;
            boolean pulse = (mc.player.tickCount / 10 & 1) == 0;
            g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xffff3864);
            g.fill(x, y, x + w, y + h, 0xdc0d111f);
            g.drawString(mc.font, (pulse ? "● " : "○ ") + "LIVE · " + state.streamTimer() + "с", x + 6, y + 5,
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
            g.drawString(mc.font, chat, x + 6, y + 32, 0xffffffff, false);
        }
    }
}
