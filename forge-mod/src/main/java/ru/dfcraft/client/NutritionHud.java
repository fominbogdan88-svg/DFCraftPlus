package ru.dfcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import ru.dfcraft.NutritionSystem;

/**
 * DF UI 3.0 — «Vitals»: единая карточка показателей справа внизу
 * (дофамин, зависимость, K⁺, белок), предупреждение о белке и подсказка передачи белка.
 */
public final class NutritionHud {
    private static final int PANEL_W = 134;
    private static final int ROW_H = 13;

    private NutritionHud() { }

    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null || mc.options.hideGui) return;
        var state = PhoneClientState.get();
        var ex = PhoneClientState.extra();
        Font font = mc.font;
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        boolean steady = UiKit.reduceFlashes();
        boolean pulse = steady || (mc.player.tickCount / 6 & 1) == 0;

        if (state.proteinGrams() >= NutritionSystem.HIGH_PROTEIN_GRAMS) {
            drawHighProteinWarning(g, mc, width, height, pulse, steady);
        }
        drawTransferPrompt(g, font, width, height);

        // --- карточка Vitals
        boolean dopKnown = state.dopamine() >= 0;
        int addiction = ex.addiction();
        int rows = 2 + (dopKnown ? 1 : 0) + (addiction > 0 ? 1 : 0);
        int panelH = 8 + rows * ROW_H;
        int x = width - PANEL_W - 6;
        int y = height - panelH - 6;
        UiKit.panel(g, x, y, x + PANEL_W, y + panelH, UiKit.VIOLET);
        int ry = y + 5;
        if (dopKnown) {
            int dop = state.dopamine();
            boolean low = dop < 25;
            String label = state.sugarVision() ? "СЧС" : "ДОФ";
            row(g, font, x, ry, label, UiKit.CYAN, dop, low ? UiKit.RED : 0xff6b8cff, low ? 0xffff7a8c : 0xffb77cff,
                dop + "%", low && pulse);
            ry += ROW_H;
        }
        if (addiction > 0) {
            boolean high = addiction >= 70;
            row(g, font, x, ry, "ЗАВ", 0xffffb3a8, addiction, 0xffff9f43, UiKit.RED, addiction + "%", high && pulse);
            ry += ROW_H;
        }
        row(g, font, x, ry, "K\u207A", 0xff53d7e8,
            percent(state.potassiumMg(), NutritionSystem.MAX_POTASSIUM_MG),
            0xff1f9aa8, 0xff7ff0ff, Integer.toString(Math.max(0, state.potassiumMg())), false);
        ry += ROW_H;
        boolean proteinHigh = state.proteinGrams() >= NutritionSystem.HIGH_PROTEIN_GRAMS;
        row(g, font, x, ry, "БЕЛ", 0xffffbd58,
            percent(state.proteinGrams(), NutritionSystem.MAX_PROTEIN_GRAMS),
            0xffc98a1f, proteinHigh ? UiKit.RED : 0xffffd37a, state.proteinGrams() + "г", proteinHigh && pulse);
    }

    private static int percent(int value, int max) {
        return max <= 0 ? 0 : Math.round(100f * Math.clamp(value, 0, max) / max);
    }

    private static void row(GuiGraphics g, Font font, int px, int y, String label, int labelColor, int pct,
                            int from, int to, String value, boolean alert) {
        if (alert) UiKit.rr(g, px + 2, y - 2, px + PANEL_W - 2, y + 11, UiKit.fade(UiKit.RED, 0.22f));
        g.drawString(font, label, px + 7, y + 1, labelColor, true);
        UiKit.meter(g, px + 32, y + 2, 64, 6, pct, from, to, 8);
        g.drawString(font, value, px + PANEL_W - 6 - font.width(value), y + 1, 0xffd6e2f5, false);
    }

    private static void drawTransferPrompt(GuiGraphics g, Font font, int width, int height) {
        KarinaSignalClient.TransferTarget transfer = KarinaSignalClient.currentTarget();
        if (!transfer.valid()) return;
        String title = "Передать белок \u2192 " + transfer.label();
        String amount = KarinaSignalClient.selectedAmount() + " г";
        int amountW = font.width(amount) + 8;
        int w = Math.max(150, font.width(title) + amountW + 24);
        int x = (width - w) / 2;
        int y = height / 2 + 18;
        UiKit.glow(g, x, y, x + w, y + 31, UiKit.AMBER, 3);
        UiKit.panel(g, x, y, x + w, y + 31, UiKit.AMBER);
        UiKit.bitmap(g, x + 6, y + 5, UiKit.PROTEIN, UiKit.AMBER);
        g.drawString(font, title, x + 17, y + 5, 0xffffe599, true);
        UiKit.chip(g, font, x + w - amountW - 5, y + 3, amount, 0xff3a2d0c, UiKit.GOLD);
        int kx = x + 7;
        g.drawString(font, "Колесо мыши \u2014 количество \u00B7", kx, y + 19, UiKit.MUTED, false);
        UiKit.keycap(g, font, kx + font.width("Колесо мыши \u2014 количество \u00B7") + 4, y + 17, "G");
        g.drawString(font, "передать", kx + font.width("Колесо мыши \u2014 количество \u00B7") + 20, y + 19, UiKit.MUTED, false);
    }

    private static void drawHighProteinWarning(GuiGraphics g, Minecraft mc, int width, int height,
                                               boolean pulse, boolean steady) {
        // Виньетка по краям вместо заливки всего экрана: мир остаётся читаемым.
        UiKit.vignette(g, width, height, pulse ? 0xb0d0002a : 0x80a00020, 14, 3);
        Font font = mc.font;
        Component title = Component.translatable("dfcraft.hud.high_protein");
        Component hint = Component.translatable("dfcraft.hud.pet_hint");
        int tw = Math.round(font.width(title) * 1.5f);
        int w = Math.min(width - 8, Math.max(tw, font.width(hint)) + 36);
        int x = (width - w) / 2;
        int y = height / 4;
        UiKit.glow(g, x, y, x + w, y + 44, UiKit.RED, 4);
        UiKit.panel(g, x, y, x + w, y + 44, UiKit.RED);
        g.fill(x + 3, y + 3, x + 6, y + 41, pulse ? UiKit.RED : 0xff8a1428);
        UiKit.bitmap(g, x + 12, y + 8, UiKit.WARN, pulse ? 0xffffffff : 0xffffc7d0);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(width / 2.0 + 6.0, y + 8.0, 0.0);
        pose.scale(1.5f, 1.5f, 1.0f);
        g.drawCenteredString(font, title, 0, 0, pulse ? 0xffffffff : 0xffffc7d0);
        pose.popPose();
        g.drawCenteredString(font, hint, width / 2 + 6, y + 29, 0xffffd5db);
    }
}
