package ru.dfcraft;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Set;
import java.util.UUID;

/** Temporary personal items: a high charge makes them usable, but does not grant permanent gear. */
public final class Surge {
    private static Set<Item> cachedTools;
    private static Set<Item> tools() {
        if (cachedTools == null) {
            cachedTools = Set.of(DFcraft.SURGE_PICKAXE.get(), DFcraft.SURGE_AXE.get(), DFcraft.SURGE_SHOVEL.get(),
                DFcraft.SURGE_HOE.get(), DFcraft.SURGE_SWORD.get(),
                DFcraft.SURGE_NETHERITE_PICKAXE.get(), DFcraft.SURGE_NETHERITE_AXE.get(),
                DFcraft.SURGE_NETHERITE_SHOVEL.get(), DFcraft.SURGE_NETHERITE_SWORD.get());
        }
        return cachedTools;
    }
    private static boolean isTool(ItemStack stack) { return !stack.isEmpty() && tools().contains(stack.getItem()); }
    private static boolean usable(ServerPlayer p, ItemStack stack) {
        if (!isTool(stack)) return true;
        CompoundTag state = DFcraft.state(p);
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return false;
        CompoundTag tag = data.copyTag();
        return tag.hasUUID(DfKeys.SURGE_OWNER) && tag.getUUID(DfKeys.SURGE_OWNER).equals(p.getUUID()) &&
            tag.hasUUID(DfKeys.SURGE_TOKEN) && state.hasUUID(DfKeys.SURGE_TOKEN) &&
            tag.getUUID(DfKeys.SURGE_TOKEN).equals(state.getUUID(DfKeys.SURGE_TOKEN)) &&
            state.getInt(DfKeys.SURGE_REMAINING) > 0 && state.getInt(DfKeys.DOPAMINE) >= 70 && !AbandonedWorld.inside(p);
    }

    private static Component choice(String label, String action) {
        return Component.literal("[" + label + "] ").withStyle(style -> style.withColor(ChatFormatting.AQUA)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/dfcraft surge_" + action)));
    }
    static void menu(ServerPlayer p) {
        p.sendSystemMessage(Component.translatable("dfcraft.surge.choose")
            .append(choice("Кирка", "pickaxe")).append(choice("Топор", "axe"))
            .append(choice("Лопата", "shovel")).append(choice("Меч", "sword")));
        say(p, "От 85 — алмазные, от 95 — незеритовые. Меч доступен от 90. Действуют 2 минуты или до снижения заряда ниже 70.");
    }
    static void request(ServerPlayer p, int choice) {
        CompoundTag s = DFcraft.state(p);
        if (AbandonedWorld.inside(p)) { say(p, "В Заброшенном мире инструменты недоступны."); return; }
        int dopamine = s.getInt(DfKeys.DOPAMINE);
        if (dopamine < 85) { say(p, "Для получения нужен заряд не ниже 85."); return; }
        if (choice == 3 && dopamine < 90) { say(p, "Для меча нужен заряд не ниже 90."); return; }
        if (choice < 0 || choice > 3) return;
        boolean starting = s.getInt(DfKeys.SURGE_REMAINING) <= 0;
        if (starting && s.getInt(DfKeys.SURGE_COOLDOWN) > 0) { say(p, "Новый набор пока недоступен."); return; }
        int mask = starting ? 0 : s.getInt(DfKeys.SURGE_ISSUED);
        int bit = 1 << choice;
        if ((mask & bit) != 0) { say(p, "Этот предмет уже выдан в текущем наборе."); return; }
        if (Integer.bitCount(mask) >= 2) { say(p, "В этом наборе уже выбрано два предмета."); return; }
        if (p.getInventory().getFreeSlot() < 0) { say(p, "Освободите слот: ваши вещи не будут заменены."); return; }
        boolean netherite = starting ? dopamine >= 95 : s.getInt(DfKeys.SURGE_TIER) == 2;
        if (starting) {
            s.putUUID(DfKeys.SURGE_TOKEN, UUID.randomUUID());
            s.putInt(DfKeys.SURGE_REMAINING, 120);
            s.putInt(DfKeys.SURGE_ISSUED, 0);
            s.putInt(DfKeys.SURGE_TIER, netherite ? 2 : 1);
        }
        ItemStack stack = new ItemStack(selectedTool(choice, netherite));
        CompoundTag tag = new CompoundTag();
        tag.putUUID(DfKeys.SURGE_OWNER, p.getUUID());
        tag.putUUID(DfKeys.SURGE_TOKEN, s.getUUID(DfKeys.SURGE_TOKEN));
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        var enchantments = p.level().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        stack.enchant(enchantments.getHolderOrThrow(Enchantments.UNBREAKING), 2);
        stack.enchant(enchantments.getHolderOrThrow(choice == 3 ? Enchantments.SHARPNESS : Enchantments.EFFICIENCY), netherite ? 3 : 2);
        if (!p.getInventory().add(stack)) {
            if (starting) { s.putInt(DfKeys.SURGE_REMAINING, 0); s.remove(DfKeys.SURGE_TOKEN); }
            say(p, "Не удалось выдать предмет. Освободите место и попробуйте снова.");
            return;
        }
        if (starting) s.putInt(DfKeys.SURGE_COOLDOWN, 240);
        s.putInt(DfKeys.SURGE_ISSUED, mask | bit);
        say(p, "Предмет выдан. Он временный и исчезнет после окончания набора.");
    }
    private static Item selectedTool(int choice, boolean netherite) {
        if (netherite) return switch (choice) {
            case 0 -> DFcraft.SURGE_NETHERITE_PICKAXE.get();
            case 1 -> DFcraft.SURGE_NETHERITE_AXE.get();
            case 2 -> DFcraft.SURGE_NETHERITE_SHOVEL.get();
            default -> DFcraft.SURGE_NETHERITE_SWORD.get();
        };
        return switch (choice) {
            case 0 -> DFcraft.SURGE_PICKAXE.get();
            case 1 -> DFcraft.SURGE_AXE.get();
            case 2 -> DFcraft.SURGE_SHOVEL.get();
            default -> DFcraft.SURGE_SWORD.get();
        };
    }
    private static void say(ServerPlayer p, String text) { DFcraft.message(p, text); }
    private static void cleanInvalid(ServerPlayer p) {
        boolean changed = false;
        for (int slot = 0; slot < p.getInventory().getContainerSize(); slot++) {
            ItemStack stack = p.getInventory().getItem(slot);
            if (isTool(stack) && !usable(p, stack)) { p.getInventory().setItem(slot, ItemStack.EMPTY); changed = true; }
        }
        ItemStack carried = p.containerMenu.getCarried();
        if (isTool(carried) && !usable(p, carried)) { p.containerMenu.setCarried(ItemStack.EMPTY); changed = true; }
        // Temporary tools cannot be deposited in non-player slots of an open container.
        for (Slot slot : p.containerMenu.slots) {
            ItemStack stack = slot.getItem();
            if (slot.container != p.getInventory() && isTool(stack)) { slot.set(ItemStack.EMPTY); changed = true; }
        }
        if (changed) p.containerMenu.broadcastChanges();
    }
    private static void benefit(ServerPlayer p) {
        // Do not replace equal/stronger effects from food, beacons, or other mods.
        MobEffectInstance speed = p.getEffect(MobEffects.MOVEMENT_SPEED);
        if (speed == null) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 0, true, false, false));
        MobEffectInstance haste = p.getEffect(MobEffects.DIG_SPEED);
        if (haste == null) p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 60, 0, true, false, false));
    }
    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent.Post event) {
        if (!(event.player instanceof ServerPlayer p)) return;
        CompoundTag s = DFcraft.state(p);
        if (s.getInt(DfKeys.SURGE_REMAINING) > 0 && (s.getInt(DfKeys.DOPAMINE) < 70 || AbandonedWorld.inside(p))) {
            s.putInt(DfKeys.SURGE_REMAINING, 0);
            say(p, "Временный набор исчез: заряд упал или вы покинули обычный мир.");
        }
        if (s.getInt(DfKeys.SURGE_REMAINING) > 0 || p.tickCount % 5 == 0) {
            cleanInvalid(p);
        }
        if (p.tickCount % 20 != 0) return;
        if (s.getInt(DfKeys.SURGE_COOLDOWN) > 0) s.putInt(DfKeys.SURGE_COOLDOWN, s.getInt(DfKeys.SURGE_COOLDOWN) - 1);
        if (s.getInt(DfKeys.SURGE_REMAINING) > 0) {
            benefit(p);
            s.putInt(DfKeys.SURGE_REMAINING, s.getInt(DfKeys.SURGE_REMAINING) - 1);
        }
    }
    @SubscribeEvent public void breakBlock(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer p && !usable(p, p.getMainHandItem())) event.setCanceled(true);
    }
    @SubscribeEvent public void attack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && !usable(p, p.getMainHandItem())) event.setCanceled(true);
    }
    @SubscribeEvent public void use(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer p && !usable(p, p.getItemInHand(event.getHand()))) event.setCanceled(true);
    }
    @SubscribeEvent public void toss(ItemTossEvent event) {
        if (isTool(event.getEntity().getItem())) event.setCanceled(true);
    }
    @SubscribeEvent public void drops(LivingDropsEvent event) {
        if (event.getEntity() instanceof ServerPlayer) event.getDrops().removeIf(e -> isTool(e.getItem()));
    }
}
