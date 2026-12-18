package ru.dfcraft;

import java.util.Optional;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Мягкая интеграция с модом «Upgrader items» (modId = upgrader, автор EXEcheINZ,
 * предмет upgrader:upgrader). Жёсткой зависимости нет: предмет ищется в реестре
 * по id ТОЛЬКО в момент покупки, поэтому DFcraft грузится и без Upgrader.
 *
 * Валюта — DFC (DfKeys.DF_COINS, «крипта»). ДК/HC (DfKeys.HYPE_COINS) здесь
 * НЕ используются и не принимаются.
 *
 * Серверный класс: net.minecraft.client.* не импортирует.
 */
public final class UpgraderCompat {
    public static final String MOD_ID = "upgrader";
    public static final String DEFAULT_ITEM_ID = "upgrader:upgrader";
    /** Цена в DFC. Константа, т.к. её же показывает клиентский экран телефона (без лишнего сетевого поля). */
    public static final int PRICE_DFC = 1489;

    private UpgraderCompat() { }

    private static Optional<Item> resolve() {
        ResourceLocation id = ResourceLocation.tryParse(ServerConfig.upgraderItemId());
        if (id == null) id = ResourceLocation.tryParse(DEFAULT_ITEM_ID);
        if (id == null) return Optional.empty();
        return BuiltInRegistries.ITEM.getOptional(id).filter(i -> i != Items.AIR);
    }

    /** Установлен ли Upgrader на этом сервере (предмет есть в реестре). */
    public static boolean isAvailable() {
        return resolve().isPresent();
    }

    /** Действие телефона «shop_upgrader»: списать PRICE_DFC крипты и выдать Upgrader. */
    static int buy(ServerPlayer player, CompoundTag s) {
        if (!ServerConfig.upgraderShopEnabled()) {
            DFcraft.message(player, "Магазин Крипты сейчас закрыт.");
            return 0;
        }
        Optional<Item> item = resolve();
        if (item.isEmpty()) {
            DFcraft.message(player, "Мод Upgrader не установлен на сервере. DFC не списаны.");
            return 0;
        }
        int dfc = Math.max(0, s.getInt(DfKeys.DF_COINS));
        if (dfc < PRICE_DFC) {
            DFcraft.message(player, "Нужно " + PRICE_DFC + " DFC (у вас " + dfc + "). ДК не принимаются — только крипта.");
            return 0;
        }
        // Сначала собираем предмет, потом списываем: ошибка создания не должна съесть крипту.
        ItemStack stack = new ItemStack(item.get());
        s.putInt(DfKeys.DF_COINS, dfc - PRICE_DFC);
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6f, 1.0f);
        DFcraft.message(player, "Куплен Upgrader (−" + PRICE_DFC + " DFC). Остаток: " + (dfc - PRICE_DFC) + " DFC.");
        return 1;
    }
}
