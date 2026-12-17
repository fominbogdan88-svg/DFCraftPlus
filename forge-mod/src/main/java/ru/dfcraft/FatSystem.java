package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Fat mode: below {@link NutritionSystem#FAT_ARMOR_THRESHOLD_MG} normal chest/leg armor no longer fits.
 * Armor is re-fitted at an anvil with one ingot of its own material; a chestplate that cannot be taken off
 * in time chokes the player and then tears. Dopamine decays faster the fatter the player is.
 */
public final class FatSystem {
    /** Custom-data flag marking armor that was re-fitted for a fat belly. */
    public static final String FAT_FIT_TAG = "dfcraftFatFit";
    /** Custom model data id that swaps a chestplate sheet for its fat-fit item model. */
    public static final int FAT_MODEL_ID = 7421;
    private static final Component FAT_FIT_LORE =
        Component.literal("Для толстяков: налезает на пузо").withStyle(ChatFormatting.GOLD);
    private static final int CHOKE_TICKS = 60;
    private static final int CHOKE_DAMAGE_INTERVAL = 20;
    private static final int SADNESS_INTERVAL_TICKS = 2_400;
    private static final String[] SADNESS_LINES = {
        "Живот мешает: ремень трещит, настроение падает.",
        "Пузо давит на грудную клетку, дышать тяжелее.",
        "Одежда жмёт: хочется просто сесть и ничего не делать.",
        "Тело тяжёлое, мысли вязнут. Настроение ползёт вниз."
    };

    public FatSystem() { }

    // ---------------------------------------------------------------- right click

    @SubscribeEvent
    public void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!isNormalChestOrLegArmor(event.getItemStack())) return;
        if (!NutritionSystem.isFat(NutritionSystem.potassiumMg(DFcraft.state(player)))) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        player.displayClientMessage(Component.literal(
            "Пузо не даёт надеть броню — её нужно перековать на наковальне.")
            .withStyle(ChatFormatting.RED), true);
    }

    // ---------------------------------------------------------------- anvil re-fitting

    @SubscribeEvent
    public void onAnvilUpdate(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();
        if (left.isEmpty() || right.isEmpty()) return;
        if (!isNormalChestOrLegArmor(left)) return;
        if (!matchesMaterial(left, right)) return;
        ItemStack output = left.copy();
        markFatFit(output, event.getName());
        event.setOutput(output);
        event.setCost(3);
        event.setMaterialCost(1);
    }

    /** True when the right-hand stack is one ingot of the armor's own material (netherite scrap also counts). */
    private static boolean matchesMaterial(ItemStack armor, ItemStack material) {
        if (material.getCount() < 1) return false;
        if (!(armor.getItem() instanceof ArmorItem armorItem)) return false;
        Holder<ArmorMaterial> holder = armorItem.getMaterial();
        Ingredient repair = holder.value().repairIngredient().get();
        if (repair.test(material)) return true;
        // Netherite armor also accepts a single netherite scrap.
        return holder.unwrapKey().map(key -> key.location().getPath().equals("netherite")).orElse(false)
            && material.is(Items.NETHERITE_SCRAP);
    }

    /** Copies the armor and adds the fat-fit flag plus its gold lore line; keeps enchantments and damage. */
    private static void markFatFit(ItemStack stack, String name) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(FAT_FIT_TAG, true));
        // Chestplates also get a wider item model (predicate custom_model_data in the vanilla overrides).
        if (stack.getItem() instanceof ArmorItem armorItem && armorItem.getType() == ArmorItem.Type.CHESTPLATE) {
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(FAT_MODEL_ID));
        }
        ItemLore lore = stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY);
        if (!hasFatFitLore(lore)) stack.set(DataComponents.LORE, lore.withLineAdded(FAT_FIT_LORE));
        if (name != null && !name.isBlank()) stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
    }

    private static boolean hasFatFitLore(ItemLore lore) {
        for (Component line : lore.lines()) {
            if (line.getString().equals(FAT_FIT_LORE.getString())) return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- per-tick body check

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent.Post event) {
        if (!(event.player instanceof ServerPlayer player)) return;
        if (player.isSpectator()) return;
        CompoundTag state = DFcraft.state(player);
        boolean fat = NutritionSystem.isFat(NutritionSystem.potassiumMg(state));
        boolean wasFat = state.getBoolean(DfKeys.FAT_WAS_FAT);
        state.putBoolean(DfKeys.FAT_WAS_FAT, fat);
        if (!fat) {
            cancelChoke(state);
            state.putInt(DfKeys.FAT_SAD_TICKS, 0);
            return;
        }
        tickArmor(player, state, wasFat);
        tickSadness(player, state);
    }

    private void tickArmor(ServerPlayer player, CompoundTag state, boolean wasFat) {
        // Leggings slide off at once: no drama, just a small mood hit.
        if (isNormalArmor(player.getItemBySlot(EquipmentSlot.LEGS), ArmorItem.Type.LEGGINGS)) {
            eject(player, EquipmentSlot.LEGS, 2);
        }
        if (!isNormalArmor(player.getItemBySlot(EquipmentSlot.CHEST), ArmorItem.Type.CHESTPLATE)) {
            cancelChoke(state);
            return;
        }
        if (state.getInt(DfKeys.FAT_CHOKE_TICKS) > 0) {
            continueChoke(player, state);
        } else if (!wasFat) {
            // Became fat while already wearing it: the belly starts to tear it apart.
            startChoke(player, state);
        } else {
            // Put on while already fat: it just will not stay on.
            eject(player, EquipmentSlot.CHEST, 2);
        }
    }

    private static void cancelChoke(CompoundTag state) {
        if (state.getInt(DfKeys.FAT_CHOKE_TICKS) <= 0 && state.getInt(DfKeys.FAT_CHOKE_DAMAGE_TICKS) <= 0) return;
        state.putInt(DfKeys.FAT_CHOKE_TICKS, 0);
        state.putInt(DfKeys.FAT_CHOKE_DAMAGE_TICKS, 0);
    }

    private static void startChoke(ServerPlayer player, CompoundTag state) {
        state.putInt(DfKeys.FAT_CHOKE_TICKS, CHOKE_TICKS);
        state.putInt(DfKeys.FAT_CHOKE_DAMAGE_TICKS, 0);
        addDopamine(player, -5);
        player.displayClientMessage(Component.literal(
            "Пузо распирает грудную броню изнутри — она вот-вот треснет!")
            .withStyle(ChatFormatting.RED), false);
    }

    private void continueChoke(ServerPlayer player, CompoundTag state) {
        int remaining = state.getInt(DfKeys.FAT_CHOKE_TICKS) - 1;
        state.putInt(DfKeys.FAT_CHOKE_TICKS, remaining);
        player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 60, 0, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, false, false));
        player.setAirSupply(Math.min(player.getAirSupply(), 40));
        int damageTicks = state.getInt(DfKeys.FAT_CHOKE_DAMAGE_TICKS) + 1;
        if (damageTicks >= CHOKE_DAMAGE_INTERVAL) {
            damageTicks = 0;
            player.hurt(player.damageSources().drown(), 1.0f);
        }
        state.putInt(DfKeys.FAT_CHOKE_DAMAGE_TICKS, damageTicks);
        if (remaining <= 0) tearChestplate(player, state);
    }

    private static void tearChestplate(ServerPlayer player, CompoundTag state) {
        cancelChoke(state);
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.isEmpty()) return;
        player.onEquippedItemBroken(chest.getItem(), EquipmentSlot.CHEST);
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        player.playNotifySound(SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 1.0f, 0.8f);
        player.containerMenu.broadcastChanges();
        addDopamine(player, -10);
        player.displayClientMessage(Component.literal("Грудная броня треснула по швам!")
            .withStyle(ChatFormatting.RED), false);
    }

    /** Puts the armor back into the inventory (or on the ground) and docks a little dopamine. */
    private static void eject(ServerPlayer player, EquipmentSlot slot, int dopaminePenalty) {
        ItemStack stack = player.getItemBySlot(slot);
        if (stack.isEmpty()) return;
        player.setItemSlot(slot, ItemStack.EMPTY);
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        player.playNotifySound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 0.6f, 0.7f);
        player.containerMenu.broadcastChanges();
        addDopamine(player, -dopaminePenalty);
        player.displayClientMessage(Component.literal(
            slot == EquipmentSlot.LEGS ? "Штаны больше не налезают на пузо." : "Броня соскользнула с пуза.")
            .withStyle(ChatFormatting.YELLOW), true);
    }

    private static void tickSadness(ServerPlayer player, CompoundTag state) {
        int ticks = state.getInt(DfKeys.FAT_SAD_TICKS) + 1;
        if (ticks < SADNESS_INTERVAL_TICKS) {
            state.putInt(DfKeys.FAT_SAD_TICKS, ticks);
            return;
        }
        state.putInt(DfKeys.FAT_SAD_TICKS, 0);
        // Sugar vision keeps the mood artificially high, so the sad message is skipped.
        if (state.getInt(DfKeys.SUGAR_VISION_SECONDS) > 0) return;
        String line = SADNESS_LINES[player.getRandom().nextInt(SADNESS_LINES.length)];
        player.sendSystemMessage(Component.literal(line).withStyle(ChatFormatting.GRAY));
    }

    private static void addDopamine(ServerPlayer player, int delta) {
        CompoundTag state = DFcraft.state(player);
        state.putInt(DfKeys.DOPAMINE, Math.clamp(state.getInt(DfKeys.DOPAMINE) + delta, 0, 100));
    }

    /** Normal armor of the given slot that has not been re-fitted for a fat belly yet. */
    private static boolean isNormalArmor(ItemStack stack, ArmorItem.Type type) {
        if (!(stack.getItem() instanceof ArmorItem armorItem)) return false;
        if (armorItem.getType() != type) return false;
        return !stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBoolean(FAT_FIT_TAG);
    }

    /** True when the stack has already been re-fitted for a fat belly. */
    public static boolean isFatFit(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBoolean(FAT_FIT_TAG);
    }

    private static boolean isNormalChestOrLegArmor(ItemStack stack) {
        return isNormalArmor(stack, ArmorItem.Type.CHESTPLATE) || isNormalArmor(stack, ArmorItem.Type.LEGGINGS);
    }
}
