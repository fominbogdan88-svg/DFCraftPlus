package ru.dfcraft.client;

import com.mojang.logging.LogUtils;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.player.Input;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;

/** Клиентская камера-рыба. Сервер про неё знает только «игрок стоит». */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class FishCamera {
    private static Cod cam;
    private static boolean surfacing;
    private static int surfaceTicks;
    private static int failsafe;
    private static Vec3 vel = Vec3.ZERO;
    private static CameraType previousType = CameraType.FIRST_PERSON;
    private static float flash;
    private static float time;
    private static final RandomSource RND = RandomSource.create();

    private FishCamera() { }

    public static boolean active() { return cam != null; }

    public static void receive(int mode, int ticks) {
        Minecraft mc = Minecraft.getInstance();
        try {
            if (mode == 1) start(mc, ticks);
            else if (mode == 0) { if (cam != null) { surfacing = true; surfaceTicks = 0; } }
            else finish(mc, false);
        } catch (Throwable t) {
            // визуальный эффект никогда не должен ронять соединение с сервером
            LogUtils.getLogger().error("FishCamera.receive failed", t);
            try { finish(mc, false); } catch (Throwable ignored) { cam = null; }
        }
    }

    private static void start(Minecraft mc, int ticks) {
        if (mc.level == null || mc.player == null || cam != null) return;
        if (BlackFlight.flying()) return;                              // уже летим на элитрах — две камеры не нужны
        cam = new Cod(EntityType.COD, mc.level);
        FakeEntityIds.assign(cam);                                     // ФИКС: id не должен совпадать с id реальных сущностей сервера
        cam.setPos(mc.player.getX(), mc.player.getEyeY(), mc.player.getZ());
        cam.noPhysics = true;
        cam.setNoGravity(true);
        cam.setSilent(true);
        cam.setNoAi(true);
        mc.level.addEntity(cam);
        previousType = mc.options.getCameraType();
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.setCameraEntity(cam);
        surfacing = false;
        vel = Vec3.ZERO;
        failsafe = ticks + 80;
    }

    private static void finish(Minecraft mc, boolean withFlash) {
        if (cam == null) return;
        if (mc.level != null) mc.level.removeEntity(cam.getId(), Entity.RemovalReason.DISCARDED);
        cam = null;
        surfacing = false;
        if (mc.player != null) mc.setCameraEntity(mc.player);
        mc.options.setCameraType(previousType);
        if (withFlash) {
            flash = 1f;
            if (mc.player != null) mc.level.playLocalSound(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                    SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.0f, 1.0f, false);       // звук всплытия
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (flash > 0) flash = Math.max(0, flash - 0.06f);
        if (cam == null) return;
        if (mc.level == null || mc.player == null) { cam = null; return; }
        if (mc.isPaused()) return;
        time += 0.05f;
        if (--failsafe < -40) { finish(mc, false); return; }          // сервер молчит слишком долго

        Vec3 eye = mc.player.getEyePosition();
        cam.xo = cam.xOld = cam.getX(); cam.yo = cam.yOld = cam.getY(); cam.zo = cam.zOld = cam.getZ();

        if (surfacing) {                                              // плавное возвращение в тело
            surfaceTicks++;
            Vec3 np = cam.position().lerp(eye, 0.18);
            cam.setPos(np.x, np.y, np.z);
            if (surfaceTicks > 25 || np.distanceToSqr(eye) < 0.09) finish(mc, true);
            return;
        }

        // «плавательное» управление по трём осям — прямо из состояния клавиш
        Vec3 look = mc.player.getViewVector(1f);
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        float fwd = (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0);
        float str = (mc.options.keyRight.isDown() ? 1 : 0) - (mc.options.keyLeft.isDown() ? 1 : 0);
        float vert = (mc.options.keyJump.isDown() ? 1 : 0) - (mc.options.keyShift.isDown() ? 1 : 0);
        Vec3 target = look.scale(fwd * 0.17).add(right.scale(str * 0.12)).add(0, vert * 0.10, 0);
        vel = vel.lerp(target, 0.12);
        Vec3 np = cam.position().add(vel).add(0, Math.sin(time * 3) * 0.004, 0);
        Vec3 off = np.subtract(mc.player.position());
        if (off.length() > 24) np = mc.player.position().add(off.normalize().scale(24));         // привязка к телу
        cam.setPos(np.x, np.y, np.z);
        cam.setYRot(mc.player.getYRot()); cam.setXRot(mc.player.getXRot());
        cam.yRotO = mc.player.yRotO; cam.xRotO = mc.player.xRotO;
        cam.yBodyRot = cam.yBodyRotO = mc.player.getYRot();
        cam.setYHeadRot(mc.player.getYRot());

        if (mc.player.tickCount % 3 == 0) {
            mc.level.addParticle(ParticleTypes.BUBBLE, np.x + RND.nextGaussian() * 0.6, np.y + RND.nextDouble(), np.z + RND.nextGaussian() * 0.6, 0, 0.05, 0);
        }
        if (mc.player.tickCount % 40 == 0) {
            mc.level.playLocalSound(np.x, np.y, np.z, SoundEvents.PLAYER_SWIM, SoundSource.AMBIENT, 0.25f, 0.7f, false);
        }
    }

    // ввод игрока в тело обнулён — на сервер ничего не уходит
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
        e.setRoll((float) Math.sin(time * 2.2) * 1.8f);                // покачивание
    }

    @SubscribeEvent
    public static void fogDistance(ViewportEvent.RenderFog e) {
        if (cam == null) return;
        e.setNearPlaneDistance(0f);
        e.setFarPlaneDistance(22f);
        e.setFogShape(com.mojang.blaze3d.shaders.FogShape.SPHERE);
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void fogColor(ViewportEvent.ComputeFogColor e) {
        if (cam == null) return;
        e.setRed(0.04f); e.setGreen(0.27f); e.setBlue(0.58f);
    }

    /** Рисуется из ClientEvents.guiLayers (Forge 1.21.1: AddGuiOverlayLayersEvent). */
    public static void render(GuiGraphics g) {
        int w = g.guiWidth(), h = g.guiHeight();
        if (cam != null) {
            g.fill(0, 0, w, h, 0x4A1070B8);                                            // водный оверлей
            for (int i = 0; i < 6; i++) {                                              // блики-каустика
                int y = (int) ((time * 40 + i * h / 6f) % h);
                g.fill(0, y, w, y + 2, 0x16FFFFFF);
            }
            int wag = (int) (Math.sin(time * 4) * 6);                                  // плавники по краям экрана
            for (int y = h - 90; y < h; y++) {
                int width = (int) ((y - (h - 90)) * 1.3f);
                g.fill(0, y + wag, width, y + wag + 1, 0xCC2F9BD0);
                g.fill(w - width, y + wag, w, y + wag + 1, 0xCC2F9BD0);
            }
        }
        if (flash > 0) g.fill(0, 0, w, h, ((int) (flash * 200) << 24) | 0xFFFFFF);     // мигание при всплытии
    }

    // приглушённые звуки
    @SubscribeEvent
    public static void sound(PlaySoundEvent e) {
        if (cam == null || e.getSound() == null) return;
        SoundInstance s = e.getSound();
        if (s instanceof SimpleSoundInstance && s.getVolume() < 0) return;
        e.setSound(new SimpleSoundInstance(s.getLocation(), s.getSource(), s.getVolume() * 0.35f, s.getPitch() * 0.72f,
                RandomSource.create(), s.isLooping(), s.getDelay(), s.getAttenuation(), s.getX(), s.getY(), s.getZ(), s.isRelative()));
    }
}
