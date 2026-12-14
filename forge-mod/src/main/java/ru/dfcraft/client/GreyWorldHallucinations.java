package ru.dfcraft.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;

/** Peripheral hallucinations (fleeting silhouettes of Di/Nazar + fake notification chimes) & craving pulses. */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class GreyWorldHallucinations {
    private static final ResourceLocation DI_TEX = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/entity/di.png");
    private static final ResourceLocation NAZAR_TEX = ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "textures/entity/batyok_boss.png");

    private static int silhouetteTicks;
    private static boolean silhouetteRight;
    private static boolean silhouetteNazar;
    private static int cravingPulseTicks;
    private static int nextEventCooldown = 200;

    private GreyWorldHallucinations() { }

    public static void trigger(int kind, int intensity) {
        if (kind == 3) {
            cravingPulseTicks = 28;
        } else {
            silhouetteTicks = 16;
            silhouetteRight = (kind & 1) == 0;
            silhouetteNazar = (kind & 2) != 0;
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            silhouetteTicks = 0;
            cravingPulseTicks = 0;
            return;
        }
        if (silhouetteTicks > 0) silhouetteTicks--;
        if (cravingPulseTicks > 0) cravingPulseTicks--;

        int dop = PhoneClientState.get().dopamine();
        int add = PhoneClientState.extra().addiction();
        boolean distressed = dop >= 0 && (dop <= 25 || add >= 65);
        if (!distressed) return;

        if (--nextEventCooldown <= 0) {
            nextEventCooldown = 260 + mc.level.random.nextInt(220);
            if (mc.level.random.nextFloat() < 0.65f) {
                silhouetteTicks = 15;
                silhouetteRight = mc.level.random.nextBoolean();
                silhouetteNazar = mc.level.random.nextBoolean();
            } else {
                // Fake notification hallucination chime
                mc.level.playLocalSound(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                    SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 0.35f, 1.45f, false);
            }
        }
    }

    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();

        if (cravingPulseTicks > 0) {
            float alpha = (cravingPulseTicks / 28.0f) * 0.35f;
            int a = Math.clamp(Math.round(alpha * 255f), 0, 255);
            int col = (a << 24) | 0x9b186a;
            g.fill(0, 0, w, 12, col);
            g.fill(0, h - 12, w, h, col);
            g.fill(0, 12, 12, h - 12, col);
            g.fill(w - 12, 12, w, h - 12, col);
        }

        if (silhouetteTicks > 0) {
            float fade = silhouetteTicks > 8 ? (16 - silhouetteTicks) / 8.0f : silhouetteTicks / 8.0f;
            float alpha = Math.clamp(fade * 0.52f, 0.0f, 0.55f);
            ResourceLocation tex = silhouetteNazar ? NAZAR_TEX : DI_TEX;
            int sx = silhouetteRight ? w - 42 : -14;
            int sy = h / 2 - 48;
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(0.08f, 0.08f, 0.12f, alpha);
            // Draw tall shadowy head + torso silhouette from skin texture
            g.blit(tex, sx + 12, sy, 32, 32, 8, 8, 8, 8, 64, 64);
            g.blit(tex, sx + 4, sy + 32, 48, 72, 20, 20, 8, 12, 64, 64);
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        }
    }
}
