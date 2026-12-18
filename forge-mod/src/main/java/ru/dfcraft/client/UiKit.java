package ru.dfcraft.client;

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
