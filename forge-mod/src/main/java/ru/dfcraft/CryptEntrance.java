package ru.dfcraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Алтарь церкви Погоста. Механика самой Крипты не меняется — меняется только расположение входа. */
@Mod.EventBusSubscriber(modid = DFcraft.ID)
public final class CryptEntrance {
    private CryptEntrance() { }

    @SubscribeEvent
    public static void use(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel lv)) return;
        if (e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty()) return;
        // Деревни теперь стоят в сером измерении Ди, поэтому и данные земель лежат на его уровне.
        AbandonedLands.Data d = AbandonedLands.data(AbandonedLands.levels(lv.getServer()));
        if (d.crypt == Long.MIN_VALUE) return;
        BlockPos altar = BlockPos.of(d.crypt);
        if (!e.getPos().equals(altar) || !lv.getBlockState(altar).is(Blocks.CHISELED_STONE_BRICKS)) return;
        lv.setBlock(altar, Blocks.AIR.defaultBlockState(), 3);                        // верх алтаря уходит
        lv.setBlock(altar.below(2), Blocks.AIR.defaultBlockState(), 3);               // и крышка шахты под полом
        lv.setBlock(altar.below(1), Blocks.AIR.defaultBlockState(), 3);
        lv.playSound(null, altar, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 1.0f, 0.5f);
        lv.sendParticles(ParticleTypes.POOF, altar.getX() + .5, altar.getY() + .5, altar.getZ() + .5, 20, .4, .3, .4, .02);
        p.sendSystemMessage(Component.translatable("dfcraft.lands.crypt_open"));
        e.setCanceled(true);
    }
}
