package ru.dfcraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Ножницы + обычный арбуз (ПКМ по блоку) = арбуз с отверстием. Отверстие появляется на той грани,
 * по которой кликнули (если кликнули сверху/снизу — на стороне, обращённой к игроку).
 * Старый способ (передача белка через телефон) работает как раньше.
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID)
public final class MelonShears {
    private MelonShears() { }

    @SubscribeEvent
    public static void carve(PlayerInteractEvent.RightClickBlock event) {
        ItemStack tool = event.getItemStack();
        if (!tool.is(Items.SHEARS)) return;
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        if (!level.getBlockState(pos).is(Blocks.MELON)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (!(level instanceof ServerLevel server) || !(event.getEntity() instanceof ServerPlayer player)) return;

        Direction clicked = event.getFace();
        Direction facing = clicked != null && clicked.getAxis().isHorizontal()
            ? clicked : player.getDirection().getOpposite();
        server.setBlockAndUpdate(pos, ModBlocks.HOLED_MELON.get().defaultBlockState()
            .setValue(HoledMelonBlock.FACING, facing));
        tool.hurtAndBreak(1, player, LivingEntity.getSlotForHand(event.getHand()));
        server.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1.0f, 0.9f);
        server.sendParticles(ParticleTypes.COMPOSTER, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
            14, 0.3, 0.3, 0.3, 0.05);
        server.addFreshEntity(new ItemEntity(server, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
            new ItemStack(Items.MELON_SLICE, 2 + player.getRandom().nextInt(2))));
    }
}
