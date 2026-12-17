package ru.dfcraft.client;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.dfcraft.DFcraft;
import ru.dfcraft.NutritionSystem;

/** Adds cleanly separated nutrition values to every edible item's tooltip. */
@Mod.EventBusSubscriber(modid = DFcraft.ID, value = net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class NutritionTooltip {
    private NutritionTooltip() { }

    @SubscribeEvent public static void itemTooltip(ItemTooltipEvent event) {
        NutritionSystem.Profile profile = NutritionSystem.profile(event.getItemStack());
        if (profile == null) return;
        var tooltip = event.getToolTip();
        NutritionSystem.BlockMeal blockMeal = NutritionSystem.blockMeal(event.getItemStack());
        if (blockMeal != null) tooltip.add(Component.translatable(
            "tooltip.dfcraft.nutrition.block_food", blockMeal.hungerPoints()).withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.dfcraft.nutrition.protein", profile.proteinGrams())
            .withStyle(ChatFormatting.GOLD));
        if (profile.potassiumMg() > 0) {
            tooltip.add(Component.translatable("tooltip.dfcraft.nutrition.potassium", "+" + profile.potassiumMg())
                .withStyle(ChatFormatting.AQUA));
        } else if (profile.potassiumDrainMg() > 0) {
            tooltip.add(Component.translatable("dfcraft.auto.rashod_kaliya_k_s_mg_za_porciyu", profile.potassiumDrainMg())
                .withStyle(ChatFormatting.RED));
        }
    }
}
