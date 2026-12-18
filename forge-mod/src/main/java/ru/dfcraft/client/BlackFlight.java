package ru.dfcraft.client;

import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.Input;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * «Чёрная»: полный приход — ТОЛЬКО на клиенте самого игрока. Сервер знает лишь «игрок стоит».
 *
 *  1. Полёт на элитрах с неба: камера-фейк взлетает на +110 блоков и планирует по взгляду игрока,
 *     пробел — ракета-ускорение. Вокруг сыпятся алмазы, изумруды, ракеты, салюты разных форм.
 *  2. Пока действует эффект (и после приземления) вокруг игрока идёт дождь самоцветов и салюты.
 *  3. В инвентаре и хотбаре пустые слоты «заполняются» фейковыми фейерверками, алмазами и изумрудами
 *     (предметы настоящие только на экране — в инвентаре сервера их нет), поверх летят 2D-салюты.
 *
 * Ничего из этого не отправляется на сервер и не видно другим игрокам.
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class BlackFlight {
    private static final RandomSource RND = RandomSource.create();
    private static final int[] PALETTE = {
        0xFF2A2A, 0xFF9A1F, 0xFFE82E, 0x3CFF4A, 0x2EE6FF, 0x3D5BFF, 0xB43DFF, 0xFF3DDB, 0xFFFFFF, 0x7CFFB2
    };
    private static final float[] PENTATONIC = {0f, 2f, 4f, 7f, 9f, 12f, 14f, 16f, 19f};
    private static final double FLIGHT_RADIUS = 72.0;

    // ---- состояние полёта
    private static Cod cam;
    private static boolean landing;
    private static int landTicks;
    private static int failsafe;
    private static int boostCd;
    private static int nextBurst;
    private static int nextChime;
    private static int nextWind;
    private static float boost;
    private static float roll;
    private static float lastYaw;
    private static float flash;
    private static float time;
    private static double speedNow;
    private static Vec3 vel = Vec3.ZERO;
    private static CameraType previousType = CameraType.FIRST_PERSON;

    // ---- 2D-эффекты
    private static final Sparks HUD_SPARKS = new Sparks();
    private static final Sparks GUI_SPARKS = new Sparks();
    private static ItemStack[] gems;
    private static ItemStack[] fakes;

    private BlackFlight() { }

    public static boolean flying() { return cam != null; }

    // ================================================================ пакет с сервера
    public static void receive(int mode, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        try {
            if (mode == 1) start(mc, ticks);
            else if (mode == 0) { if (cam != null && !landing) { landing = true; landTicks = 0; } }
            else finish(mc, false);
        } catch (Throwable t) {
            LogUtils.getLogger().error("BlackFlight.receive failed", t);
            try { finish(mc, false); } catch (Throwable ignored) { cam = null; }
        }
    }

    private static void start(Minecraft mc, int ticks) {
        if (mc.level == null || mc.player == null || cam != null || FishCamera.active()) return;
        Vec3 eye = mc.player.getEyePosition();
        double top = Math.min(mc.level.getMaxBuildHeight() + 20.0, eye.y + 110.0);
        cam = new Cod(EntityType.COD, mc.level);
        FakeEntityIds.assign(cam);                                   // уникальный id — иначе ломает мультиплеер
        cam.setPos(eye.x, top, eye.z);
        cam.xo = cam.xOld = eye.x; cam.yo = cam.yOld = top; cam.zo = cam.zOld = eye.z;
        cam.noPhysics = true;
        cam.setNoGravity(true);
        cam.setSilent(true);
        cam.setNoAi(true);
        mc.level.addEntity(cam);
        previousType = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.setCameraEntity(cam);
        mc.player.setXRot(38f);                                      // сначала смотрим вниз на мир
        landing = false;
        landTicks = 0;
        vel = new Vec3(0, -0.4, 0);
        boost = 0; boostCd = 40; roll = 0;
        lastYaw = mc.player.getYRot();
        failsafe = ticks + 80;
        nextBurst = 10; nextChime = 10; nextWind = 0;
        flash = 1f;
        mc.level.playLocalSound(eye.x, top, eye.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.AMBIENT, 1.0f, 0.7f, false);
    }

    private static void finish(Minecraft mc, boolean withFinale) {
        if (cam == null) return;
        try {
            if (mc.level != null) mc.level.removeEntity(cam.getId(), Entity.RemovalReason.DISCARDED);
        } finally {
            cam = null;
            landing = false;
        }
        if (mc.player != null) mc.setCameraEntity(mc.player);
        mc.options.setCameraType(previousType);
        if (withFinale && mc.level != null && mc.player != null) {
            flash = 1f;
            Vec3 e = mc.player.getEyePosition();
            mc.level.playLocalSound(e.x, e.y, e.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.AMBIENT, 1.0f, 1.2f, false);
            for (int i = 0; i < 6; i++) {                            // салют в честь приземления
                burst(mc, e.x + RND.nextGaussian() * 8, e.y + 6 + RND.nextDouble() * 10, e.z + RND.nextGaussian() * 8);
            }
        }
    }

    // ================================================================ тик
    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        time += 0.05f;
        if (flash > 0) flash = Math.max(0, flash - 0.05f);
        try {
            if (mc.level == null || mc.player == null) { cam = null; landing = false; return; }
            if (mc.isPaused()) return;
            if (cam != null) {
                if (cam.level() != mc.level) { finish(mc, false); return; }   // сменили измерение
                flightTick(mc);
            } else if (DrugTripFx.blackActive()) {
                ambient(mc);
            }
        } catch (Throwable t) {
            LogUtils.getLogger().error("BlackFlight tick failed", t);
            try { finish(mc, false); } catch (Throwable ignored) { cam = null; }
        }
    }

    private static void flightTick(Minecraft mc) {
        if (--failsafe < -40) { finish(mc, false); return; }          // сервер замолчал

        Vec3 eye = mc.player.getEyePosition();
        cam.xo = cam.xOld = cam.getX(); cam.yo = cam.yOld = cam.getY(); cam.zo = cam.zOld = cam.getZ();
        cam.yRotO = mc.player.yRotO; cam.xRotO = mc.player.xRotO;
        cam.setYRot(mc.player.getYRot()); cam.setXRot(mc.player.getXRot());
        cam.yBodyRot = cam.yBodyRotO = mc.player.getYRot();
        cam.setYHeadRot(mc.player.getYRot());

        if (landing) {                                                // пикируем обратно в тело
            landTicks++;
            Vec3 np = cam.position().lerp(eye, 0.12);
            speedNow = np.distanceTo(cam.position());
            cam.setPos(np.x, np.y, np.z);
            trail(mc, np, eye.subtract(np).normalize());
            if (landTicks > 50 || np.distanceToSqr(eye) < 1.0) finish(mc, true);
            return;
        }

        Vec3 look = mc.player.getViewVector(1f);
        double dive = -look.y;                                        // >0 — нос вниз
        double base = Mth.clamp(0.9 + dive * 0.8, 0.5, 1.7);
        if (boostCd > 0) boostCd--;
        boost *= 0.95f;
        if (mc.options.keyJump.isDown() && boostCd == 0) {            // ракета-ускорение
            boostCd = 30;
            boost = 1.1f;
            rocketBoost(mc, cam.position(), look);
        }
        vel = vel.lerp(look.scale(base + boost), 0.10);
        Vec3 np = cam.position().add(vel);

        // привязка к телу: летаем в пределах прогруженного мира
        double dx = np.x - eye.x, dz = np.z - eye.z;
        double hd = Math.sqrt(dx * dx + dz * dz);
        if (hd > FLIGHT_RADIUS) {
            np = new Vec3(eye.x + dx / hd * FLIGHT_RADIUS, np.y, eye.z + dz / hd * FLIGHT_RADIUS);
            vel = new Vec3(vel.x * 0.5, vel.y, vel.z * 0.5);
        }
        double ground = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(np.x), Mth.floor(np.z));
        double minY = Math.max(ground + 3.0, mc.level.getMinBuildHeight() + 5.0);
        if (np.y < minY) {
            np = new Vec3(np.x, minY, np.z);
            vel = new Vec3(vel.x, Math.max(vel.y, 0.0), vel.z);
        }
        double maxY = Math.min(mc.level.getMaxBuildHeight() + 40.0, eye.y + 160.0);
        if (np.y > maxY) {
            np = new Vec3(np.x, maxY, np.z);
            vel = new Vec3(vel.x, Math.min(vel.y, 0.0), vel.z);
        }
        cam.setPos(np.x, np.y, np.z);
        speedNow = vel.length();

        // крен камеры на поворотах
        float yaw = mc.player.getYRot();
        float dyaw = Mth.wrapDegrees(yaw - lastYaw);
        lastYaw = yaw;
        roll += (Mth.clamp(-dyaw * 2.2f, -32f, 32f) - roll) * 0.15f;

        // ---- вокруг: самоцветы, следы, салюты, звуки
        for (int i = 0; i < 8; i++) {
            Vec3 p = np.add(look.scale(6 + RND.nextDouble() * 24))
                .add(RND.nextGaussian() * 5, RND.nextGaussian() * 4, RND.nextGaussian() * 5);
            gem(mc, p.x, p.y, p.z, 0, 0, 0);
        }
        trail(mc, np, look);
        if (--nextBurst <= 0) {
            nextBurst = 5 + RND.nextInt(11);
            Vec3 p = np.add(look.scale(26 + RND.nextInt(34)))
                .add(RND.nextGaussian() * 16, RND.nextGaussian() * 10, RND.nextGaussian() * 16);
            burst(mc, p.x, p.y, p.z);
        }
        chime(mc, np, 0.55f);
        if (--nextWind <= 0) {
            nextWind = 14;
            mc.level.playLocalSound(np.x, np.y, np.z, SoundEvents.ELYTRA_FLYING, SoundSource.AMBIENT,
                0.35f + (float) Math.min(0.5, speedNow * 0.3), 0.8f + (float) speedNow * 0.25f, false);
        }
    }

    private static void trail(Minecraft mc, Vec3 pos, Vec3 dir) {
        Vec3 back = pos.subtract(dir.scale(1.6));
        for (int i = 0; i < 3; i++) {
            mc.level.addParticle(ParticleTypes.FIREWORK, back.x + RND.nextGaussian() * 0.5, back.y - 0.4 + RND.nextGaussian() * 0.3,
                back.z + RND.nextGaussian() * 0.5, -dir.x * 0.1, -dir.y * 0.1, -dir.z * 0.1);
        }
        mc.level.addParticle(ParticleTypes.END_ROD, back.x + RND.nextGaussian() * 0.4, back.y + RND.nextGaussian() * 0.4,
            back.z + RND.nextGaussian() * 0.4, 0, 0, 0);
        mc.level.addParticle(ParticleTypes.TOTEM_OF_UNDYING, pos.x + RND.nextGaussian() * 3, pos.y + RND.nextGaussian() * 2,
            pos.z + RND.nextGaussian() * 3, RND.nextGaussian() * 0.1, RND.nextGaussian() * 0.1, RND.nextGaussian() * 0.1);
    }

    private static void rocketBoost(Minecraft mc, Vec3 pos, Vec3 look) {
        mc.level.playLocalSound(pos.x, pos.y, pos.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.AMBIENT, 1.2f, 1.0f, false);
        Vec3 back = pos.subtract(look.scale(2));
        for (int i = 0; i < 30; i++) {
            mc.level.addParticle(ParticleTypes.FIREWORK, back.x, back.y - 0.3, back.z,
                RND.nextGaussian() * 0.15 - look.x * 0.4, RND.nextGaussian() * 0.15 - look.y * 0.4, RND.nextGaussian() * 0.15 - look.z * 0.4);
        }
        Vec3 ahead = pos.add(look.scale(14));
        burst(mc, ahead.x, ahead.y, ahead.z);
        flash = Math.max(flash, 0.35f);
        HUD_SPARKS.randomRocket(Minecraft.getInstance().getWindow().getGuiScaledWidth(), Minecraft.getInstance().getWindow().getGuiScaledHeight());
    }

    // ================================================================ приход на месте (без полёта)
    private static void ambient(Minecraft mc) {
        float s = DrugTripFx.strength();
        if (s < 0.2f) return;
        Vec3 p = mc.player.position();
        int n = RND.nextFloat() < s ? 3 : 1;
        for (int i = 0; i < n; i++) {                                 // дождь из алмазов, изумрудов и ракет
            gem(mc, p.x + RND.nextGaussian() * 6, p.y + 7 + RND.nextDouble() * 6, p.z + RND.nextGaussian() * 6,
                0, -0.12, 0);
        }
        if (--nextBurst <= 0) {
            nextBurst = 18 + RND.nextInt(30);
            burst(mc, p.x + RND.nextGaussian() * 14, p.y + 12 + RND.nextDouble() * 14, p.z + RND.nextGaussian() * 14);
        }
        if (mc.player.tickCount % 5 == 0) {
            mc.level.addParticle(ParticleTypes.TOTEM_OF_UNDYING, p.x + RND.nextGaussian() * 2, p.y + 1 + RND.nextDouble() * 2,
                p.z + RND.nextGaussian() * 2, RND.nextGaussian() * 0.15, 0.1 + RND.nextDouble() * 0.1, RND.nextGaussian() * 0.15);
        }
        chime(mc, p.add(0, 1.6, 0), 0.35f * s);
    }

    private static void chime(Minecraft mc, Vec3 p, float vol) {
        if (--nextChime > 0) return;
        nextChime = 6 + RND.nextInt(14);
        float semitone = PENTATONIC[RND.nextInt(PENTATONIC.length)];
        mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT,
            vol, (float) Math.pow(2.0, (semitone - 6) / 12.0), false);
    }

    // ================================================================ примитивы
    private static ItemStack[] gems() {
        if (gems == null) {
            gems = new ItemStack[]{
                new ItemStack(Items.DIAMOND), new ItemStack(Items.EMERALD), new ItemStack(Items.DIAMOND),
                new ItemStack(Items.EMERALD), new ItemStack(Items.FIREWORK_ROCKET), new ItemStack(Items.FIREWORK_STAR),
                new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.AMETHYST_SHARD), new ItemStack(Items.NETHER_STAR),
                new ItemStack(Items.LAPIS_LAZULI)
            };
        }
        return gems;
    }

    private static void gem(Minecraft mc, double x, double y, double z, double vx, double vy, double vz) {
        ItemStack[] g = gems();
        mc.level.addParticle(new ItemParticleOption(ParticleTypes.ITEM, g[RND.nextInt(g.length)]), x, y, z, vx, vy, vz);
    }

    private static int color() { return PALETTE[RND.nextInt(PALETTE.length)]; }

    /** Клиентский салют (без сущностей — просто частицы). Звук сам играет FireworkParticles.Starter. */
    private static void burst(Minecraft mc, double x, double y, double z) {
        FireworkExplosion.Shape[] shapes = FireworkExplosion.Shape.values();
        int count = 1 + RND.nextInt(3);
        List<FireworkExplosion> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            IntList colors = new IntArrayList(new int[]{color(), color()});
            IntList fade = new IntArrayList(new int[]{color()});
            list.add(new FireworkExplosion(shapes[RND.nextInt(shapes.length)], colors, fade, RND.nextBoolean(), RND.nextBoolean()));
        }
        mc.level.createFireworks(x, y, z, 0, 0, 0, list);
    }

    // ================================================================ камера / ввод
    @SubscribeEvent
    public static void input(MovementInputUpdateEvent e) {
        if (cam == null) return;
        Input in = e.getInput();
        in.up = in.down = in.left = in.right = false;
        in.forwardImpulse = 0; in.leftImpulse = 0;
        in.jumping = false; in.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void interact(InputEvent.InteractionKeyMappingTriggered e) {
        if (cam != null) { e.setCanceled(true); e.setSwingHand(false); }
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent e) { if (cam != null) e.setCanceled(true); }

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles e) {
        Minecraft mc = Minecraft.getInstance();
        if (cam == null || mc.player == null) return;
        float pt = (float) e.getPartialTick();
        e.setYaw(mc.player.getViewYRot(pt));
        e.setPitch(mc.player.getViewXRot(pt));
        e.setRoll(roll + (float) Math.sin(time * 1.7) * 2.5f);
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov e) {
        if (cam == null) return;
        double extra = 12 + Math.min(1.0, speedNow / 1.8) * 22 + boost * 14;
        e.setFOV(e.getFOV() + extra);
    }

    // ================================================================ интерфейс
    /** Рисуется из ClientEvents.guiLayers. */
    public static void render(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        boolean flying = cam != null;
        float s = DrugTripFx.blackActive() ? DrugTripFx.strength() : 0f;
        if (!flying && s <= 0f && flash <= 0f) return;
        int w = g.guiWidth(), h = g.guiHeight();

        if (flying || s > 0f) {
            float k = flying ? 1f : s;
            rainbow(g, w, h, 0x1C * k);
            if (flying) {
                speedLines(g, w, h);
                wings(g, w, h);
                String line = String.format("Скорость: %d км/ч   Высота: %d", (int) (speedNow * 72), (int) cam.getY());
                g.drawCenteredString(mc.font, line, w / 2, h - 70, 0xFFFFFF);
                g.drawCenteredString(mc.font, landing ? "Приземляемся..." : "ПРОБЕЛ — ракета-ускорение, мышь — полёт",
                    w / 2, h - 58, 0xFFE82E);
            }
            if (mc.screen == null) hotbarFakes(g, mc, w, h, k);
            if (RND.nextInt(flying ? 10 : 28) == 0) HUD_SPARKS.randomRocket(w, h);
            HUD_SPARKS.render(g, 0.85f * k);
        }
        if (flash > 0f) g.fill(0, 0, w, h, ((int) (flash * 200) << 24) | 0xFFFFFF);
    }

    private static void rainbow(GuiGraphics g, int w, int h, float alpha) {
        int a = Mth.clamp((int) alpha, 0, 255);
        int bands = 8, bh = h / bands + 1;
        for (int i = 0; i < bands; i++) {
            float hue = (time * 0.25f + i / (float) bands) % 1f;
            int y = (int) ((time * 35f + i * h / (float) bands) % h);
            int rgb = Mth.hsvToRgb(hue, 0.9f, 1f) & 0xFFFFFF;
            g.fill(0, y, w, Math.min(h, y + bh), (a << 24) | rgb);
        }
    }

    private static void speedLines(GuiGraphics g, int w, int h) {
        float intensity = (float) Math.min(1.0, speedNow / 1.6);
        if (intensity < 0.2f) return;
        int cx = w / 2, cy = h / 2;
        float maxR = (float) Math.sqrt(cx * cx + cy * cy);
        for (int i = 0; i < 28; i++) {
            double ang = (i * 2.399963) % (Math.PI * 2);              // золотой угол — равномерно по кругу
            float r0 = ((time * 420f + i * 53f) % maxR);
            float r1 = r0 + 14 + 26 * intensity;
            if (r0 < maxR * 0.35f) continue;                          // центр экрана чистый
            int a = (int) (120 * intensity * (r0 / maxR));
            int col = (a << 24) | 0xFFFFFF;
            double cs = Math.cos(ang), sn = Math.sin(ang);
            for (float r = r0; r < r1; r += 3f) {
                int x = (int) (cx + cs * r), y = (int) (cy + sn * r);
                g.fill(x, y, x + 2, y + 2, col);
            }
        }
    }

    private static void wings(GuiGraphics g, int w, int h) {
        float flap = (float) Math.sin(time * 5f) * 5f;
        ItemStack elytra = new ItemStack(Items.ELYTRA);
        for (int side = -1; side <= 1; side += 2) {
            g.pose().pushPose();
            g.pose().translate(w / 2f + side * (w * 0.36f), h - 58f, 0f);
            g.pose().mulPose(Axis.ZP.rotationDegrees(side * (24f + flap)));
            g.pose().scale(6.5f, 6.5f, 1f);
            g.renderItem(elytra, -8, -8);
            g.pose().popPose();
        }
    }

    // ---------------------------------------------------------------- фейковые предметы
    private static ItemStack[] fakes() {
        if (fakes == null) {
            fakes = new ItemStack[]{
                new ItemStack(Items.FIREWORK_ROCKET, 64), new ItemStack(Items.DIAMOND, 64), new ItemStack(Items.EMERALD, 64),
                new ItemStack(Items.FIREWORK_ROCKET, 64), new ItemStack(Items.FIREWORK_STAR, 64), new ItemStack(Items.DIAMOND_BLOCK, 64),
                new ItemStack(Items.EMERALD_BLOCK, 64), new ItemStack(Items.FIREWORK_ROCKET, 64), new ItemStack(Items.ELYTRA, 1),
                new ItemStack(Items.NETHER_STAR, 64), new ItemStack(Items.AMETHYST_SHARD, 64), new ItemStack(Items.GOLD_INGOT, 64)
            };
        }
        return fakes;
    }

    private static void drawFake(GuiGraphics g, Minecraft mc, int x, int y, int idx) {
        ItemStack[] f = fakes();
        ItemStack st = f[Math.floorMod(idx * 5 + (int) (time * 1.5f), f.length)];
        int bob = (int) Math.round(Math.sin(time * 3.0 + idx) * 1.2);
        g.renderItem(st, x, y + bob);
        g.renderItemDecorations(mc.font, st, x, y + bob);
    }

    private static void hotbarFakes(GuiGraphics g, Minecraft mc, int w, int h, float k) {
        if (k < 0.3f) return;
        for (int i = 0; i < 9; i++) {
            if (!mc.player.getInventory().getItem(i).isEmpty()) continue;
            drawFake(g, mc, w / 2 - 90 + i * 20 + 2, h - 16 - 3, i);
        }
    }

    /** Экран инвентаря/контейнера: пустые слоты забиты фейерверками и самоцветами + 2D-салют поверх. */
    @SubscribeEvent
    public static void screenPost(ScreenEvent.Render.Post e) {
        if (!DrugTripFx.blackActive() && cam == null) return;
        if (!(e.getScreen() instanceof AbstractContainerScreen<?> scr)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        try {
            GuiGraphics g = e.getGuiGraphics();
            float k = cam != null ? 1f : DrugTripFx.strength();
            int ox = scr.getGuiLeft(), oy = scr.getGuiTop();
            int idx = 0;
            if (k > 0.3f) {
                for (Slot slot : scr.getMenu().slots) {
                    idx++;
                    if (!slot.isActive() || slot.hasItem()) continue;
                    drawFake(g, mc, ox + slot.x, oy + slot.y, idx);
                }
            }
            int w = g.guiWidth(), h = g.guiHeight();
            if (RND.nextInt(8) == 0) GUI_SPARKS.randomRocket(w, h);
            GUI_SPARKS.render(g, 0.9f * k);
        } catch (Throwable t) {
            LogUtils.getLogger().error("BlackFlight.screenPost failed", t);
        }
    }

    // ================================================================ 2D-салют
    private static final class Sparks {
        // {x, y, vx, vy, age, life, rgb, size, kind(0 искра, 1 ракета)}
        private final List<float[]> list = new ArrayList<>();
        private final List<float[]> pending = new ArrayList<>();
        private long last;

        void randomRocket(int w, int h) {
            if (list.size() > 500) return;
            float x = w * (0.1f + RND.nextFloat() * 0.8f);
            float tx = w * (0.1f + RND.nextFloat() * 0.8f);
            float life = 0.7f + RND.nextFloat() * 0.5f;
            float vy = -(h * (0.45f + RND.nextFloat() * 0.35f)) / life;
            list.add(new float[]{x, h, (tx - x) / life, vy, 0f, life, color(), 2f, 1f});
        }

        private void explode(float x, float y) {
            int rgb = color(), rgb2 = color();
            int n = 34 + RND.nextInt(24);
            float speed = 90f + RND.nextFloat() * 80f;
            for (int i = 0; i < n; i++) {
                double a = i * (Math.PI * 2 / n) + RND.nextFloat() * 0.2;
                float sp = speed * (0.6f + RND.nextFloat() * 0.4f);
                pending.add(new float[]{x, y, (float) Math.cos(a) * sp, (float) Math.sin(a) * sp, 0f,
                    0.8f + RND.nextFloat() * 0.6f, (i & 1) == 0 ? rgb : rgb2, 2f, 0f});
            }
        }

        void render(GuiGraphics g, float alpha) {
            long now = System.nanoTime();
            float dt = last == 0 ? 0.016f : Math.min(0.05f, (now - last) / 1_000_000_000f);
            last = now;
            pending.clear();
            for (Iterator<float[]> it = list.iterator(); it.hasNext(); ) {
                float[] p = it.next();
                p[4] += dt;
                if (p[4] >= p[5]) {
                    if (p[8] == 1f) explode(p[0], p[1]);
                    it.remove();
                    continue;
                }
                p[0] += p[2] * dt;
                p[1] += p[3] * dt;
                if (p[8] == 0f) { p[3] += 110f * dt; p[2] *= 0.985f; }
                else if (RND.nextInt(2) == 0) {                       // искры-хвост ракеты
                    pending.add(new float[]{p[0], p[1], RND.nextFloat() * 20 - 10, RND.nextFloat() * 20, 0f, 0.35f, 0xFFD27A, 1f, 0f});
                }
                float fade = 1f - p[4] / p[5];
                if (p[8] == 0f && RND.nextInt(5) == 0) continue;      // мерцание
                int a = Mth.clamp((int) (255 * fade * alpha), 0, 255);
                int size = Math.max(1, (int) (p[7] * (0.6f + fade)));
                int x = (int) p[0], y = (int) p[1];
                g.fill(x, y, x + size, y + size, (a << 24) | ((int) p[6] & 0xFFFFFF));
            }
            list.addAll(pending);
            if (list.size() > 700) list.subList(0, list.size() - 700).clear();
        }
    }
}
