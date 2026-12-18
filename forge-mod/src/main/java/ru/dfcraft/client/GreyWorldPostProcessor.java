package ru.dfcraft.client;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import org.slf4j.Logger;
import ru.dfcraft.ClientConfig;

/** Renderer-specific post-processing supporting AbandonedWorld desaturation and Vodka Husky hallucination shader. */
final class GreyWorldPostProcessor {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation GREY = ResourceLocation.fromNamespaceAndPath("dfcraft", "shaders/post/grey_world.json");
    private static final ResourceLocation STOP = ResourceLocation.fromNamespaceAndPath("dfcraft", "shaders/post/time_stop.json");
    private static final ResourceLocation VODKA = ResourceLocation.fromNamespaceAndPath("dfcraft", "shaders/post/vodka_trip.json");
    private static PostChain chain;
    private static ResourceLocation loaded;
    private static ResourceLocation failed;
    private static int width, height;
    private static float amount;
    private static float tripTime;

    private GreyWorldPostProcessor() { }

    static void reset() {
        close();
        failed = null;
    }

    private static void close() {
        if (chain != null) chain.close();
        chain = null;
        loaded = null;
        width = height = 0;
        amount = 0;
    }

    static void tick(TickEvent.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) reset();
        else tripTime += 0.05f;
    }

    static void render(RenderLevelStageEvent event) {
        if (OptiFineCompat.shouldDisableOwnPostProcessing()) {
            reset();
            return;
        }
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) { reset(); return; }

        int vodkaTicks = PhoneClientState.extra().vodkaTripTicks();
        boolean vodkaTrip = vodkaTicks > 0;
        // Заброшенный мир цветной: серый фильтр включают только механики Ди (торг, низкий дофамин).
        boolean grey = false;
        int dopamine = PhoneClientState.get().dopamine();
        boolean free = PhoneClientState.get().dopamine() < 0; // сервер шлёт -1 после «Свободы»
        boolean bargain = PhoneClientState.get().diBargain() && !free;
        boolean narcoticEffect = PhoneClientState.get().sugarVision() && !grey;
        boolean low = !grey && dopamine >= 0 && dopamine < 9;
        boolean greyRequested = !vodkaTrip && !narcoticEffect && (bargain || grey || low) &&
            ClientConfig.GREY_ENABLED.get() && ClientConfig.GREY_INTENSITY.get() > 0;

        // Остановленное время Сандевистана: экран серый и у того, кто его включил, и у замороженных.
        boolean timeStop = !vodkaTrip && ClientConfig.GREY_ENABLED.get() && TimeStopClient.screenGrey();
        ResourceLocation desired = vodkaTrip ? VODKA : (timeStop ? STOP : (greyRequested ? GREY : null));
        if (desired == null) {
            close();
            failed = null;
            return;
        }
        if (!desired.equals(loaded)) {
            close();
            if (desired.equals(failed)) return;
            try {
                chain = new PostChain(mc.getTextureManager(), mc.getResourceManager(), mc.getMainRenderTarget(), desired);
                loaded = desired;
                failed = null;
            } catch (Exception e) {
                failed = desired;
                LOGGER.error("DFcraft: failed to load post effect {}.", desired, e);
                return;
            }
        }
        int w = mc.getMainRenderTarget().width, h = mc.getMainRenderTarget().height;
        try {
            if (w != width || h != height) { chain.resize(w, h); width = w; height = h; }
            if (vodkaTrip) {
                float target = Math.min(1.0f, vodkaTicks / 80.0f);
                amount = Math.min(1.0f, Math.max(0.1f, target));
                chain.setUniform("Intensity", amount);
                chain.setUniform("Time", tripTime);
            } else if (timeStop) {
                amount = Math.min(1.0f, amount + 0.06f);
                chain.setUniform("Intensity", amount);
            } else {
                float target = bargain ? 1f : ClientConfig.GREY_INTENSITY.get().floatValue();
                amount = Math.min(target, amount + 0.025f);
                chain.setUniform("Intensity", amount);
            }
            chain.process(event.getPartialTick());
            mc.getMainRenderTarget().bindWrite(true);
        } catch (RuntimeException e) {
            LOGGER.error("DFcraft: post effect {} failed during rendering.", desired, e);
            close();
            failed = desired;
            mc.getMainRenderTarget().bindWrite(true);
        }
    }
}
