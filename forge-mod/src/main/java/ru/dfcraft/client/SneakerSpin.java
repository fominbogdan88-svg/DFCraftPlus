package ru.dfcraft.client;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Players in Cyber Sneakers do a full 360° spin while they are in the air. */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class SneakerSpin {
    private static final float SPIN_TICKS = 14.0F;
    private static final Map<UUID, Integer> AIR_TICKS = new HashMap<>();

    private SneakerSpin() { }

    private static boolean wearing(Player player) {
        return player.getItemBySlot(EquipmentSlot.FEET).is(DFcraft.CYBER_SNEAKERS.get());
    }

    private static boolean spinning(Player player) {
        return wearing(player) && !player.onGround() && !player.isInWater() && !player.isPassenger()
            && !player.getAbilities().flying && !player.isFallFlying();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            AIR_TICKS.clear();
            return;
        }
        for (Player player : mc.level.players()) {
            if (spinning(player)) AIR_TICKS.merge(player.getUUID(), 1, Integer::sum);
            else AIR_TICKS.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void pre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        if (!spinning(player)) return;
        Integer ticks = AIR_TICKS.get(player.getUUID());
        if (ticks == null) return;
        // One full turn per jump; a second turn starts if the air jump extends the flight.
        float progress = ((ticks + event.getPartialTick()) % (SPIN_TICKS * 2.0F)) / SPIN_TICKS;
        float angle = Math.min(progress, 1.0F) * 360.0F;
        event.getPoseStack().pushPose();
        event.getPoseStack().mulPose(Axis.YP.rotationDegrees(angle));
    }

    @SubscribeEvent
    public static void post(RenderPlayerEvent.Post event) {
        Player player = event.getEntity();
        if (!spinning(player) || AIR_TICKS.get(player.getUUID()) == null) return;
        event.getPoseStack().popPose();
    }
}
