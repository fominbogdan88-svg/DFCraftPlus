package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Sandevistan implant chip: equips into the chest slot like chest armor.
 * Press V (or /sandevistan) to activate for 15 s, 35 s cooldown (SandevistanService.DURATION / COOLDOWN).
 */
public final class SandevistanItem extends Item implements Equipable {
    public SandevistanItem(Properties properties) {
        super(properties);
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.CHEST;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.dfcraft.sandevistan.tooltip1").withStyle(ChatFormatting.AQUA));
        tip.add(Component.translatable("item.dfcraft.sandevistan.tooltip2").withStyle(ChatFormatting.GRAY));
        tip.add(Component.translatable("item.dfcraft.sandevistan.tooltip3").withStyle(ChatFormatting.GRAY));
    }
}
