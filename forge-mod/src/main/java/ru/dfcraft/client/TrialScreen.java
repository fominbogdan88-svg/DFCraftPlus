package ru.dfcraft.client;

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
