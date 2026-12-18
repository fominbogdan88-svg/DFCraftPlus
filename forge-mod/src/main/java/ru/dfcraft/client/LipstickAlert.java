package ru.dfcraft.client;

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
