package ru.dfcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;
import ru.dfcraft.PhoneNetwork;

/** Client-side input detection for Cyber Sneakers double-jump air dash. */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class YouthClientEvents {
    private static boolean wasJumpDown;
    private static boolean airJumpSent;

    private YouthClientEvents() { }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            wasJumpDown = false;
            airJumpSent = false;
            return;
        }
        if (mc.player.onGround() || mc.player.isInWater()) {
            airJumpSent = false;
        }
        boolean jumpDown = mc.options.keyJump.isDown();
        boolean wearingSneakers = mc.player.getInventory().armor.get(0).is(DFcraft.CYBER_SNEAKERS.get());
        if (jumpDown && !wasJumpDown && !airJumpSent && wearingSneakers
            && !mc.player.onGround() && !mc.player.isPassenger()
            && !mc.player.getAbilities().flying && mc.screen == null) {
            airJumpSent = true;
            PhoneNetwork.send("air_jump", "");
        }
        wasJumpDown = jumpDown;
    }
}
