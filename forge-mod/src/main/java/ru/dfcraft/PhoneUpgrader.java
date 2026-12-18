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
    public static final String SPIN_TAG = "[SPIN] ";
    /** Через сколько тиков после нажатия сервер выплачивает выигрыш: клиентская анимация (~1.8 с) успевает закончиться. */
    public static final int WHEEL_RESOLVE_TICKS = 44;
    /**
     * Сегменты колеса: {множитель, вес}. 0 = предмет сгорает. Чем выше степень двойки — тем реже.
     * Ожидание (EV) ≈ 1.16 от цены; меняйте только веса, клиент подхватит любые значения из REEL.
     */
    public static final int[][] WHEEL = {{0, 700}, {2, 200}, {4, 60}, {8, 25}, {16, 10}, {32, 5}};
    private static final String K_TICKS = "wheelPendingTicks";
    private static final String K_MULT = "wheelPendingMult";
    private static final String K_PRICE = "wheelPendingPrice";
    private static final String K_NAME = "wheelPendingName";

    static int rollMultiplier(net.minecraft.util.RandomSource rnd) {
        int total = 0;
        for (int[] w : WHEEL) total += w[1];
        int r = rnd.nextInt(total);
        for (int[] w : WHEEL) {
            r -= w[1];
            if (r < 0) return w[0];
        }
        return 0;
    }

    public static int wheel(ServerPlayer player, int slot) {
        CompoundTag s = DFcraft.state(player);
        if (s.getInt(K_TICKS) > 0) {
            DFcraft.message(player, "Колесо ещё крутится.");
            return 0;
        }
        ItemStack stack = stackAt(player, slot);
        if (stack.isEmpty()) return 0;
        int price = DopamineValue.price(stack);
        if (price <= 0) {
            DFcraft.message(player, "Этот предмет колесо не принимает.");
            return 0;
        }
        String name = stack.getHoverName().getString();
        int mult = rollMultiplier(player.getRandom());
        stack.shrink(1);
        player.containerMenu.broadcastChanges();
        // Результат известен сразу (клиент докручивает до него), но ДЕНЬГИ выдаются только в tickWheel().
        s.putInt(K_TICKS, WHEEL_RESOLVE_TICKS);
        s.putInt(K_MULT, mult);
        s.putInt(K_PRICE, price);
        s.putString(K_NAME, name);
        DFcraft.message(player, SPIN_TAG + mult + "|" + price + "|" + name);
        return 1;
    }

    /** Вызывается каждый тик из PlayerTickService: выплата ровно после остановки колеса. */
    static void tickWheel(ServerPlayer player) {
        CompoundTag s = DFcraft.state(player);
        int t = s.getInt(K_TICKS);
        if (t <= 0) return;
        t--;
        if (t > 0) {
            s.putInt(K_TICKS, t);
            if (t % 4 == 0 && t > 14) {
                player.playNotifySound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.25f, 1.4f);
            }
            return;
        }
        s.putInt(K_TICKS, 0);
        int mult = s.getInt(K_MULT);
        int price = s.getInt(K_PRICE);
        String name = s.getString(K_NAME);
        if (mult > 0) {
            int coins = price * mult;
            YouthSystems.addHypeCoins(player, coins);
            player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, mult >= 8 ? 1.8f : 1.4f);
            DFcraft.message(player, WIN_TAG + name + ": цена " + price + " ×" + mult + " = +" + coins + " ДК");
        } else {
            player.playNotifySound(SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.7f, 0.6f);
            DFcraft.message(player, LOSE_TAG + name + " сгорел (цена была " + price + ")");
        }
        PhoneNetwork.sync(player);
    }

    /** Нужен только для совместимости со старыми сохранениями: ключ сейфа больше не используется. */
    static void dropLegacyVault(CompoundTag state) {
        state.remove("vaultValue");
    }
}
