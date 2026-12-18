package ru.dfcraft.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.CyberScooterEntity;
import ru.dfcraft.DFcraft;

/**
 * Пока игрок едет на самокате, обе руки вытянуты вперёд — он держится за руль.
 * Pre срабатывает после PlayerRenderer.setModelProperties(), поэтому наша поза не перетирается;
 * Post возвращает позы в EMPTY, чтобы модель (общая для всех игроков) не «залипла».
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class ScooterRiderPose {
    private ScooterRiderPose() { }

    @SubscribeEvent
    public static void pre(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity().getVehicle() instanceof CyberScooterEntity)) return;
        PlayerModel<?> model = event.getRenderer().getModel();
        model.rightArmPose = HumanoidModel.ArmPose.CROSSBOW_HOLD;
        model.leftArmPose = HumanoidModel.ArmPose.CROSSBOW_HOLD;
    }

    @SubscribeEvent
    public static void post(RenderPlayerEvent.Post event) {
        if (!(event.getEntity().getVehicle() instanceof CyberScooterEntity)) return;
        PlayerModel<?> model = event.getRenderer().getModel();
        model.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
    }
}
