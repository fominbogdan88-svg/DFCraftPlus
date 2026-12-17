package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Craftable/buyable portable battery pack with 3 charges (+50% phone battery each). */
public final class PowerbankItem extends Item {
    public PowerbankItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            if (!DFcraft.hasPhone(sp)) {
                sp.displayClientMessage(Component.translatable("dfcraft.powerbank.need_phone").withStyle(ChatFormatting.YELLOW), true);
                return InteractionResultHolder.fail(stack);
            }
            int current = PhoneBatteryService.battery(sp);
            if (current >= 100) {
                sp.displayClientMessage(Component.translatable("dfcraft.powerbank.full").withStyle(ChatFormatting.GREEN), true);
                return InteractionResultHolder.fail(stack);
            }
            int next = PhoneBatteryService.charge(sp, 50);
            if (!sp.getAbilities().instabuild) {
                stack.hurtAndBreak(1, sp, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            }
            if (level instanceof ServerLevel srv) {
                srv.sendParticles(ParticleTypes.ELECTRIC_SPARK, sp.getX(), sp.getY() + 1.1, sp.getZ(), 16, 0.3, 0.4, 0.3, 0.08);
            }
            level.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, 1.5f);
            sp.displayClientMessage(Component.translatable("dfcraft.auto.pauerbank_zaryad_telefona_s", next).withStyle(ChatFormatting.AQUA), true);
            PhoneNetwork.sync(sp);
            return InteractionResultHolder.consume(stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.dfcraft.powerbank.tooltip").withStyle(ChatFormatting.AQUA));
    }
}
