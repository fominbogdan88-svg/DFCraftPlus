package ru.dfcraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.ForgeLayeredDraw;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.api.distmarker.Dist;
import org.lwjgl.glfw.GLFW;
import ru.dfcraft.DFcraft;
import ru.dfcraft.SandevistanService;

/**
 * Client half of the Sandevistan: V key, cyan field overlay with a charge
 * bar, and registration of the back shell layer on every player skin.
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SandevistanClient {
    public static final KeyMapping KEY = new KeyMapping(
            "key.dfcraft.sandevistan", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.dfcraft");

    /** Client-side cooldown tracker for the charge bar (server tag is not synced). */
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
        MobEffectInstance active = SandevistanService.activeEffect(mc.player);
        int barX = w / 2 - 90;
        int barY = h - 46;
        if (active != null) {
            // Cyan field wash + boost charge bar (remaining duration).
            graphics.fill(0, 0, w, h, 0x1600D8FF);
            float frac = Math.min(1.0F, active.getDuration() / (float) SandevistanService.DURATION);
            graphics.fill(barX - 1, barY - 1, barX + 181, barY + 7, 0xC0000000);
            graphics.fill(barX, barY, barX + (int) (180 * frac), barY + 6, 0xFF33FFEE);
            return;
        }
        if (cooldownUntilMs > 0L) {
            float frac = Math.min(1.0F, (cooldownUntilMs - System.currentTimeMillis())
                    / (float) (SandevistanService.COOLDOWN * 50L));
            if (frac > 0.0F) {
                graphics.fill(barX - 1, barY - 1, barX + 181, barY + 7, 0xC0000000);
                graphics.fill(barX, barY, barX + (int) (180 * frac), barY + 6, 0x99FF5533);
            }
        }
    }

    /** Tick and input run on the game bus; the MOD bus above only accepts IModBusEvent types. */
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
                // Effect just ended: start the local 35 s cooldown bar.
                wasActive = false;
                cooldownUntilMs = System.currentTimeMillis() + SandevistanService.COOLDOWN * 50L;
            }
        }
    }
}
