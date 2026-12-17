package ru.dfcraft.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import ru.dfcraft.DFcraft;
import ru.dfcraft.KarinaEntity;
import ru.dfcraft.ModBlocks;
import ru.dfcraft.PhoneNetwork;

/** Mouse-wheel protein transfer selection & G-key confirmation for Karina and watermelons. */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = Dist.CLIENT)
public final class KarinaSignalClient {
    public static final KeyMapping SIGNAL_KEY = new KeyMapping(
        "key.dfcraft.karina_signal", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.dfcraft");

    private static int selectedProteinAmount = 10;

    private KarinaSignalClient() { }

    public record TransferTarget(boolean valid, String label, int entityId, BlockPos blockPos) { }

    public static int selectedAmount() {
        int avail = PhoneClientState.get().proteinGrams();
        if (avail < 5) return 0;
        return Math.clamp(selectedProteinAmount, 5, avail);
    }

    public static TransferTarget currentTarget() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) return new TransferTarget(false, "", -1, BlockPos.ZERO);
        if (PhoneClientState.get().proteinGrams() < 5) return new TransferTarget(false, "", -1, BlockPos.ZERO);
        HitResult hit = mc.hitResult;
        if (hit instanceof EntityHitResult ehr && ehr.getEntity() instanceof KarinaEntity karina
            && mc.player.distanceToSqr(karina) <= 30.0) {
            return new TransferTarget(true, karina.getDisplayName().getString(), karina.getId(), BlockPos.ZERO);
        }
        if (hit instanceof BlockHitResult bhr) {
            BlockPos pos = bhr.getBlockPos();
            if (mc.player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 30.0) {
                BlockState st = mc.level.getBlockState(pos);
                if (st.is(Blocks.MELON) || st.is(ModBlocks.HOLED_MELON.get())) {
                    return new TransferTarget(true, "Арбуз", -1, pos);
                }
            }
        }
        return new TransferTarget(false, "", -1, BlockPos.ZERO);
    }

    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        TransferTarget target = currentTarget();
        if (!target.valid()) return;
        int avail = PhoneClientState.get().proteinGrams();
        int step = event.getDeltaY() > 0 ? 5 : -5;
        selectedProteinAmount = Math.clamp(selectedAmount() + step, 5, Math.max(5, avail));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent.Post event) {
        if (!SIGNAL_KEY.consumeClick()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) return;
        TransferTarget target = currentTarget();
        if (target.valid()) {
            PhoneNetwork.sendProteinTransfer(target.entityId(), target.blockPos().getX(),
                target.blockPos().getY(), target.blockPos().getZ(), selectedAmount());
            return;
        }
        // Fallback: legacy seated Karina call if high protein
        if (PhoneClientState.get().proteinGrams() >= 5) {
            PhoneNetwork.send("karina_signal", "");
        }
    }
}
