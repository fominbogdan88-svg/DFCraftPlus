package ru.dfcraft;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.Level;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import ru.dfcraft.client.PhoneScreen;

import static ru.dfcraft.DFcraft.*;
import static ru.dfcraft.PodikService.*;

/**
 * Предметы мода с собственным поведением (вынесено из DFcraft.java, F23).
 * Доступ к состоянию игрока и наградам идёт через package-private методы {@link DFcraft}.
 */
public final class ModItems {
    private ModItems() {
    }

    public static final class OctopusSugar extends Item {
        private final int dopamine;
        private final int addiction;
        private final int kind;
        public OctopusSugar(int dopamine, int addiction, int kind) {
            super(new Item.Properties());
            this.dopamine = dopamine;
            this.addiction = addiction;
            this.kind = kind;
        }
        @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            super.appendHoverText(stack, context, tooltip, flag);
            String key = switch (kind) {
                case 0 -> "item.dfcraft.sugar_spark.tooltip";
                case 1 -> "item.dfcraft.sugar_wave.tooltip";
                default -> "item.dfcraft.sugar_black.tooltip";
            };
            tooltip.add(Component.translatable(key));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
            CompoundTag s = state(p);
            // Экстренный патч: «Волна» (kind 1) отключена — предмет может остаться в инвентаре, но не срабатывает.
            if (kind == 1 && !ServerConfig.waveEnabled()) {
                message(p, "Волны сейчас нет в наличии.");
                return InteractionResultHolder.fail(stack);
            }
            if (AbandonedWorld.inside(p)) { message(p, "Наркота здесь не действует."); return InteractionResultHolder.fail(stack); }
            if (s.getInt(DfKeys.SUGAR_COOLDOWN) > 0) {
                message(p, "Наркоту пока нельзя использовать снова.");
                return InteractionResultHolder.fail(stack);
            }
            if (s.getInt(DfKeys.SUGAR_CONFIRM_TIMER) <= 0 || s.getInt(DfKeys.SUGAR_CONFIRM_KIND) != kind + 1) {
                s.putInt(DfKeys.SUGAR_CONFIRM_KIND, kind + 1);
                s.putInt(DfKeys.SUGAR_CONFIRM_TIMER, 10);
                message(p, "Наркота затруднит восстановление. Используйте ещё раз в течение 10 секунд для подтверждения.");
                return InteractionResultHolder.consume(stack);
            }
            s.putInt(DfKeys.SUGAR_CONFIRM_TIMER, 0);
            s.putInt(DfKeys.SUGAR_CONFIRM_KIND, 0);
            if (!s.getBoolean(DfKeys.FREEDOM)) addToleratedDopamine(s, "sugar", dopamine);
            addAddiction(s, addiction);
            s.putInt(DfKeys.SUGAR_COOLDOWN, 90);
            s.putInt(DfKeys.SUGAR_RECOVERY, 300);

            int boostedSeconds = switch (kind) {
                case 0 -> 20 * SUGAR_EFFECT_DURATION_MULTIPLIER;
                case 1 -> 30 * SUGAR_EFFECT_DURATION_MULTIPLIER;
                default -> 60 * SUGAR_EFFECT_DURATION_MULTIPLIER;
            };
            int happiness = Math.clamp(s.getInt(DfKeys.SUGAR_VISION_SECONDS), 0, HAPPINESS_BAR_MAX_SECONDS);
            happiness = Math.min(HAPPINESS_BAR_MAX_SECONDS, happiness + boostedSeconds);
            s.putInt(DfKeys.SUGAR_VISION_SECONDS, happiness);
            mirrorHappinessToDopamine(s);
            String effectTimer = switch (kind) {
                case 0 -> "sparkEffectSeconds";
                case 1 -> "waveEffectSeconds";
                default -> "blackEffectSeconds";
            };
            s.putInt(effectTimer, Math.min(HAPPINESS_BAR_MAX_SECONDS,
                Math.max(0, s.getInt(effectTimer)) + boostedSeconds));
            s.putBoolean(DfKeys.HAPPINESS_BAR_CONVERTED, false);
            applyHappinessEffects(p, s);
            if (!p.getAbilities().instabuild) stack.shrink(1);
            String effectName = switch (kind) {
                case 0 -> "скорость и прыгучесть";
                case 1 -> "спешка и ночное зрение";
                default -> "сила и сопротивление";
            };
            message(p, "Счастье: " + happiness + " из " + HAPPINESS_BAR_MAX_SECONDS + " секунд. Эффект наркоты — " +
                effectName + " на " + boostedSeconds + " с; он не прерывается при переключении шкалы.");
            PhoneNetwork.sync(p);
            return InteractionResultHolder.consume(stack);
        }
    }

    public static final class Shawarma extends Item {
        public Shawarma() {
            super(new Item.Properties().food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.8f).alwaysEdible().build()));
        }
        @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context,
                                              List<Component> tooltip, TooltipFlag flag) {
            super.appendHoverText(stack, context, tooltip, flag);
            tooltip.add(Component.translatable("item.dfcraft.shawarma.tooltip"));
        }
    }

    public static final class Banana extends Item {
        public Banana() {
            super(new Item.Properties().food(new FoodProperties.Builder()
                .nutrition(20).saturationModifier(1.0f).alwaysEdible().build()));
        }
        @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context,
                                              List<Component> tooltip, TooltipFlag flag) {
            super.appendHoverText(stack, context, tooltip, flag);
            tooltip.add(Component.translatable("item.dfcraft.banana.tooltip").withStyle(ChatFormatting.GREEN));
        }
    }

    public static final class NazarPod extends Item {
        public NazarPod(Properties properties) { super(properties); }
        @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            super.appendHoverText(stack, context, tooltip, flag);
            tooltip.add(Component.translatable("item.dfcraft.nazar_pod.tooltip"));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
            if (AbandonedWorld.inside(p)) {
                message(p, "Подик здесь не действует.");
                return InteractionResultHolder.fail(stack);
            }
            CompoundTag s = state(p);
            PodikReward reward = applyPodikReward(s, "nazar_pod", NAZAR_POD_DOPAMINE_BASE, NAZAR_POD_ADDICTION_BASE);
            int seconds = Math.min(180, Math.max(0, s.getInt(DfKeys.NAZAR_POD_SECONDS)) + 30);
            s.putInt(DfKeys.NAZAR_POD_SECONDS, seconds);
            applyNazarPodEffects(p, s);
            boolean burnedOut = false;
            if (!p.getAbilities().instabuild) {
                stack.hurtAndBreak(1, p, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                burnedOut = stack.isEmpty();
            }
            smokePod(p);
            if (burnedOut) podBurnedNotice(p);
            String notice = "Затяжка Подика Назара: скорость I и прыгучесть I ещё " + seconds + " с. " + podikRewardText(reward);
            podikNotice(p, notice);
            PhoneNetwork.sync(p);
            return InteractionResultHolder.consume(stack);
        }
    }

    public static final class DanilaPod extends Item {
        public DanilaPod(Properties properties) { super(properties); }
        @Override public boolean onEntityItemUpdate(ItemStack stack, net.minecraft.world.entity.item.ItemEntity entity) {
            if (entity.level().isClientSide()) return false;
            long expiresAt = danilaPodData(stack).getLong(DANILA_POD_EXPIRY_TAG);
            if (expiresAt > 0 && expiresAt > entity.level().getGameTime()) return false;
            entity.discard();
            return true;
        }
        @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
            super.inventoryTick(stack, level, entity, slotId, isSelected);
            if (level.isClientSide() || !(entity instanceof ServerPlayer player)) return;
            CompoundTag data = danilaPodData(stack);
            CompoundTag s = state(player);
            long itemExpiry = data.getLong(DANILA_POD_EXPIRY_TAG);
            long issuedExpiry = s.getLong(DANILA_POD_EXPIRY_STATE);
            boolean ownedIssue = data.hasUUID(DANILA_POD_OWNER_TAG) &&
                player.getUUID().equals(data.getUUID(DANILA_POD_OWNER_TAG)) &&
                data.hasUUID(DANILA_POD_TOKEN_TAG) && s.hasUUID(DANILA_POD_TOKEN_STATE) &&
                data.getUUID(DANILA_POD_TOKEN_TAG).equals(s.getUUID(DANILA_POD_TOKEN_STATE));
            if (!ownedIssue || issuedExpiry <= player.level().getGameTime()) {
                stack.shrink(stack.getCount());
                player.getInventory().setChanged();
            } else if (itemExpiry != issuedExpiry) {
                // Player persistent state is the source of truth. Repair a mismatched
                // item-side expiry rather than silently deleting the only valid copy.
                CustomData.update(DataComponents.CUSTOM_DATA, stack,
                    tag -> tag.putLong(DANILA_POD_EXPIRY_TAG, issuedExpiry));
                player.getInventory().setChanged();
            }
        }
        @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            super.appendHoverText(stack, context, tooltip, flag);
            tooltip.add(Component.translatable("item.dfcraft.danila_pod.tooltip"));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
            CompoundTag s = state(p);
            if (AbandonedWorld.inside(p)) {
                message(p, "Подик здесь не действует.");
                return InteractionResultHolder.fail(stack);
            }
            if (expireDanilaPod(p, s, true)) return InteractionResultHolder.fail(stack);
            CompoundTag data = danilaPodData(stack);
            long now = p.level().getGameTime();
            boolean current = data.hasUUID(DANILA_POD_OWNER_TAG) && p.getUUID().equals(data.getUUID(DANILA_POD_OWNER_TAG)) &&
                data.hasUUID(DANILA_POD_TOKEN_TAG) && s.hasUUID(DANILA_POD_TOKEN_STATE) &&
                data.getUUID(DANILA_POD_TOKEN_TAG).equals(s.getUUID(DANILA_POD_TOKEN_STATE)) &&
                data.getLong(DANILA_POD_EXPIRY_TAG) == s.getLong(DANILA_POD_EXPIRY_STATE) &&
                data.getLong(DANILA_POD_EXPIRY_TAG) > now;
            if (!current) {
                message(p, "Этот Подик Данила просрочен или выдан другому игроку. Запросите новый у Данила (ПКМ с Водкой «Хаски»).");
                return InteractionResultHolder.fail(stack);
            }
            if (s.getBoolean(DfKeys.DANILA_POD_SMOKED)) {
                message(p, "Этот Подик Данила уже раскурен; его срок всё равно истечёт через 3 игровых дня после выдачи.");
                return InteractionResultHolder.fail(stack);
            }
            PodikReward reward = applyPodikReward(s, "danila_pod", DANILA_POD_DOPAMINE_BASE, DANILA_POD_ADDICTION_BASE);
            s.putBoolean(DfKeys.DANILA_POD_SMOKED, true);
            applyDanilaPodEffects(p, s);
            smokePod(p, true);
            long remainingTicks = s.getLong(DANILA_POD_EXPIRY_STATE) - now;
            podikNotice(p, Component.translatable("dfcraft.podik.danila_notice",
                TimeText.describe(remainingTicks), podikRewardText(reward)));
            PhoneNetwork.sync(p);
            return InteractionResultHolder.consume(stack);
        }
    }

    public static final class Phone extends Item {
        public Phone(Properties properties) { super(properties); }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (level.isClientSide()) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> PhoneScreen::open);
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
        }
    }
}
