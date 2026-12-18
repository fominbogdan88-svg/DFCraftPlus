package ru.dfcraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.ForgeLayeredDraw;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import ru.dfcraft.DFcraft;
import ru.dfcraft.SandevistanService;

/**
 * Клиентская часть Сандевистана: клавиша V, регистрация слоя спины,
 * HUD — шкала заряда/перезарядки и ряд иконок способностей (серый экран — постпроцесс).
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SandevistanClient {
    public static final KeyMapping KEY = new KeyMapping(
            "key.dfcraft.sandevistan", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.dfcraft");

    /** Порядок = порядок слева направо в HUD. Файлы: textures/gui/sandevistan/<name>.png (16x16). */
    private static final String[] ABILITY_ICONS = {
            "time_dilation", "afterimage", "overclock", "kinetic_strike", "kill_extend", "overload"
    };
    private static final ResourceLocation[] ICONS = new ResourceLocation[ABILITY_ICONS.length];

    static {
        for (int i = 0; i < ICONS.length; i++) {
            ICONS[i] = ResourceLocation.fromNamespaceAndPath(
                    DFcraft.ID, "textures/gui/sandevistan/" + ABILITY_ICONS[i] + ".png");
        }
    }

    private static long cooldownUntilMs;
    private static boolean wasActive;

    private SandevistanClient() {
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(KEY);
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(SandevistanBackModel.LAYER, SandevistanBackModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        SandevistanBackLayer.addToSkins(event);
    }

    @SubscribeEvent
    public static void onOverlay(AddGuiOverlayLayersEvent event) {
        event.getLayeredDraw().add(ForgeLayeredDraw.VANILLA_ROOT,
                ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "sandevistan_filter"),
                SandevistanClient::renderOverlay);
    }

    private static void renderOverlay(GuiGraphics graphics, Object deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();
        // Серый экран остановленного времени рисует постпроцесс (GreyWorldPostProcessor). Если он выключен
        // (OptiFine), остаётся хотя бы тусклая серая плёнка.
        if (TimeStopClient.screenGrey() && OptiFineCompat.shouldDisableOwnPostProcessing()) {
            graphics.fill(0, 0, w, h, 0x55808080);
        }
        if (!SandevistanService.isInstalled(mc.player)) {
            return;
        }
        MobEffectInstance active = SandevistanService.activeEffect(mc.player);
        int barX = w / 2 - 90;
        int barY = h - 46;
        boolean ready = active == null && System.currentTimeMillis() >= cooldownUntilMs;

        if (active != null) {
            // Шкала оставшегося времени (мир при этом серый — см. TimeStopClient.screenGrey()).
            float frac = Math.min(1.0F, active.getDuration() / (float) SandevistanService.DURATION);
            graphics.fill(barX - 1, barY - 1, barX + 181, barY + 7, 0xC0000000);
            graphics.fill(barX, barY, barX + (int) (180 * frac), barY + 6, 0xFF33FFEE);
        } else if (cooldownUntilMs > System.currentTimeMillis()) {
            float frac = Math.min(1.0F, (cooldownUntilMs - System.currentTimeMillis()) / (SandevistanService.COOLDOWN * 50.0F));
            graphics.fill(barX - 1, barY - 1, barX + 181, barY + 7, 0xC0000000);
            graphics.fill(barX, barY, barX + (int) (180 * (1.0F - frac)), barY + 6, 0x99FF5533);
        }

        // Ряд иконок способностей над шкалой: активные — ярко, перезарядка — приглушены.
        int iconsW = ICONS.length * 18;
        int x0 = w / 2 - iconsW / 2;
        int y0 = barY - 20;
        for (int i = 0; i < ICONS.length; i++) {
            boolean lit = active != null || ready;
            // «Перегрузка» (последняя) горит только во время отката.
            if (i == ICONS.length - 1) {
                lit = active == null && !ready;
            }
            graphics.setColor(1.0F, 1.0F, 1.0F, lit ? 1.0F : 0.35F);
            graphics.blit(ICONS[i], x0 + i * 18, y0, 0.0F, 0.0F, 16, 16, 16, 16);
        }
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** Тик и ввод — на игровой шине (MOD-шина принимает только IModBusEvent). */
    @Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
    public static final class Tick {
        private Tick() {
        }

        @SubscribeEvent
        public static void onClientTick(TickEvent.ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) {
                return;
            }
            while (KEY.consumeClick()) {
                mc.player.connection.sendCommand("sandevistan");
            }
            boolean active = SandevistanService.hasSand(mc.player);
            if (active) {
                wasActive = true;
                cooldownUntilMs = 0L;
            } else if (wasActive) {
                wasActive = false;
                cooldownUntilMs = System.currentTimeMillis() + SandevistanService.COOLDOWN * 50L;
            }
        }
    }
}
