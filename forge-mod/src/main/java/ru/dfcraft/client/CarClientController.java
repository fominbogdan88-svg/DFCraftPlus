package ru.dfcraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import ru.dfcraft.AbstractCarEntity;
import ru.dfcraft.DFcraft;
import ru.dfcraft.PhoneNetwork;

/** Client-side car controls (Space drift, H horn, L headlights, R radio), dynamic RPM audio, and driver hand pose. */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class CarClientController {
    public static final KeyMapping HORN_KEY = new KeyMapping("key.dfcraft.car_horn", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.dfcraft");
    public static final KeyMapping LIGHTS_KEY = new KeyMapping("key.dfcraft.car_lights", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_L, "key.categories.dfcraft");

    public static final KeyMapping PHONE_KEY = new KeyMapping("key.dfcraft.open_phone", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, "key.categories.dfcraft");

    private static CarEngineSound engineSound;
    private static boolean lastHandbrake;

    private CarClientController() { }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            stopEngineSound();
            return;
        }
        // Phone hotkey works everywhere, including inside a vehicle (right click can be eaten by the vehicle).
        if (PHONE_KEY.consumeClick() && mc.screen == null && hasPhone(mc)) PhoneScreen.open();
        if (!(mc.player.getVehicle() instanceof AbstractCarEntity car)) {
            stopEngineSound();
            lastHandbrake = false;
            return;
        }
        if (engineSound == null || engineSound.isStopped()) {
            engineSound = new CarEngineSound(car);
            mc.getSoundManager().play(engineSound);
        }

        if (mc.screen == null) {
            boolean driver = car.getControllingPassenger() == mc.player;
            boolean handbrake = driver && mc.options.keyJump.isDown();
            boolean horn = HORN_KEY.consumeClick() && driver;
            boolean lights = LIGHTS_KEY.consumeClick() && driver;
            boolean radio = false; // radio removed from vehicles
            if (handbrake != lastHandbrake || horn || lights || radio) {
                lastHandbrake = handbrake;
                PhoneNetwork.sendCarInput(car.getId(), handbrake, horn, lights, radio, -99);
            }
        }
    }

    @SubscribeEvent
    public static void renderDriverPose(RenderPlayerEvent.Pre event) {
        // Самокат: руки на руле через расширенный Forge enum ArmPose (см. ScooterArmPose).
        if (event.getEntity().getVehicle() instanceof ru.dfcraft.CyberScooterEntity scooter) {
            if (scooter.getControllingPassenger() == event.getEntity()) {
                PlayerModel<?> model = event.getRenderer().getModel();
                model.rightArmPose = ScooterArmPose.HANDLEBARS_POSE;
                model.leftArmPose = ScooterArmPose.HANDLEBARS_POSE;
            }
            return;
        }
        if (!(event.getEntity().getVehicle() instanceof AbstractCarEntity car)) return;
        if (car.getControllingPassenger() != event.getEntity()) return;
        PlayerModel<?> model = event.getRenderer().getModel();
        float steer = car.steerAngle() * 0.45F;
        model.rightArm.xRot = -0.95F - steer;
        model.leftArm.xRot = -0.95F + steer;
        model.rightArm.yRot = -0.18F;
        model.leftArm.yRot = 0.18F;
    }

    @SubscribeEvent
    public static void cameraTilt(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.player.getVehicle() instanceof AbstractCarEntity car)) return;
        if (mc.options.getCameraType().isFirstPerson()) {
            event.setRoll(event.getRoll() + car.suspensionRoll() * Mth.RAD_TO_DEG * 0.55F);
            event.setPitch(event.getPitch() + car.suspensionPitch() * Mth.RAD_TO_DEG * 0.35F);
        }
    }

    private static boolean hasPhone(Minecraft mc) {
        if (mc.player.getOffhandItem().is(DFcraft.PHONE.get())) return true;
        for (var stack : mc.player.getInventory().items) if (stack.is(DFcraft.PHONE.get())) return true;
        return false;
    }

    private static void stopEngineSound() {
        if (engineSound != null) {
            engineSound.stopNow();
            engineSound = null;
        }
    }

    private static final class CarEngineSound extends AbstractTickableSoundInstance {
        private final AbstractCarEntity car;

        CarEngineSound(AbstractCarEntity car) {
            super(SoundEvents.MINECART_RIDING, SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
            this.car = car;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.12F;
            this.pitch = 0.65F;
        }

        void stopNow() {
            stop();
        }

        @Override
        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            if (car.isRemoved() || mc.player == null || mc.player.getVehicle() != car) {
                stop();
                return;
            }
            x = (float) car.getX();
            y = (float) car.getY();
            z = (float) car.getZ();
            float speed = Math.abs(car.carSpeed());
            pitch = Mth.clamp(0.58F + speed * 1.35F + (car.isDrifting() ? 0.25F : 0.0F), 0.55F, 1.95F);
            volume = Mth.clamp(0.08F + speed * 0.45F, 0.08F, 0.55F);
        }
    }
}
