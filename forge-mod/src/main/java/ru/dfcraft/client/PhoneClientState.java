package ru.dfcraft.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;
import ru.dfcraft.PhoneNetwork;

@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class PhoneClientState {
    private static PhoneNetwork.State current = empty();
    private static PhoneNetwork.ExtraState extra = emptyExtra();

    private PhoneClientState() { }

    private static PhoneNetwork.State empty() {
        return new PhoneNetwork.State(
            60, "", "", 0, 0, 0, 0, 0, false, "", "", false, false, false, false,
            0, 0, 0, false, 0, false, 0, 0, 0, 2500,
            1000, 0, "", 600, "", 0, 0, 0, 42, 1, 1, 0, 0,
            false, 0, 0, 0, "");
    }

    private static PhoneNetwork.ExtraState emptyExtra() {
        return new PhoneNetwork.ExtraState(
            100, false, 0, 0, 1, 1, 0, 0, 0, 0,
            0, "", "",
            false, 0, "", "", "", "", "", "", 0, 0, "", 0,
            0);
    }

    public static void receive(PhoneNetwork.State state) { current = state; }
    public static void receiveExtra(PhoneNetwork.ExtraState extraState) { extra = extraState; }
    public static PhoneNetwork.State get() { return current; }
    public static PhoneNetwork.ExtraState extra() { return extra; }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent.Post event) {
        if (Minecraft.getInstance().level == null) {
            current = empty();
            extra = emptyExtra();
            return;
        }
        // Дофаминовая яма: уже идущие ленты и повтор Dota закрываются, как только сервер закрыл доступ.
        if (extra.videoLocked()) {
            if (VideoFeed.isActive()) VideoFeed.closeAllForAftermath();
            if (DotaVideoPlayer.isActive()) DotaVideoPlayer.stop();
        }
    }
}
