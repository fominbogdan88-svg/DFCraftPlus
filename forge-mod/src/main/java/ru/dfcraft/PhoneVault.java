package ru.dfcraft;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.ShulkerBoxBlock;

/**
 * Phone vault ("сейф"): junk from the inventory can be traded in for stored value,
 * and the stored value can be converted back into dopamine in 20% portions.
 */
public final class PhoneVault {
    public static final int VALUE_PER_DOPAMINE = 8;
    public static final int VAULT_CAP = 100_000;
    public static final int WITHDRAW_PORTION = 20;
    private static final String KEY = "vaultValue";

    private PhoneVault() {
    }

    public static int stored(CompoundTag state) {
        return Math.clamp(state.getInt(KEY), 0, VAULT_CAP);
    }

    /** Rarity + stackability + enchantments decide what a single item is worth. */
    public static int itemValue(ItemStack stack) {
        if (stack.isEmpty() || forbidden(stack)) {
            return 0;
        }
        int base = switch (stack.getRarity()) {
            case COMMON -> 1;
            case UNCOMMON -> 3;
            case RARE -> 6;
            case EPIC -> 12;
        };
        if (stack.getMaxStackSize() == 1) {
            base *= 3;
        }
        int enchants = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).size();
        return base + enchants * 4;
    }

    /** Quest items, the phone itself and containers must never be sold. */
    public static boolean forbidden(ItemStack stack) {
        if (stack.isEmpty()) {
            return true;
        }
        if (stack.is(DFcraft.PHONE.get()) || stack.is(DFcraft.SANDEVISTAN.get())) {
            return true;
        }
        return stack.getItem() instanceof BlockItem blockItem
                && blockItem.getBlock() instanceof ShulkerBoxBlock;
    }

    /** Moves the stack in {@code slot} (or every stack of that item) into the vault. */
    public static int deposit(ServerPlayer player, int slot, boolean all) {
        CompoundTag state = DFcraft.state(player);
        if (!PhoneBatteryService.hasPower(player)) {
            DFcraft.message(player, "Телефон разряжен (0%). Используйте Пауэрбанк или Док-станцию.");
            return 0;
        }
        var items = player.getInventory().items;
        if (slot < 0 || slot >= items.size()) {
            return 0;
        }
        ItemStack sample = items.get(slot);
        if (sample.isEmpty()) {
            return 0;
        }
        if (forbidden(sample)) {
            DFcraft.message(player, "Этот предмет сейф не принимает.");
            return 0;
        }
        int stored = stored(state);
        int gained = 0;
        int moved = 0;
        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (all ? !ItemStack.isSameItem(stack, sample) : i != slot) {
                continue;
            }
            int value = itemValue(stack) * stack.getCount();
            if (stored + gained + value > VAULT_CAP) {
                break;
            }
            gained += value;
            moved += stack.getCount();
            items.set(i, ItemStack.EMPTY);
        }
        if (gained <= 0) {
            DFcraft.message(player, "Сейф заполнен — заберите дофамин.");
            return 0;
        }
        state.putInt(KEY, stored + gained);
        player.containerMenu.broadcastChanges();
        player.playNotifySound(SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 1.4f);
        DFcraft.message(player, "Сейф: +" + gained + " за " + moved + " шт. (всего " + (stored + gained) + ")");
        return 1;
    }

    /** Converts {@link #WITHDRAW_PORTION}% of the vault into dopamine. */
    public static int withdraw(ServerPlayer player) {
        CompoundTag state = DFcraft.state(player);
        int stored = stored(state);
        if (stored < VALUE_PER_DOPAMINE) {
            DFcraft.message(player, "В сейфе пусто.");
            return 0;
        }
        int portion = Math.max(VALUE_PER_DOPAMINE, stored * WITHDRAW_PORTION / 100);
        int points = portion / VALUE_PER_DOPAMINE;
        state.putInt(KEY, stored - portion);
        DFcraft.grantPhoneDopamine(player, "vault", points);
        DFcraft.grantPhoneAddiction(player, Math.max(1, points / 2));
        player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7f, 1.1f);
        DFcraft.message(player, "Сейф → дофамин: +" + points + " (осталось " + (stored - portion) + ")");
        return 1;
    }
}
