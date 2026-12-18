package ru.dfcraft;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * Апгрейдер телефона (заменил ритм-кликер и «Сейф»).
 *
 * <ul>
 *   <li>{@link #exchange} — отдать предмет и сразу получить дофамин, равный его цене
 *       ({@link DopamineValue});</li>
 *   <li>{@link #wheel} — поставить предмет на колесо: с шансом 50% цена удваивается и
 *       переводится в дофаминовые койны (ДК), иначе предмет сгорает.</li>
 * </ul>
 * Одно и то же колесо используется во всех кликерах телефона (Апгрейдер, Крипта).
 */
public final class PhoneUpgrader {
    /** За одну операцию телефон отдаёт не больше целой шкалы дофамина. */
    public static final int MAX_DOPAMINE_PER_EXCHANGE = 100;
    public static final String WIN_TAG = "[WIN] ";
    public static final String LOSE_TAG = "[LOSE] ";

    private PhoneUpgrader() { }

    private static ItemStack stackAt(ServerPlayer player, int slot) {
        var items = player.getInventory().items;
        if (slot < 0 || slot >= items.size()) return ItemStack.EMPTY;
        return items.get(slot);
    }

    /** Предмет → дофамин. {@code all} — отдать столько штук стака, сколько влезает в 100 ДП. */
    public static int exchange(ServerPlayer player, int slot, boolean all) {
        ItemStack stack = stackAt(player, slot);
        if (stack.isEmpty()) return 0;
        int price = DopamineValue.price(stack);
        if (price <= 0) {
            DFcraft.message(player, "Этот предмет апгрейдер не принимает.");
            return 0;
        }
        int count = all ? stack.getCount() : 1;
        int taken = 0;
        int gain = 0;
        while (taken < count && (taken == 0 || gain + price <= MAX_DOPAMINE_PER_EXCHANGE)) {
            gain += price;
            taken++;
        }
        gain = Math.min(gain, MAX_DOPAMINE_PER_EXCHANGE);
        String name = stack.getHoverName().getString();
        stack.shrink(taken);
        player.containerMenu.broadcastChanges();
        DFcraft.grantPhoneDopamine(player, "upgrader", gain);
        DFcraft.grantPhoneAddiction(player, Math.max(1, gain / 8));
        player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7f, 1.2f);
        DFcraft.message(player, "Апгрейдер: " + name + " ×" + taken + " → +" + gain + " дофамина");
        return 1;
    }

    /** Колесо: 50% — цена ×2 в дофаминовых койнах, 50% — предмет сгорает. */
    public static int wheel(ServerPlayer player, int slot) {
        ItemStack stack = stackAt(player, slot);
        if (stack.isEmpty()) return 0;
        int price = DopamineValue.price(stack);
        if (price <= 0) {
            DFcraft.message(player, "Этот предмет колесо не принимает.");
            return 0;
        }
        String name = stack.getHoverName().getString();
        stack.shrink(1);
        player.containerMenu.broadcastChanges();
        boolean win = player.getRandom().nextBoolean();
        if (win) {
            int coins = price * 2;
            YouthSystems.addHypeCoins(player, coins);
            player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.4f);
            DFcraft.message(player, WIN_TAG + name + ": цена " + price + " ×2 = +" + coins + " ДК");
        } else {
            player.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.7f, 0.6f);
            DFcraft.message(player, LOSE_TAG + name + " сгорел (цена была " + price + ")");
        }
        return 1;
    }

    /** Нужен только для совместимости со старыми сохранениями: ключ сейфа больше не используется. */
    static void dropLegacyVault(CompoundTag state) {
        state.remove("vaultValue");
    }
}
