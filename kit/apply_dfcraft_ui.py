#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
DFCraftPlus — DF UI 3.0 «Neon Glass»: установщик полного рефакторинга интерфейса.

Что делает:
  1. Кладёт новый общий UI-кит  UiKit.java  (палитра, панели, шкалы, пиксельные иконки, кнопки).
  2. Полностью заменяет:  NutritionHud, YouthHud, LipstickAlert, TrialScreen.
  3. Патчит PhoneScreen.java ТОЧЕЧНО (геометрия и логика кнопок не меняются, меняется только отрисовка):
     корпус, строка состояния, главная карточка, плитки, кнопки, шапки страниц, колесо, панели.
  4. Перед любыми правками копирует оригиналы в  .ui-rework-backup/  (откат: --revert).

Запуск (из корня репозитория DFCraftPlus):
    python3 apply_dfcraft_ui.py              # применить
    python3 apply_dfcraft_ui.py --dry-run    # только проверить, что все якоря найдены
    python3 apply_dfcraft_ui.py --revert     # вернуть как было
    python3 apply_dfcraft_ui.py --repo /путь/к/DFCraftPlus

Затем:  cd forge-mod && ./gradlew build   (нужна Java 21)
Скрипт ничего не удаляет, кроме UiKit.java при --revert. Сетевые вызовы не используются.
"""
import argparse
import re
import shutil
import sys
from pathlib import Path

CLIENT_REL = Path("forge-mod/src/main/java/ru/dfcraft/client")
BACKUP_DIR = ".ui-rework-backup"
MARKER = "UiKit."

# ---------------------------------------------------------------------------------------------
# Новые файлы (полностью заменяют старые)
# ---------------------------------------------------------------------------------------------
NEW_FILES = {
    'UiKit.java': r'''package ru.dfcraft.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * DF UI 3.0 — общий набор палитры и примитивов рисования («Neon Glass»).
 *
 * <p>Все методы статические и используют только {@code GuiGraphics.fill/fillGradient/drawString},
 * поэтому не требуют текстур и работают с любыми шейдерами/OptiFine. Эмодзи шрифт Minecraft
 * не рисует, поэтому иконки — это пиксельные битмапы ({@link #bitmap}).
 */
public final class UiKit {
    private UiKit() { }

    // ------------------------------------------------------------------ палитра
    public static final int TEXT = 0xfff0f6ff;
    public static final int MUTED = 0xff8ea2c8;
    public static final int DIM = 0xff5d6788;
    public static final int INK = 0xff05070e;
    public static final int SURFACE = 0xf0111730;
    public static final int SURFACE_HI = 0xf01b2447;
    public static final int VIOLET = 0xff7c5cff;
    public static final int CYAN = 0xff36d7f4;
    public static final int MINT = 0xff38e7bd;
    public static final int PINK = 0xffff4f9a;
    public static final int AMBER = 0xffffc848;
    public static final int RED = 0xffff3856;
    public static final int GREEN = 0xff52f59d;
    public static final int GOLD = 0xffffe066;

    // ------------------------------------------------------------------ пиксельные иконки ('#' = пиксель)
    public static final String[] BOLT = {"...###.", "..###..", ".###...", "#######", "...###.", "..##...", ".#....."};
    public static final String[] BELL = {"...#...", "..###..", ".#####.", ".#####.", ".#####.", "#######", "..###.."};
    public static final String[] BOX = {"#######", "###.###", "###.###", "#######", "#.....#", "#.....#", "#######"};
    public static final String[] CALL = {".##....", "###....", "###....", ".###...", "..####.", "...####", "....###"};
    public static final String[] LOCK = {"..###..", ".#...#.", ".#...#.", "#######", "###.###", "###.###", "#######"};
    public static final String[] EYE = {"..#####..", ".#######.", "####.####", ".#######.", "..#####.."};
    public static final String[] COIN = {"..###..", ".#####.", "###.###", "##...##", "###.###", ".#####.", "..###.."};
    public static final String[] CHECK = {"......#", ".....##", "#...##.", "##.##..", ".###...", "..#...."};
    public static final String[] WARN = {"....#....", "...###...", "..##.##..", "..##.##..", ".###.###.", ".#######.", "####.####", "#########"};
    public static final String[] PROTEIN = {"..###..", ".#####.", "#######", "#######", "#######", ".#####.", "..###.."};
    public static final String[] DROP = {"...#...", "...#...", "..###..", ".#####.", "#######", "#######", ".#####."};

    // ------------------------------------------------------------------ цвет
    public static int alpha(int argb, int a) {
        return (Math.clamp(a, 0, 255) << 24) | (argb & 0x00ffffff);
    }

    /** Умножает альфа-канал на f (0..1). */
    public static int fade(int argb, float f) {
        int a = argb >>> 24;
        return alpha(argb, Math.round(a * Math.clamp(f, 0f, 1f)));
    }

    public static int mix(int c1, int c2, float t) {
        float k = Math.clamp(t, 0f, 1f);
        int a = Math.round((c1 >>> 24) + ((c2 >>> 24) - (c1 >>> 24)) * k);
        int r = Math.round(((c1 >> 16) & 255) + (((c2 >> 16) & 255) - ((c1 >> 16) & 255)) * k);
        int g = Math.round(((c1 >> 8) & 255) + (((c2 >> 8) & 255) - ((c1 >> 8) & 255)) * k);
        int b = Math.round((c1 & 255) + ((c2 & 255) - (c1 & 255)) * k);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** Режим доступности: без мигания (общий с LipstickAlert). */
    public static boolean reduceFlashes() {
        return ru.dfcraft.ClientConfig.SPEC.isLoaded() && ru.dfcraft.ClientConfig.REDUCE_FLASHES.get();
    }

    // ------------------------------------------------------------------ примитивы
    /** Скруглённый (радиус 2) прямоугольник без перекрытий — полупрозрачные цвета не «двоятся». */
    public static void rr(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        if (x2 - x1 < 5 || y2 - y1 < 5) {
            g.fill(x1, y1, x2, y2, color);
            return;
        }
        g.fill(x1 + 2, y1, x2 - 2, y1 + 1, color);
        g.fill(x1 + 1, y1 + 1, x2 - 1, y1 + 2, color);
        g.fill(x1, y1 + 2, x2, y2 - 2, color);
        g.fill(x1 + 1, y2 - 2, x2 - 1, y2 - 1, color);
        g.fill(x1 + 2, y2 - 1, x2 - 2, y2, color);
    }

    /** Стеклянная панель: цветная рамка, градиентная заливка, блик сверху. */
    public static void panel(GuiGraphics g, int x1, int y1, int x2, int y2, int accent) {
        rr(g, x1, y1, x2, y2, fade(accent, 0.45f));
        rr(g, x1 + 1, y1 + 1, x2 - 1, y2 - 1, SURFACE);
        g.fillGradient(x1 + 2, y1 + 1, x2 - 2, y2 - 1, mix(SURFACE_HI, accent, 0.12f), 0xf00d1226);
        g.fill(x1 + 3, y1 + 1, x2 - 3, y1 + 2, 0x1cffffff);
    }

    /** Мягкое свечение вокруг прямоугольника. */
    public static void glow(GuiGraphics g, int x1, int y1, int x2, int y2, int color, int layers) {
        for (int i = layers; i >= 1; i--) {
            float f = 0.10f * (layers - i + 1) / layers;
            rr(g, x1 - i, y1 - i, x2 + i, y2 + i, fade(color, f));
        }
    }

    /** Закруглённый «диск» из горизонтальных линий. */
    public static void orb(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int half = (int) Math.sqrt((double) r * r - (double) dy * dy);
            g.fill(cx - half, cy + dy, cx + half, cy + dy + 1, color);
        }
    }

    /** Рисует пиксельную иконку, возвращает её ширину. */
    public static int bitmap(GuiGraphics g, int x, int y, String[] rows, int color) {
        int w = 0;
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];
            w = Math.max(w, row.length());
            for (int c = 0; c < row.length(); c++) {
                if (row.charAt(c) == '#') g.fill(x + c, y + r, x + c + 1, y + r + 1, color);
            }
        }
        return w;
    }

    /** Рамка-виньетка по краям экрана. */
    public static void vignette(GuiGraphics g, int w, int h, int color, int steps, int thick) {
        for (int i = 0; i < steps; i++) {
            float f = 1f - i / (float) steps;
            int c = fade(color, f * f);
            int o = i * thick;
            if (o * 2 + thick * 2 >= Math.min(w, h)) break;
            g.fill(0, o, w, o + thick, c);
            g.fill(0, h - o - thick, w, h - o, c);
            g.fill(o, o + thick, o + thick, h - o - thick, c);
            g.fill(w - o - thick, o + thick, w - o, h - o - thick, c);
        }
    }

    // ------------------------------------------------------------------ текст
    public static String ellipsize(Font font, String text, int maxW) {
        if (text == null) return "";
        if (font.width(text) <= maxW) return text;
        String dots = "…";
        int limit = maxW - font.width(dots);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            if (font.width(sb.toString() + text.charAt(i)) > limit) break;
            sb.append(text.charAt(i));
        }
        return sb + dots;
    }

    /** Центрированный текст; если не влезает в maxW — масштабируется вниз (до 70%). */
    public static void drawFit(GuiGraphics g, Font font, String text, int cx, int y, int maxW, int color) {
        int tw = font.width(text);
        if (tw <= maxW) {
            g.drawString(font, text, cx - tw / 2, y, color, false);
            return;
        }
        float s = Math.max(0.7f, maxW / (float) tw);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(cx, y + (1f - s) * 4f, 0.0);
        pose.scale(s, s, 1.0f);
        String fitted = ellipsize(font, text, Math.round(maxW / s));
        g.drawString(font, fitted, -font.width(fitted) / 2, 0, color, false);
        pose.popPose();
    }

    /** Плашка с текстом. Возвращает ширину. */
    public static int chip(GuiGraphics g, Font font, int x, int y, String text, int bg, int fg) {
        int w = font.width(text) + 8;
        rr(g, x, y, x + w, y + 11, bg);
        g.drawString(font, text, x + 4, y + 2, fg, false);
        return w;
    }

    /** «Клавиша» вида [G]. Возвращает ширину. */
    public static int keycap(GuiGraphics g, Font font, int x, int y, String key) {
        int w = Math.max(11, font.width(key) + 6);
        rr(g, x, y, x + w, y + 11, 0xff3b4670);
        rr(g, x + 1, y + 1, x + w - 1, y + 9, 0xff1b2447);
        g.fill(x + 1, y + 9, x + w - 1, y + 10, 0xff0b1022);
        g.drawString(font, key, x + (w - font.width(key)) / 2 + 1, y + 1, TEXT, false);
        return w;
    }

    // ------------------------------------------------------------------ шкалы
    /**
     * Шкала 0..100. segments &gt; 1 — «пиксельные» сегменты, 0 — плавная. Цвет идёт градиентом from→to.
     */
    public static void meter(GuiGraphics g, int x, int y, int w, int h, int pct, int from, int to, int segments) {
        rr(g, x - 1, y - 1, x + w + 1, y + h + 1, INK);
        g.fill(x, y, x + w, y + h, 0xff141b33);
        int filled = Math.round(w * Math.clamp(pct, 0, 100) / 100f);
        if (filled > 0) {
            int cols = Math.max(1, filled);
            for (int i = 0; i < cols; i++) {
                float t = w <= 1 ? 1f : i / (float) (w - 1);
                g.fill(x + i, y, x + i + 1, y + h, mix(from, to, t));
            }
            g.fill(x, y, x + filled, y + 1, 0x55ffffff);
            g.fill(x, y + h - 1, x + filled, y + h, 0x33000000);
        }
        if (segments > 1) {
            float segW = w / (float) segments;
            for (int i = 1; i < segments; i++) {
                g.fill(x + Math.round(i * segW) - 1, y, x + Math.round(i * segW), y + h, 0xff0b1022);
            }
        }
    }

    // ------------------------------------------------------------------ кнопка
    public static void button(GuiGraphics g, Font font, Component label, int x, int y, int w, int h,
                              int accent, boolean active, boolean hover) {
        int a = active ? accent : 0xff3a4160;
        rr(g, x, y, x + w, y + h, hover && active ? a : fade(a, 0.55f));
        rr(g, x + 1, y + 1, x + w - 1, y + h - 1, SURFACE);
        g.fillGradient(x + 2, y + 1, x + w - 2, y + h - 1,
            mix(SURFACE_HI, a, hover && active ? 0.38f : 0.10f), hover && active ? mix(SURFACE, a, 0.18f) : SURFACE);
        g.fill(x + 3, y + 1, x + w - 3, y + 2, 0x20ffffff);
        if (active) g.fill(x + 4, y + h / 2 - 3, x + 6, y + h / 2 + 3, a);
        g.drawCenteredString(font, label, x + w / 2 + 2, y + (h - 8) / 2, active ? (hover ? 0xffffffff : TEXT) : 0xff6c7592);
    }

    /** Нажимаемая кнопка в стиле DF UI (для обычных экранов). */
    public static final class Btn extends Button {
        private final int accent;

        public Btn(Component label, int x, int y, int w, int h, int accent, Runnable action) {
            super(x, y, w, h, label, b -> action.run(), DEFAULT_NARRATION);
            this.accent = accent;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            button(g, Minecraft.getInstance().font, getMessage(), getX(), getY(), getWidth(), getHeight(),
                accent, active, active && isHoveredOrFocused());
        }
    }

    // ------------------------------------------------------------------ телефон
    /** Плитка приложения: фон + «плита» под иконку. Иконку и подпись рисует вызывающий. */
    public static void tileBase(GuiGraphics g, int x, int y, int w, int h, int accent, boolean hover) {
        rr(g, x, y, x + w, y + h, hover ? accent : fade(accent, 0.38f));
        rr(g, x + 1, y + 1, x + w - 1, y + h - 1, SURFACE);
        g.fillGradient(x + 2, y + 1, x + w - 2, y + h - 1,
            mix(SURFACE_HI, accent, hover ? 0.40f : 0.16f), mix(SURFACE, accent, hover ? 0.10f : 0.0f));
        int ip = h < 34 ? 14 : 18;
        int px1 = x + (w - ip) / 2 - 3;
        rr(g, px1, y + 1, px1 + ip + 6, y + ip + 6, fade(accent, hover ? 0.34f : 0.20f));
        g.fill(x + 4, y + 1, x + w - 4, y + 2, 0x24ffffff);
    }

    public static void badgeDot(GuiGraphics g, int cx, int cy) {
        boolean on = reduceFlashes() || (System.currentTimeMillis() / 450 & 1) == 0;
        rr(g, cx - 3, cy - 3, cx + 4, cy + 4, fade(RED, 0.35f));
        g.fill(cx - 2, cy - 1, cx + 3, cy + 2, on ? RED : 0xffb02040);
        g.fill(cx - 1, cy - 2, cx + 2, cy + 3, on ? RED : 0xffb02040);
    }

    /** Строка выбора предмета (апгрейдер/крипта). */
    public static void row(GuiGraphics g, int x, int y, int w, int h, boolean selected, boolean hover) {
        int accent = selected ? MINT : VIOLET;
        rr(g, x, y, x + w, y + h, selected ? accent : fade(accent, hover ? 0.9f : 0.35f));
        rr(g, x + 1, y + 1, x + w - 1, y + h - 1, SURFACE);
        g.fillGradient(x + 2, y + 1, x + w - 2, y + h - 1,
            mix(SURFACE_HI, accent, selected ? 0.30f : hover ? 0.22f : 0.06f), SURFACE);
    }

    public static void reelPointer(GuiGraphics g, int cx, int ry, int h) {
        g.fill(cx - 1, ry - 2, cx + 1, ry + h + 2, GOLD);
        g.fill(cx - 3, ry - 3, cx + 3, ry - 2, GOLD);
        g.fill(cx - 2, ry - 2, cx + 2, ry - 1, GOLD);
        g.fill(cx - 3, ry + h + 2, cx + 3, ry + h + 3, GOLD);
        g.fill(cx - 2, ry + h + 1, cx + 2, ry + h + 2, GOLD);
    }

    /** Корпус телефона: тень, рамка, градиентный «экран», орбы и сетка обоев, остров, индикатор «домой». */
    public static void phoneBody(GuiGraphics g, int x, int y, int w, int h, int rim, int top, int bot, boolean home) {
        for (int i = 5; i >= 1; i--) {
            rr(g, x - 2 - i, y - 1 - i, x + w + 2 + i, y + h + 3 + i, fade(0xff000000, 0.07f));
        }
        rr(g, x - 3, y - 3, x + w + 3, y + h + 3, 0xff0b0d16);
        rr(g, x - 2, y - 2, x + w + 2, y + h + 2, rim);
        rr(g, x - 1, y - 1, x + w + 1, y + h + 1, 0xff080b14);
        g.fillGradient(x + 3, y + 3, x + w - 3, y + h - 3, top, bot);

        g.enableScissor(x + 3, y + 3, x + w - 3, y + h - 3);
        int orbA = fade(rim, 0.07f);
        orb(g, x + w - 16, y + 70, 78, orbA);
        orb(g, x + w - 16, y + 70, 54, orbA);
        orb(g, x + w - 16, y + 70, 30, orbA);
        int orbB = fade(mix(rim, CYAN, 0.5f), 0.06f);
        orb(g, x + 20, y + h - 40, 70, orbB);
        orb(g, x + 20, y + h - 40, 44, orbB);
        for (int gy = y + 46; gy < y + h - 14; gy += 14) {
            for (int gx = x + 10; gx < x + w - 8; gx += 14) g.fill(gx, gy, gx + 1, gy + 1, 0x12ffffff);
        }
        g.disableScissor();

        rr(g, x + w / 2 - 26, y + 5, x + w / 2 + 26, y + 15, 0xff05070e);
        g.fill(x + w / 2 + 15, y + 8, x + w / 2 + 19, y + 12, 0xff1e3a5f);
        g.fill(x + w / 2 + 16, y + 9, x + w / 2 + 18, y + 11, 0xff3d7bd6);
        g.fill(x + w / 2 + 6, y + 9, x + w / 2 + 8, y + 11, 0xff141a2c);
        rr(g, x + w / 2 - 34, y + h - 10, x + w / 2 + 34, y + h - 6, home ? 0x33ffffff : 0xccffffff);
    }

    /** Часы, сигнал и батарея. */
    public static void statusBar(GuiGraphics g, Font font, int x, int y, int w, String clock, int bat, boolean charging) {
        g.drawString(font, clock, x + 12, y + 6, TEXT, true);
        int sigX = x + w - 76;
        for (int b = 0; b < 4; b++) {
            int bh = 2 + b * 2;
            g.fill(sigX + b * 3, y + 14 - bh, sigX + b * 3 + 2, y + 14, b < 3 ? 0xff93f5ff : 0xff3b4a6e);
        }
        int col = bat <= 0 ? RED : charging ? 0xff36f0a5 : bat <= 20 ? AMBER : GREEN;
        int bx = x + w - 56, by = y + 6;
        rr(g, bx - 1, by - 1, bx + 19, by + 9, 0xff3a4466);
        g.fill(bx, by, bx + 18, by + 8, 0xff10152a);
        g.fill(bx + 19, by + 2, bx + 21, by + 6, 0xff7f8aa8);
        int fill = Math.max(0, Math.round(16f * bat / 100f));
        if (fill > 0) {
            g.fill(bx + 1, by + 1, bx + 1 + fill, by + 7, col);
            g.fill(bx + 1, by + 1, bx + 1 + fill, by + 2, 0x66ffffff);
        }
        if (charging) bitmap(g, bx + 6, by + 1, new String[]{"..#", ".##", "###", ".##", "##."}, 0xffffffff);
        g.drawString(font, bat + "%", bx + 24, y + 6, col, false);
    }

    /** Шапка внутреннего экрана: заголовок, баланс ДК, акцентная линия. */
    public static void pageHeader(GuiGraphics g, Font font, int x, int y, int w, String title, String coins, int accent) {
        rr(g, x + 8, y + 19, x + w - 8, y + 40, fade(accent, 0.16f));
        g.fill(x + 12, y + 41, x + w - 12, y + 42, fade(accent, 0.65f));
        g.fill(x + 12, y + 42, x + w - 12, y + 43, fade(accent, 0.15f));
        g.drawCenteredString(font, Component.literal(title).withStyle(ChatFormatting.BOLD),
            x + w / 2 - 6, y + 26, mix(accent, 0xffffffff, 0.65f));
        int cw = font.width(coins);
        bitmap(g, x + w - 14 - cw - 10, y + 26, COIN, GOLD);
        g.drawString(font, coins, x + w - 14 - cw, y + 26, GOLD, false);
    }
}
''',
    'NutritionHud.java': r'''package ru.dfcraft.client;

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
''',
    'YouthHud.java': r'''package ru.dfcraft.client;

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
''',
    'LipstickAlert.java': r'''package ru.dfcraft.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;

/**
 * DF UI 3.0 — тревога «LIPSTICK»: красная виньетка, «киношная» полоса с заголовком и глитч-эффектом.
 * Поддерживается {@code reduceFlashes}: без мигания и глитча, ровная подсветка.
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class LipstickAlert {
    private static int remainingTicks;
    private static int durationTicks;

    private LipstickAlert() { }

    public static void show(int ticks) {
        durationTicks = Math.clamp(ticks, 1, 200);
        remainingTicks = durationTicks;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent.Post event) {
        if (Minecraft.getInstance().level == null) {
            remainingTicks = 0;
            durationTicks = 0;
        } else if (remainingTicks > 0) {
            remainingTicks--;
        }
    }

    public static void render(GuiGraphics graphics) {
        if (remainingTicks <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        int age = durationTicks - remainingTicks;
        boolean steady = UiKit.reduceFlashes();
        boolean bright = !steady && (age / 6 & 1) == 0;
        boolean glitch = !steady && age % 14 < 2;
        int width = mc.getWindow().getGuiScaledWidth();
        int height = mc.getWindow().getGuiScaledHeight();
        // появление за 5 тиков, исчезание за последние 10
        float vis = Math.min(1f, Math.min((age + 1) / 5f, remainingTicks / 10f));

        UiKit.vignette(graphics, width, height, UiKit.fade(bright ? 0xffff0a24 : 0xffa00016, 0.85f * vis), 16, 3);

        int cy = height / 2 - 6;
        int half = Math.round(30 * vis);
        // полоса: плотный центр + затухающие края
        graphics.fillGradient(0, cy - half - 14, width, cy - half, 0x00000000, UiKit.fade(0xff12020a, 0.85f * vis));
        graphics.fill(0, cy - half, width, cy + half, UiKit.fade(0xff12020a, 0.85f * vis));
        graphics.fillGradient(0, cy + half, width, cy + half + 14, UiKit.fade(0xff12020a, 0.85f * vis), 0x00000000);
        int line = UiKit.fade(bright ? 0xffffffff : UiKit.RED, vis);
        graphics.fill(0, cy - half, width, cy - half + 1, line);
        graphics.fill(0, cy + half - 1, width, cy + half, line);
        // бегущие шевроны по краям
        int shift = (age * 2) % 12;
        for (int i = 0; i < 6; i++) {
            int lx = 8 + i * 12 + shift;
            int rx = width - 20 - i * 12 - shift;
            int col = UiKit.fade(UiKit.RED, vis * (1f - i / 7f));
            UiKit.bitmap(graphics, lx, cy - 3, new String[]{"#..", ".#.", "..#", ".#.", "#.."}, col);
            UiKit.bitmap(graphics, rx, cy - 3, new String[]{"..#", ".#.", "#..", ".#.", "..#"}, col);
        }

        if (vis < 0.35f) return;
        Component title = Component.translatable("dfcraft.lipstick.alert.title").withStyle(ChatFormatting.BOLD);
        Component sub = Component.translatable("dfcraft.lipstick.alert.subtitle").withStyle(ChatFormatting.BOLD);
        if (glitch) {
            drawScaled(graphics, mc, title, width / 2.0 - 2.0, cy - 19.0, 3.0f, 0xffff2a44);
            drawScaled(graphics, mc, title, width / 2.0 + 2.0, cy - 17.0, 3.0f, 0xff2af5ff);
        }
        drawScaled(graphics, mc, title, width / 2.0, cy - 18.0, 3.0f, bright ? 0xffffffff : 0xffff414a);
        drawScaled(graphics, mc, sub, width / 2.0, cy + 14.0, 1.4f, bright ? 0xffffdddd : 0xffe0516a);
    }

    private static void drawScaled(GuiGraphics g, Minecraft mc, Component text, double x, double y, float scale, int color) {
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0.0);
        pose.scale(scale, scale, 1.0f);
        g.drawCenteredString(mc.font, text, 0, 0, color);
        pose.popPose();
    }
}
''',
    'TrialScreen.java': r'''package ru.dfcraft.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import ru.dfcraft.PhoneNetwork;

/**
 * DF UI 3.0 — экран испытания (мульти-выбор). Чекбоксы, горячие клавиши 1–5 и Enter,
 * счётчик выбранного. Сервер по-прежнему проверяет близость, прогресс и полный ответ.
 */
public final class TrialScreen extends Screen {
    private static final int W = 360;
    private static final int H = 238;
    private static final int ACCENT = 0xff38e7bd;

    private final String[] options;
    private final boolean[] selected = new boolean[5];
    private final String feedback;

    private TrialScreen(String[] options, String feedback) {
        super(Component.translatable("dfcraft.trial.title"));
        this.options = options.clone();
        this.feedback = feedback;
    }

    public static void receive(PhoneNetwork.Trial trial) {
        Minecraft mc = Minecraft.getInstance();
        if (trial.close()) {
            if (mc.screen instanceof TrialScreen) mc.setScreen(null);
        } else {
            mc.setScreen(new TrialScreen(trial.options(), trial.feedback()));
        }
    }

    private int left() { return width / 2 - W / 2; }
    private int top() { return height / 2 - H / 2; }

    private int count() {
        int n = 0;
        for (boolean b : selected) if (b) n++;
        return n;
    }

    private void submit() {
        StringBuilder answer = new StringBuilder();
        for (int i = 0; i < selected.length; i++) if (selected[i]) answer.append(i + 1);
        PhoneNetwork.send("trial_answer", answer.toString());
    }

    @Override
    protected void init() {
        int x = left(), y = top();
        for (int i = 0; i < 5; i++) {
            final int row = i;
            addRenderableWidget(new OptionRow(row, x + 10, y + 74 + i * 24, W - 20, 21));
        }
        addRenderableWidget(new UiKit.Btn(Component.translatable("dfcraft.ui.check"),
            x + 10, y + H - 28, (W - 26) / 2, 20, ACCENT, this::submit));
        addRenderableWidget(new UiKit.Btn(Component.translatable("dfcraft.ui.close"),
            x + 16 + (W - 26) / 2, y + H - 28, (W - 26) / 2, 20, 0xff6b8cff, this::onClose));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_5) {
            int i = keyCode - GLFW.GLFW_KEY_1;
            selected[i] = !selected[i];
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            submit();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        g.fillGradient(0, 0, width, height, 0x90060814, 0x50060814);
        int x = left(), y = top();
        UiKit.glow(g, x, y, x + W, y + H, ACCENT, 4);
        UiKit.panel(g, x, y, x + W, y + H, ACCENT);

        // шапка
        g.fillGradient(x + 2, y + 2, x + W - 2, y + 25, UiKit.fade(ACCENT, 0.22f), 0x00000000);
        g.fill(x + 8, y + 25, x + W - 8, y + 26, UiKit.fade(ACCENT, 0.7f));
        UiKit.bitmap(g, x + 12, y + 9, UiKit.CHECK, ACCENT);
        g.drawString(font, title.copy().withStyle(ChatFormatting.BOLD), x + 24, y + 9, 0xffb8e8e6, true);
        String counter = "Выбрано: " + count() + "/5";
        UiKit.chip(g, font, x + W - 12 - (font.width(counter) + 8), y + 7, counter,
            count() > 0 ? UiKit.fade(ACCENT, 0.3f) : 0x66202a48, count() > 0 ? 0xffd6fff5 : UiKit.MUTED);

        // задание
        UiKit.rr(g, x + 10, y + 31, x + W - 10, y + 68, 0xaa05070e);
        g.fill(x + 10, y + 33, x + 12, y + 66, UiKit.fade(ACCENT, 0.8f));
        g.drawWordWrap(font, Component.translatable("dfcraft.trial.task"), x + 18, y + 35, W - 36, 0xffffffff);

        super.render(g, mx, my, partial);

        if (!feedback.isEmpty()) {
            int fw = font.width(feedback) + 14;
            int fx = x + (W - fw) / 2;
            UiKit.rr(g, fx, y + H - 44, fx + fw, y + H - 32, UiKit.fade(UiKit.RED, 0.28f));
            g.drawCenteredString(font, feedback, x + W / 2, y + H - 42, 0xffff9aa8);
        } else {
            g.drawCenteredString(font, "Клавиши 1\u20135 \u2014 выбор \u00B7 Enter \u2014 проверить", x + W / 2, y + H - 42, UiKit.DIM);
        }
    }

    // Screen.render may invoke this again just before it draws widgets.
    // Never let the default screen blur post-process the already drawn UI.
    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) { }
    @Override public boolean isPauseScreen() { return false; }

    /** Строка варианта с чекбоксом и номером. */
    private final class OptionRow extends Button {
        private final int index;

        OptionRow(int index, int x, int y, int w, int h) {
            super(x, y, w, h, Component.literal(options[index]), b -> { }, DEFAULT_NARRATION);
            this.index = index;
        }

        @Override
        public void onPress() {
            selected[index] = !selected[index];
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partial) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean on = selected[index];
            boolean hover = isHoveredOrFocused();
            var font = Minecraft.getInstance().font;
            UiKit.row(g, x, y, w, h, on, hover);
            // чекбокс
            int bx = x + 6, by = y + (h - 11) / 2;
            UiKit.rr(g, bx, by, bx + 11, by + 11, on ? ACCENT : 0xff3b4670);
            UiKit.rr(g, bx + 1, by + 1, bx + 10, by + 10, on ? 0xff0e3a33 : 0xff0b1022);
            if (on) UiKit.bitmap(g, bx + 2, by + 3, UiKit.CHECK, 0xffffffff);
            // номер и текст
            g.drawString(font, Integer.toString(index + 1), x + 22, y + (h - 8) / 2, on ? ACCENT : UiKit.DIM, false);
            var lines = font.split(getMessage(), w - 44);
            int ty = lines.size() > 1 ? y + 2 : y + (h - 8) / 2;
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                g.drawString(font, lines.get(i), x + 34, ty + i * 9, on ? 0xffffffff : 0xffdbe6ff, false);
            }
        }
    }
}
''',
}

REPLACED = ["NutritionHud.java", "YouthHud.java", "LipstickAlert.java", "TrialScreen.java"]

DOC = """# DF UI 3.0 «Neon Glass»

Единый визуальный язык интерфейса DFCraftPlus. Применён скриптом `apply_dfcraft_ui.py`.

* `client/UiKit.java` — палитра, панели, шкалы, кнопки, пиксельные иконки, виньетка.
* `client/NutritionHud.java` — карточка Vitals (дофамин, зависимость, K⁺, белок), предупреждение о белке.
* `client/YouthHud.java` — тосты телефона (детокс, батарея, звонок, сообщение, доставка) и карточка LIVE.
* `client/LipstickAlert.java` — тревога LIPSTICK (учитывает `reduceFlashes`).
* `client/TrialScreen.java` — экран испытания: чекбоксы, клавиши 1–5, Enter.
* `client/PhoneScreen.java` — рестайлинг телефона без изменения раскладки и сетевых действий.

Откат: `python3 apply_dfcraft_ui.py --revert`.
"""


# ---------------------------------------------------------------------------------------------
# Патчи PhoneScreen.java. Сопоставление нечувствительно к пробелам/переносам.
# ---------------------------------------------------------------------------------------------
def ws(text):
    return r"\s+".join(re.escape(t) for t in text.split())


PATCHES = [
    # (название, regex-образец, замена, флаги)
    ("rr: скругление без двойной прозрачности",
     ws("g.fill(x1 + 2, y1, x2 - 2, y2, color); g.fill(x1 + 1, y1 + 1, x2 - 1, y2 - 1, color); g.fill(x1, y1 + 2, x2, y2 - 2, color);"),
     "UiKit.rr(g, x1, y1, x2, y2, color);", 0),

    ("Pill: стеклянная кнопка",
     ws("rr(g, x, y, x + w, y + h, hover ? withAlpha(accent, 0xff) : withAlpha(accent, 0x70));")
     + r".*?" + ws("active ? 0xffffffff : 0xff6c7592);"),
     "UiKit.button(g, Minecraft.getInstance().font, getMessage(), x, y, w, h, accent, active, hover);", re.S),

    ("AppTile: фон плитки",
     ws("rr(g, x, y, x + w, y + h, withAlpha(accent, hover ? 0xff : 0x55)); rr(g, x + 1, y + 1, x + w - 1, y + h - 1, hover ? 0xf02a3358 : 0xe0121830);"),
     "UiKit.tileBase(g, x, y, w, h, accent, hover);", 0),

    ("AppTile: подпись",
     ws("g.drawCenteredString(mc.font, label, x + w / 2, y + h - 10, 0xfff0f6ff);"),
     "UiKit.drawFit(g, mc.font, label, x + w / 2, y + h - 10, w - 2, hover ? 0xffffffff : 0xffdbe6ff);", 0),

    ("AppTile: бейдж уведомления",
     ws("g.fill(x + w - 8, y + 3, x + w - 3, y + 8, 0xffff3b5c);"),
     "UiKit.badgeDot(g, x + w - 6, y + 5);", 0),

    ("ItemRow: строка предмета",
     ws("rr(g, x, y, x + w, y + h, selected ? 0xff38e7bd : hover ? 0xff6b8cff : 0x806b8cff); rr(g, x + 1, y + 1, x + w - 1, y + h - 1, selected ? 0xf01c3a46 : hover ? 0xf0283058 : 0xf0141a32);"),
     "UiKit.row(g, x, y, w, h, selected, hover);", 0),

    ("bar(): сегментированная шкала",
     ws("g.fill(x, y, x + w, y + 6, 0xff05070e);") + r".*?" + ws("g.fill(x + 1, y + 1, x + 1 + filled, y + 2, 0x55ffffff); }"),
     "UiKit.meter(g, x + 1, y + 1, w - 2, 4, value, UiKit.mix(color, 0xff000000, 0.35f), color, 20);", re.S),

    ("render(): затемнение фона",
     ws("g.fill(0, 0, width, height, 0x70000000);"),
     "g.fillGradient(0, 0, width, height, 0xa0050712, 0x60050712);", 0),

    ("render(): корпус + строка состояния",
     r"//\s*Корпус.*?" + ws('g.drawString(font, bat + "%", bx + 22, y + 6, batCol, false);'),
     "Minecraft mc = Minecraft.getInstance();\n"
     "        UiKit.phoneBody(g, x, y, PW, PH, skinRim[sk], skinTop[sk], skinBot[sk], page.equals(\"home\"));\n"
     "        long dayTime = mc.level == null ? 0L : (mc.level.getDayTime() + 6000L) % 24000L;\n"
     "        String clock = String.format(\"%02d:%02d\", (int) (dayTime / 1000L), (int) ((dayTime % 1000L) * 60L / 1000L));\n"
     "        UiKit.statusBar(g, font, x, y, PW, clock, Math.clamp(ex.battery(), 0, 100), ex.charging());", re.S),

    ("render(): карточка входящего звонка",
     ws("rr(g, x + 12, y + 38, x + PW - 12, y + 120, 0xaa1a1228);"),
     "UiKit.panel(g, x + 12, y + 38, x + PW - 12, y + 120, ring ? 0xffff4757 : 0xffffa502);", 0),

    ("renderHome(): карточка показателей",
     r"//\s*Карточка показателей.*?" + ws('g.drawString(font, coins, x + PW - 16 - font.width(coins), y + 52, 0xffffe066, false);'),
     "// Карточка показателей (DF UI 3.0)\n"
     "        UiKit.panel(g, x + 10, y + 20, x + PW - 10, y + 68, UiKit.VIOLET);\n"
     "        boolean known = state.dopamine() >= 0;\n"
     "        String dopLabel = state.sugarVision() ? \"Счастье\" : \"Дофамин\";\n"
     "        g.drawString(font, dopLabel, x + 16, y + 25, 0xff9ef7ff, false);\n"
     "        bar(g, x + 80, y + 26, 70, known ? state.dopamine() : 0, 0xff9b5cff);\n"
     "        g.drawString(font, known ? state.dopamine() + \"%\" : \"?\", x + 156, y + 25, 0xffe6dcff, false);\n"
     "        g.drawString(font, \"Зависимость\", x + 16, y + 37, 0xffffb3a8, false);\n"
     "        bar(g, x + 80, y + 38, 70, ex.addiction(), 0xffff5a4a);\n"
     "        g.drawString(font, ex.addiction() + \"%\", x + 156, y + 37, 0xffffd5cf, false);\n"
     "        String coins = state.hypeCoins() + \" ДК\";\n"
     "        UiKit.bitmap(g, x + 16, y + 52, UiKit.COIN, UiKit.GOLD);\n"
     "        g.drawString(font, \"Дофаминовые койны\", x + 27, y + 53, 0xffc9d6ee, false);\n"
     "        UiKit.chip(g, font, x + PW - 16 - font.width(coins) - 8, y + 50, coins, 0xff3a2d0c, UiKit.GOLD);", re.S),

    ("renderHome(): карточка сообщения",
     ws("rr(g, x + 10, y + 70, x + PW - 10, y + 113, 0xcc162244); g.fill(x + 12, y + 72, x + 15, y + 111, 0xff36d7f4);"),
     "UiKit.panel(g, x + 10, y + 70, x + PW - 10, y + 113, 0xff36d7f4);\n"
     "            g.fill(x + 13, y + 73, x + 15, y + 110, 0xff36d7f4);", 0),

    ("renderPage(): шапка страницы",
     ws("g.drawCenteredString(font, Component.literal(pageTitle()).withStyle(ChatFormatting.BOLD), x + PW / 2, y + 26, 0xffa9fff2);")
     + r"\s*" + ws('String coins = state.hypeCoins() + " ДК";') + r"\s*"
     + ws("g.drawString(font, coins, x + PW - 14 - font.width(coins), y + 26, 0xffffe066, false);") + r"\s*"
     + ws("g.fill(x + 12, y + 41, x + PW - 12, y + 42, withAlpha(acc, 0x99));"),
     "String coins = state.hypeCoins() + \" ДК\";\n"
     "        UiKit.pageHeader(g, font, x, y, PW, pageTitle(), coins, acc);", 0),

    ("renderPage(): панель чата",
     ws("rr(g, x + 12, boxTop, x + PW - 12, boxTop + (group ? 86 : 84), 0xcc121d32);"),
     "UiKit.panel(g, x + 12, boxTop, x + PW - 12, boxTop + (group ? 86 : 84), octopus ? 0xff38e7bd : 0xffff4f9a);", 0),

    ("renderPage(): панель статуса",
     ws("rr(g, x + 12, y + 228, x + PW - 12, y + 264, 0xcc10172d); g.fill(x + 12, y + 230, x + 14, y + 262, 0xfff782d1);"),
     "UiKit.panel(g, x + 12, y + 228, x + PW - 12, y + 264, 0xfff782d1);\n"
     "            g.fill(x + 14, y + 231, x + 16, y + 261, 0xfff782d1);", 0),

    ("drawReel(): ячейки колеса",
     ws("g.fill(cx0 + 1, ry + 1, cx0 + cell - 1, ry + h - 1, reelColor(mult));"),
     "g.fillGradient(cx0 + 1, ry + 1, cx0 + cell - 1, ry + h - 1, UiKit.mix(reelColor(mult), 0xffffffff, 0.22f), reelColor(mult));", 0),

    ("drawReel(): указатель",
     ws("g.fill(center - 1, ry - 2, center + 1, ry + h + 2, 0xffffe066);"),
     "UiKit.reelPointer(g, center, ry, h);", 0),
]


# ---------------------------------------------------------------------------------------------
def find_client_dir(repo: Path) -> Path:
    d = repo / CLIENT_REL
    if not d.is_dir():
        sys.exit(f"[ошибка] не найден {d}\n"
                 f"         запустите скрипт из корня репозитория DFCraftPlus или укажите --repo")
    return d


def apply_patches(source: str):
    """Возвращает (новый текст, список ошибок)."""
    errors = []
    for name, pattern, replacement, flags in PATCHES:
        matches = list(re.finditer(pattern, source, flags))
        if len(matches) != 1:
            errors.append(f"  - «{name}»: найдено совпадений {len(matches)} (ожидалось 1)")
            continue
        source = re.sub(pattern, lambda _m, r=replacement: r, source, count=1, flags=flags)
    return source, errors


def do_apply(repo: Path, dry: bool):
    client = find_client_dir(repo)
    phone = client / "PhoneScreen.java"
    for name in REPLACED + ["PhoneScreen.java"]:
        if not (client / name).is_file():
            sys.exit(f"[ошибка] нет файла {client / name}")

    already = MARKER in phone.read_text(encoding="utf-8")
    patched_text = None
    if already:
        print("[i] PhoneScreen.java уже содержит UiKit — патч телефона пропущен (идемпотентность).")
    else:
        patched_text, errors = apply_patches(phone.read_text(encoding="utf-8"))
        if errors:
            print("[ошибка] PhoneScreen.java отличается от ожидаемой версии, не найдены якоря:")
            print("\n".join(errors))
            print("Ничего не изменено. Обновите репозиторий (git pull) или напишите разработчику скрипта.")
            sys.exit(2)

    print(f"[ok] все якоря PhoneScreen.java найдены ({len(PATCHES)} патчей)" if not already else "")
    if dry:
        print("[dry-run] изменения не записывались.")
        return

    backup = repo / BACKUP_DIR
    backup.mkdir(exist_ok=True)
    for name in REPLACED + ["PhoneScreen.java"]:
        dst = backup / name
        if not dst.exists():
            shutil.copy2(client / name, dst)
    print(f"[ok] оригиналы сохранены в {BACKUP_DIR}/")

    for name, text in NEW_FILES.items():
        (client / name).write_text(text, encoding="utf-8", newline="\n")
        print(f"[ok] записан {name}")
    if patched_text is not None:
        phone.write_text(patched_text, encoding="utf-8", newline="\n")
        print("[ok] PhoneScreen.java пропатчен")

    docs = repo / "docs"
    docs.mkdir(exist_ok=True)
    (docs / "UI_REWORK.md").write_text(DOC, encoding="utf-8", newline="\n")

    print("\nГотово. Дальше:\n  cd forge-mod && ./gradlew build\n  ./gradlew runClient   # посмотреть в игре")
    print("Откат: python3 apply_dfcraft_ui.py --revert")


def do_revert(repo: Path):
    client = find_client_dir(repo)
    backup = repo / BACKUP_DIR
    if not backup.is_dir():
        sys.exit("[ошибка] нет папки .ui-rework-backup — нечего откатывать")
    for f in backup.glob("*.java"):
        shutil.copy2(f, client / f.name)
        print(f"[ok] восстановлен {f.name}")
    kit = client / "UiKit.java"
    if kit.exists():
        kit.unlink()
        print("[ok] удалён UiKit.java")
    print("Откат выполнен. Папку .ui-rework-backup можно удалить вручную.")


def main():
    ap = argparse.ArgumentParser(description="DF UI 3.0 — установщик интерфейса DFCraftPlus")
    ap.add_argument("--repo", default=".", help="корень репозитория (по умолчанию текущая папка)")
    ap.add_argument("--dry-run", action="store_true", help="только проверить якоря")
    ap.add_argument("--revert", action="store_true", help="откатить изменения из .ui-rework-backup")
    args = ap.parse_args()
    repo = Path(args.repo).resolve()
    if args.revert:
        do_revert(repo)
    else:
        do_apply(repo, args.dry_run)


if __name__ == "__main__":
    main()
