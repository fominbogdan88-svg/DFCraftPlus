package ru.dfcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import ru.dfcraft.NutritionSystem;

/**
 * Pixel-style K⁺ / protein meters in the top-left corner, plus the high-protein
 * warning and the protein-transfer prompt.
 */
public final class NutritionHud {
    private static final int METER_WIDTH = 92;
    private static final int SEGMENTS = 10;
    private NutritionHud() { }

    public static void render(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) return;
        var state = PhoneClientState.get();
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        if (state.proteinGrams() >= NutritionSystem.HIGH_PROTEIN_GRAMS)
            drawHighProteinWarning(graphics, mc, width, height);
        KarinaSignalClient.TransferTarget transfer = KarinaSignalClient.currentTarget();
        if (transfer.valid()) {
            String prompt = "Передать белок → " + transfer.label() + ": " +
                KarinaSignalClient.selectedAmount() + " г  (Колесо мыши · [G])";
            int pw = mc.font.width(prompt) + 12;
            int px = (width - pw) / 2;
            int py = height / 2 + 18;
            graphics.fill(px - 1, py - 1, px + pw + 1, py + 15, 0xffffffff);
            graphics.fill(px, py, px + pw, py + 14, 0xd0101626);
            graphics.drawCenteredString(mc.font, prompt, width / 2, py + 3, 0xffffe599);
        }
        // Правый нижний угол: верхний левый занят миникартой (Xaero), верхний правый — иконками других модов.
        int meterX = width - (METER_WIDTH + 44);
        int meterY = height - 40;
        drawPixelMeter(graphics, mc, meterX, meterY, "K\u207A", state.potassiumMg(), NutritionSystem.MAX_POTASSIUM_MG,
            0xff53d7e8, 0xff1f6d7a);
        drawPixelMeter(graphics, mc, meterX, meterY + 14, "Б", state.proteinGrams(), NutritionSystem.MAX_PROTEIN_GRAMS,
            0xffffbd58, 0xff7a5a1f);
    }

    /** Chunky segmented bar: black outline, dark trough, 10 filled blocks, 1 px "pixel" highlight. */
    private static void drawPixelMeter(GuiGraphics g, Minecraft mc, int x, int y, String label,
                                       int value, int max, int full, int empty) {
        int clamped = Math.clamp(value, 0, max);
        float progress = max <= 0 ? 0.0F : clamped / (float) max;
        g.drawString(mc.font, label, x, y, 0xffeef6ff, true);
        int barX = x + mc.font.width(label) + 4;
        int barY = y + 1;
        g.fill(barX - 1, barY - 1, barX + METER_WIDTH + 1, barY + 9, 0xff05070e);
        g.fill(barX, barY, barX + METER_WIDTH, barY + 8, 0xff101728);
        int filled = Math.round(METER_WIDTH * progress);
        for (int i = 0; i < SEGMENTS; i++) {
            int segX = barX + Math.round(i * METER_WIDTH / (float) SEGMENTS) + 1;
            int segW = Math.round(METER_WIDTH / (float) SEGMENTS) - 2;
            boolean on = barX + segW + (i * METER_WIDTH / SEGMENTS) < barX + filled;
            g.fill(segX, barY + 1, segX + segW, barY + 7, on ? full : empty);
            if (on) g.fill(segX, barY + 1, segX + segW, barY + 2, 0x66ffffff);
        }
        g.drawString(mc.font, Integer.toString(clamped), barX + METER_WIDTH + 3, barY, 0xffc8d7e8, false);
    }

    private static void drawHighProteinWarning(GuiGraphics graphics, Minecraft mc, int width, int height) {
        boolean bright = (mc.player.tickCount / 6 & 1) == 0;
        graphics.fill(0, 0, width, height, bright ? 0x55b8001c : 0x32950016);
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(width / 2.0, height / 2.0 - 22.0, 0.0);
        pose.scale(1.8f, 1.8f, 1.0f);
        graphics.drawCenteredString(mc.font, Component.translatable("dfcraft.hud.high_protein"), 0, 0,
            bright ? 0xffffffff : 0xffffc7d0);
        pose.popPose();
        graphics.drawCenteredString(mc.font,
            Component.translatable("dfcraft.hud.pet_hint"),
            width / 2, height / 2 + 16, 0xffffffff);
    }
}
