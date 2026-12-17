package ru.dfcraft;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.particles.DustParticleOptions;
import org.joml.Vector3f;
import java.util.EnumMap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import ru.dfcraft.client.PhoneScreen;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static ru.dfcraft.DFcraft.*;

/// Подики (Назара и Данила): раздача, срок годности, курение, дым и тексты награды.
/// Вынесено из DFcraft (F23, шаг 2); состояние по-прежнему живёт в DFcraft.
final class PodikService {
    private PodikService() { }

    record PodikReward(int dopamine, int addiction, int addictionTotal, boolean scalesActive) { }

    /** Apply half-speed dopamine (2.5x base) and 5/3 addiction growth, with separate tolerance per podik. */
    static PodikReward applyPodikReward(CompoundTag s, String source, int dopamineBase, int addictionBase) {
        if (s.getBoolean(DfKeys.FREEDOM))
            return new PodikReward(0, 0, Math.clamp(s.getInt(DfKeys.ADDICTION), 0, 100), false);
        int dopamineGained = addToleratedDopamine(s, source, dopamineBase);
        int addictionBefore = Math.clamp(s.getInt(DfKeys.ADDICTION), 0, 100);
        addAddiction(s, addictionBase);
        int addictionNow = Math.clamp(s.getInt(DfKeys.ADDICTION), 0, 100);
        int addictionGained = Math.max(0, addictionNow - addictionBefore);
        s.putInt(DfKeys.SUGAR_RECOVERY, PODIK_RECOVERY_PENALTY_SECONDS);
        return new PodikReward(dopamineGained, addictionGained, addictionNow, true);
    }

    static String podikRewardText(PodikReward reward) {
        if (!reward.scalesActive()) return "После «Свободы?» шкалы не меняются.";
        return "Дофамин +" + reward.dopamine() + "; зависимость +" + reward.addiction() + " п.п. (итого " +
            reward.addictionTotal() + "%). Восстановление замедлено вдвое на 5 минут игрового времени.";
    }

    static void podikNotice(ServerPlayer player, String text) {
        podikNotice(player, Component.literal(text));
    }

    static void podikNotice(ServerPlayer player, Component text) {
        player.displayClientMessage(text, false);
        player.sendSystemMessage(text.copy().withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    /** Nazar's pod ran out: Karina-style chat nudge with a button that "messages" Danil. */
    static void podBurnedNotice(ServerPlayer player) {
        player.sendSystemMessage(Component.translatable("dfcraft.podik.burnt")
            .append(Component.translatable("dfcraft.danila.write").withStyle(style -> style
                .withColor(net.minecraft.ChatFormatting.LIGHT_PURPLE)
                .withClickEvent(new net.minecraft.network.chat.ClickEvent(
                    net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND, "/podik danila")))));
    }

    static final String DANILA_POD_TOKEN_TAG = "dfcraftDanilaToken";
    static final String DANILA_POD_OWNER_TAG = "dfcraftDanilaOwner";
    private static final int DANILA_POD_DURATION_TICKS = 3 * 24000; // 3 in-game days
    static final String DANILA_POD_EXPIRY_TAG = "dfcraftDanilaExpiryTick";
    static final String DANILA_POD_TOKEN_STATE = "danilaPodToken";
    static final String DANILA_POD_EXPIRY_STATE = "danilaPodExpiresAtTick";

    static CompoundTag danilaPodData(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? new CompoundTag() : data.copyTag();
    }

    private static boolean matchesDanilaPod(ItemStack stack, UUID token) {
        if (!stack.is(DANILA_POD.get())) return false;
        if (token == null) return true;
        CompoundTag data = danilaPodData(stack);
        return data.hasUUID(DANILA_POD_TOKEN_TAG) && token.equals(data.getUUID(DANILA_POD_TOKEN_TAG));
    }

    private static void removeDanilaPodStacks(ServerPlayer player, UUID token) {
        boolean changed = false;
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            if (!matchesDanilaPod(player.getInventory().items.get(slot), token)) continue;
            player.getInventory().items.set(slot, ItemStack.EMPTY);
            changed = true;
        }
        if (matchesDanilaPod(player.getOffhandItem(), token)) {
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            changed = true;
        }
        if (matchesDanilaPod(player.containerMenu.getCarried(), token)) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
            changed = true;
        }
        if (changed) {
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        }
    }

    static boolean expireDanilaPod(ServerPlayer player, CompoundTag s, boolean notify) {
        long expiresAt = s.getLong(DANILA_POD_EXPIRY_STATE);
        if (expiresAt <= 0 || player.level().getGameTime() < expiresAt) return false;
        UUID token = s.hasUUID(DANILA_POD_TOKEN_STATE) ? s.getUUID(DANILA_POD_TOKEN_STATE) : null;
        removeDanilaPodStacks(player, token);
        s.remove(DANILA_POD_TOKEN_STATE);
        s.remove(DANILA_POD_EXPIRY_STATE);
        s.putBoolean(DfKeys.DANILA_POD_SMOKED, false);
        clearOwnedEffects(danilaPodEffects, player);
        if (notify) message(player, "Срок кремового «Подика Данила» истёк; предмет убран.");
        return true;
    }

    static int requestDanilaPod(ServerPlayer player) {
        CompoundTag s = state(player);
        long now = player.level().getGameTime();
        expireDanilaPod(player, s, false);
        if (s.getLong(DANILA_POD_EXPIRY_STATE) > now) {
            String remaining = DanilaService.hasActiveDanilaPod(player)
                ? DanilaService.danilaRemainingText(player) : "3 игр. дн.";
            message(player, "Ваш подик ещё держится (осталось " + remaining + ") — не тратьте лишнюю чекушку!");
            return 0;
        }
        if (!DanilaService.tryRegisterBrew(player)) return 0;

        // A stale or duplicated stack cannot become valid when another one is issued.
        removeDanilaPodStacks(player, null);
        UUID token = UUID.randomUUID();
        long expiresAt = now + DANILA_POD_DURATION_TICKS;
        ItemStack pod = new ItemStack(DANILA_POD.get());
        CustomData.update(DataComponents.CUSTOM_DATA, pod, data -> {
            data.putUUID(DANILA_POD_OWNER_TAG, player.getUUID());
            data.putUUID(DANILA_POD_TOKEN_TAG, token);
            data.putLong(DANILA_POD_EXPIRY_TAG, expiresAt);
        });
        if (!player.getInventory().add(pod)) {
            DanilaService.refundBrew(player);
            message(player, "Освободите место в инвентаре, чтобы получить Подик Данила.");
            return 0;
        }
        s.putUUID(DANILA_POD_TOKEN_STATE, token);
        s.putLong(DANILA_POD_EXPIRY_STATE, expiresAt);
        s.putBoolean(DfKeys.DANILA_POD_SMOKED, false);
        message(player, "Вы получили кремовый «Подик Данила». Срок — 3 игровых дня. Одно курение: до +40 дофамина и примерно +13,33 п.п. зависимости, сопротивление I и ночное зрение до конца срока; восстановление замедлится вдвое на 5 минут.");
        return 1;
    }

    static void smokePod(ServerPlayer player) {
        smokePod(player, false);
    }

    static void smokePod(ServerPlayer player, boolean danilaFlavor) {
        var level = (ServerLevel) player.level();
        CompoundTag s = state(player);
        s.putInt(DfKeys.VAPE_EXHALE_TICKS, 16);
        s.putBoolean(DfKeys.VAPE_EXHALE_DANILA, danilaFlavor);
        emitVaporBillow(level, player, danilaFlavor);
        Vec3 look = player.getLookAngle();
        Vec3 mouth = player.getEyePosition().add(look.scale(0.38)).subtract(0, 0.14, 0);
        level.sendParticles(ParticleTypes.CLOUD, mouth.x, mouth.y, mouth.z, 18, 0.22, 0.18, 0.22, 0.035);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, mouth.x, mouth.y, mouth.z, 10, 0.18, 0.14, 0.18, 0.02);
        player.playNotifySound(SoundEvents.CANDLE_EXTINGUISH, SoundSource.PLAYERS, 0.35f, 1.45f);
        player.playNotifySound(SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.12f, 1.8f);
    }

    static void emitVaporBillow(ServerLevel level, ServerPlayer player, boolean danilaFlavor) {
        Vec3 look = player.getLookAngle();
        Vec3 origin = player.getEyePosition().add(look.scale(0.45)).subtract(0, 0.12, 0);
        level.sendParticles(ParticleTypes.WHITE_SMOKE, origin.x, origin.y, origin.z, 6, 0.16, 0.12, 0.16, 0.025);
        level.sendParticles(ParticleTypes.CLOUD, origin.x + look.x * 0.2, origin.y + look.y * 0.2, origin.z + look.z * 0.2,
            4, 0.18, 0.14, 0.18, 0.02);
        level.sendParticles(danilaFlavor ? DANILA_VAPE_DUST : NAZAR_VAPE_DUST,
            origin.x, origin.y, origin.z, 4, 0.16, 0.12, 0.16, 0.02);
    }
}
