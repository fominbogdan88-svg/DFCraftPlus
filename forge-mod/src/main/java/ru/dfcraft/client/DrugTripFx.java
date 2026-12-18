package ru.dfcraft.client;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import ru.dfcraft.DFcraft;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Клиентские галлюцинации от наркотиков (патч B3). Сервер и другие игроки ничего не видят.
 * Единственный вход — receive(tier, ticks) из пакета DrugTripPacket.
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class DrugTripFx {
    private static final int FADE_TICKS = 60;                     // 3 секунды

    private static int tier;
    private static int remaining;
    private static float fade;
    private static float time;
    private static int colorMode;                                 // 0 розовый, 1 фиолетовый, 2 кислотный
    private static boolean grassOn;
    private static int nextSound = 200;
    private static final RandomSource RND = RandomSource.create();
    private static final List<ItemEntity> DIAMONDS = new ArrayList<>();
    private static final List<Entity> SHADOWS = new ArrayList<>();
    private static final List<int[]> DELAYED = new ArrayList<>(); // {ticks, kind, arg}

    private static TextureTarget ghost;
    private static long lastGhostNs;

    private DrugTripFx() { }

    public static void receive(int newTier, int ticks) {
        try {
            if (newTier <= 0 || ticks <= 0) { remaining = Math.min(remaining, FADE_TICKS); return; }
            if (tier == 0 || remaining <= 0) colorMode = RND.nextInt(3);
            tier = Math.max(newTier, remaining > 0 ? tier : 0);
            remaining = ticks;
        } catch (Throwable t) {
            com.mojang.logging.LogUtils.getLogger().error("DrugTripFx.receive failed", t);
        }
    }

    static boolean active() { return tier > 0 && fade > 0.001f; }

    /** «Чёрная» (tier 3) действует прямо сейчас — включает салюты, дождь из самоцветов и фейки в инвентаре. */
    static boolean blackActive() { return tier >= 3 && fade > 0.05f; }

    /** Плавная сила эффекта 0..1 (нарастает при старте, затухает в конце). */
    static float strength() { return fade; }

    private static float[] tint() {
        return switch (colorMode) {
            case 0 -> new float[]{1.0f, 0.35f, 0.7f};
            case 1 -> new float[]{0.55f, 0.2f, 0.95f};
            default -> new float[]{0.55f, 1.0f, 0.1f};
        };
    }

    private static void clearAll() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            for (ItemEntity d : DIAMONDS) mc.level.removeEntity(d.getId(), Entity.RemovalReason.DISCARDED);
            for (Entity s : SHADOWS) mc.level.removeEntity(s.getId(), Entity.RemovalReason.DISCARDED);
        }
        DIAMONDS.clear(); SHADOWS.clear(); DELAYED.clear();
        if (grassOn) { grassOn = false; if (mc.levelRenderer != null) mc.levelRenderer.allChanged(); }
        tier = 0; remaining = 0; fade = 0;
    }

    // ---------------------------------------------------------------- тик
    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) { if (tier != 0) clearAll(); return; }
        if (tier == 0) return;
        if (mc.isPaused()) return;
        if (remaining > 0) remaining--;
        float target = remaining > FADE_TICKS ? 1f : remaining / (float) FADE_TICKS;
        fade = remaining > FADE_TICKS ? Math.min(1f, fade + 0.05f) : target;
        time += 0.05f;
        if (remaining <= 0 && fade <= 0.001f) { clearAll(); return; }

        boolean grass = fade > 0.5f;
        if (grass != grassOn) { grassOn = grass; mc.levelRenderer.allChanged(); }   // перекраска травы

        if (tier >= 3) { diamonds(mc); shadows(mc); skyDrift(mc); }
        if (tier >= 2) sounds(mc);
        delayed(mc);
        if (remaining <= FADE_TICKS) { for (Entity s : SHADOWS) s.discard(); }
    }

    // а) алмазный дождь: клиентские ItemEntity, подбор невозможен
    private static void diamonds(Minecraft mc) {
        Vec3 p = mc.player.position();
        if (DIAMONDS.size() < 40 && remaining > FADE_TICKS && RND.nextInt(2) == 0) {
            double x = p.x + RND.nextDouble() * 18 - 9, z = p.z + RND.nextDouble() * 18 - 9;
            ItemEntity it = new ItemEntity(mc.level, x, p.y + 14 + RND.nextDouble() * 4, z, new ItemStack(Items.DIAMOND));
            it.setPickUpDelay(32767);
            it.setDeltaMovement(0, -0.1, 0);
            FakeEntityIds.assign(it);                                                       // ФИКС: уникальный клиентский id
            mc.level.addEntity(it);
            DIAMONDS.add(it);
        }
        for (Iterator<ItemEntity> i = DIAMONDS.iterator(); i.hasNext(); ) {
            ItemEntity d = i.next();
            boolean gone = d.isRemoved() || d.tickCount > 300;
            if (!gone && d.onGround()) {                                                    // звон при падении
                mc.level.playLocalSound(d.getX(), d.getY(), d.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 0.5f, 1.4f + RND.nextFloat() * 0.5f, false);
                dissolve(mc, d);
                gone = true;
            } else if (!gone && d.distanceToSqr(mc.player) < 1.5) {                         // «подобрал» — растворился
                mc.level.playLocalSound(d.getX(), d.getY(), d.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.AMBIENT, 0.4f, 1.8f, false);
                dissolve(mc, d);
                gone = true;
            }
            if (gone) { mc.level.removeEntity(d.getId(), Entity.RemovalReason.DISCARDED); i.remove(); }
        }
        if (RND.nextInt(3) == 0) {
            mc.level.addParticle(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.DIAMOND)),
                    p.x + RND.nextDouble() * 14 - 7, p.y + 8 + RND.nextDouble() * 4, p.z + RND.nextDouble() * 14 - 7, 0, -0.2, 0);
        }
    }

    private static void dissolve(Minecraft mc, ItemEntity d) {
        for (int k = 0; k < 6; k++) {
            mc.level.addParticle(ParticleTypes.END_ROD, d.getX(), d.getY() + 0.2, d.getZ(),
                    (RND.nextDouble() - .5) * .1, RND.nextDouble() * .1, (RND.nextDouble() - .5) * .1);
        }
    }

    // е) ложные мобы-тени вдалеке; исчезают вблизи или если посмотреть прямо на них
    private static void shadows(Minecraft mc) {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 look = mc.player.getViewVector(1f);
        if (SHADOWS.size() < 3 && remaining > FADE_TICKS && RND.nextInt(60) == 0) {
            double a = RND.nextDouble() * Math.PI * 2, d = 20 + RND.nextDouble() * 12;
            int x = (int) (eye.x + Math.cos(a) * d), z = (int) (eye.z + Math.sin(a) * d);
            int y = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            Entity ent = EntityType.ENDERMAN.create(mc.level);
            if (ent != null) {
                ent.setPos(x + .5, y, z + .5);
                ent.setYRot((float) Math.toDegrees(Math.atan2(eye.z - z, eye.x - x)) - 90f);
                ent.setSilent(true);
                ent.noPhysics = true;
                if (ent instanceof net.minecraft.world.entity.Mob m) m.setNoAi(true);
                FakeEntityIds.assign(ent);                                                  // ФИКС: уникальный клиентский id
                mc.level.addEntity(ent);
                SHADOWS.add(ent);
            }
        }
        for (Iterator<Entity> i = SHADOWS.iterator(); i.hasNext(); ) {
            Entity s = i.next();
            boolean vanish = s.isRemoved() || s.distanceToSqr(mc.player) < 12 * 12;
            if (!vanish && s.tickCount > 20) {
                Vec3 to = s.position().add(0, 1.5, 0).subtract(eye).normalize();
                vanish = look.dot(to) > 0.985;                                               // посмотрел прямо на тень
            }
            if (vanish) {
                for (int k = 0; k < 8; k++) mc.level.addParticle(ParticleTypes.SMOKE, s.getX(), s.getY() + 1 + RND.nextDouble() * 2, s.getZ(), 0, .02, 0);
                mc.level.removeEntity(s.getId(), Entity.RemovalReason.DISCARDED);
                i.remove();
            }
        }
    }

    // ж) ложные звуки: шаги за спиной, шёпот, далёкий звон
    private static void sounds(Minecraft mc) {
        if (remaining <= FADE_TICKS || --nextSound > 0) return;
        nextSound = 100 + RND.nextInt(220);
        int kind = RND.nextInt(3);
        if (kind == 0) for (int i = 0; i < 4; i++) DELAYED.add(new int[]{i * 8, 0, i});
        else DELAYED.add(new int[]{0, kind, 0});
    }

    private static void delayed(Minecraft mc) {
        for (Iterator<int[]> i = DELAYED.iterator(); i.hasNext(); ) {
            int[] d = i.next();
            if (--d[0] > 0) continue;
            i.remove();
            Vec3 back = mc.player.position().subtract(mc.player.getViewVector(1f).multiply(1, 0, 1).normalize().scale(2.5 - d[2] * 0.3));
            SoundEvent ev = switch (d[1]) {
                case 0 -> SoundEvents.GRASS_STEP;
                case 1 -> SoundEvents.AMBIENT_CAVE.value();
                default -> SoundEvents.BELL_BLOCK;
            };
            float vol = d[1] == 2 ? 0.35f : 0.6f;
            float pitch = d[1] == 1 ? 0.55f : d[1] == 2 ? 1.5f : 0.8f + RND.nextFloat() * 0.2f;
            mc.level.playLocalSound(back.x, back.y, back.z, ev, SoundSource.AMBIENT, vol * fade, pitch, false);
        }
    }

    // з) небо ускоряется, солнце и луна «плывут»
    private static void skyDrift(Minecraft mc) {
        if (mc.level.getLevelData() instanceof ClientLevel.ClientLevelData data) {
            data.setDayTime(mc.level.getDayTime() + (long) (14 * fade));
        }
    }

    // ---------------------------------------------------------------- камера
    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        if (!active()) return;
        double amp = (tier == 1 ? 3.0 : tier == 2 ? 4.5 : 6.0) * fade;                       // б) дышащий мир ±3–6°
        e.setFOV(e.getFOV() + amp * Math.sin(time * 1.8));
    }

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles e) {
        if (!active()) return;
        e.setPitch(e.getPitch() + (float) Math.sin(time * 1.3) * 0.9f * fade);               // «волна» вертикального обзора
        e.setRoll(e.getRoll() + (float) Math.sin(time * 0.9) * 0.6f * fade);
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor e) {                                  // в) цвет неба/горизонта
        if (!active()) return;
        float[] t = tint();
        float k = 0.7f * fade;
        e.setRed(e.getRed() + (t[0] - e.getRed()) * k);
        e.setGreen(e.getGreen() + (t[1] - e.getGreen()) * k);
        e.setBlue(e.getBlue() + (t[2] - e.getBlue()) * k);
    }

    // ---------------------------------------------------------------- экран
    /** Рисуется из ClientEvents.guiLayers (Forge 1.21.1: AddGuiOverlayLayersEvent). */
    public static void render(GuiGraphics g) {
        if (!active()) return;
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();

        if (tier >= 2) ghostPass(mc, g, w, h);                                                // г) двоение

        float[] t = tint();
        int tintA = (int) (0x26 * fade);                                                      // цветовой сдвиг неба
        g.fill(0, 0, w, h, (tintA << 24) | ((int) (t[0] * 255) << 16) | ((int) (t[1] * 255) << 8) | (int) (t[2] * 255));

        if (tier >= 2) {                                                                      // д) туннельное зрение
            float beat = (float) Math.pow(Math.max(0, Math.sin(time * Math.PI * 2 * 1.25)), 4);
            int steps = 26;
            float edge = (0.16f + 0.10f * beat) * Math.min(w, h) * 1.4f;
            for (int i = 0; i < steps; i++) {
                float k = 1f - i / (float) steps;
                int a = (int) (170 * k * k * fade * (0.75f + 0.25f * beat));
                int off = (int) (i * edge / steps);
                int c = a << 24;
                g.fill(off, off, w - off, off + 1 + (int) (edge / steps), c);
                g.fill(off, h - off - 1 - (int) (edge / steps), w - off, h - off, c);
                g.fill(off, off, off + 1 + (int) (edge / steps), h - off, c);
                g.fill(w - off - 1 - (int) (edge / steps), off, w - off, h - off, c);
            }
        }
    }

    private static void ghostPass(Minecraft mc, GuiGraphics g, int w, int h) {
        Window win = mc.getWindow();
        int pw = win.getWidth(), ph = win.getHeight();
        if (ghost == null) ghost = new TextureTarget(pw, ph, false, Minecraft.ON_OSX);
        if (ghost.width != pw || ghost.height != ph) ghost.resize(pw, ph, Minecraft.ON_OSX);

        // рисуем снимок, сделанный 100–200 мс назад
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, ghost.getColorTextureId());
        int ca = (int) (255 * 0.30f * fade);
        int off = (int) (Math.sin(time * 2.2) * 5 * fade) + 6;
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        int col = (ca << 24) | 0xFFFFFF;
        b.addVertex(m, off, h, 0).setUv(0, 0).setColor(col);                                   // [VERIFY] v перевёрнут: у RenderTarget v=0 снизу
        b.addVertex(m, w + off, h, 0).setUv(1, 0).setColor(col);
        b.addVertex(m, w + off, 0, 0).setUv(1, 1).setColor(col);
        b.addVertex(m, off, 0, 0).setUv(0, 1).setColor(col);
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.disableBlend();

        long now = System.nanoTime();
        long delayNs = (100 + (long) (50 * (1 + Math.sin(time))) ) * 1_000_000L;               // 100–200 мс
        if (now - lastGhostNs > delayNs) {
            lastGhostNs = now;
            ghost.bindWrite(true);
            mc.getMainRenderTarget().blitToScreen(pw, ph);                                     // копия кадра в ghost
            mc.getMainRenderTarget().bindWrite(true);
        }
    }

    // ---------------------------------------------------------------- трава бирюзовая (MOD-шина)
    @Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Colors {
        @SubscribeEvent
        public static void register(RegisterColorHandlersEvent.Block e) {
            e.register((state, level, pos, tintIndex) -> {
                if (grassOn && tier > 0) return 0x1FE0C8;                                     // бирюза
                return level != null && pos != null ? BiomeColors.getAverageGrassColor(level, pos) : GrassColor.getDefaultColor();
            }, Blocks.GRASS_BLOCK, Blocks.SHORT_GRASS, Blocks.FERN, Blocks.TALL_GRASS, Blocks.LARGE_FERN);
        }
    }
}
