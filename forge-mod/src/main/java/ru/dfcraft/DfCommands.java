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
import static ru.dfcraft.ChatService.*;
import static ru.dfcraft.PodikService.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static ru.dfcraft.ChatService.doubleWhopperChat;
import static ru.dfcraft.DFcraft.*;

/// Команды /dfcraft, /octochat, /podik и /sandevistan (F23, шаг 2).
/// DFcraft оставляет у себя @SubscribeEvent-обёртку и зовёт DfCommands.register.
final class DfCommands {
    private DfCommands() { }

    private static int finishCommand(ServerPlayer p, int result) {
        String feedback = state(p).getString(DfKeys.PHONE_STATUS);
        if (!feedback.isBlank()) p.sendSystemMessage(Component.literal(feedback));
        else if (result == 0)
            p.sendSystemMessage(Component.translatable("dfcraft.action.failed")
                .withStyle(ChatFormatting.RED));
        PhoneNetwork.sync(p);
        return result;
    }

    private static int commandAction(ServerPlayer p, String action) {
        try {
            return commandActionUnsafe(p, action);
        } catch (RuntimeException ex) {
            // Команда не должна молча падать: сообщаем игроку и пишем стек в latest.log.
            com.mojang.logging.LogUtils.getLogger().error("DFcraft command /dfcraft {} failed", action, ex);
            p.sendSystemMessage(Component.literal("Ошибка команды /dfcraft " + action + ": " + ex)
                .withStyle(ChatFormatting.RED));
            return 0;
        }
    }

    private static int commandActionUnsafe(ServerPlayer p, String action) {
        state(p).putString(DfKeys.PHONE_STATUS, "");
        if (action.equals("lipstick_start") || action.equals("lipstick_resume") ||
            action.equals("lipstick_heartbeat")) {
            message(p, "Сигнал LIPSTICK доступен только проигрывателю после подтверждения аудио.");
            return finishCommand(p, 0);
        }
        return finishCommand(p, PhoneNetwork.dispatch(p, action, ""));
    }

    private static int commandDoubleWhopperChat(ServerPlayer p, String text) {
        state(p).putString(DfKeys.PHONE_STATUS, "");
        return finishCommand(p, doubleWhopperChat(p, text));
    }

    private static int commandOctopusChat(ServerPlayer p, String text) {
        state(p).putString(DfKeys.PHONE_STATUS, "");
        return finishCommand(p, octopusChat(p, text));
    }

    private static int commandDanilaPod(ServerPlayer p) {
        state(p).putString(DfKeys.PHONE_STATUS, "");
        return finishCommand(p, DanilaService.call(p));
    }

    static void register(RegisterCommandsEvent event) {

        event.getDispatcher().register(Commands.literal("dfcraft")
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    p.sendSystemMessage(Component.translatable("dfcraft.load.hint"));
                    return 1;
                })
                .then(Commands.literal("help").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    p.sendSystemMessage(Component.translatable("dfcraft.help.commands"));
                    return 1;
                }))
                .then(Commands.literal("status").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    CompoundTag s = state(p);
                    String report = "Дофамин " + s.getInt(DfKeys.DOPAMINE) + "%.";
                    if (s.getBoolean(DfKeys.ADDICTION_BAR_UNLOCKED)) report += " Зависимость " + s.getInt(DfKeys.ADDICTION) + "%.";
                    else report += " Шкала зависимости пока скрыта.";
                    p.sendSystemMessage(Component.literal(report));
                    return 1;
                }))
                .then(Commands.literal("call")
                        .then(Commands.literal("danila").executes(c -> commandAction(c.getSource().getPlayerOrException(), "tg_call_danila")))
                        .then(Commands.literal("karina").executes(c -> commandAction(c.getSource().getPlayerOrException(), "tg_call_karina"))))
                .then(Commands.argument("action", StringArgumentType.word())
                        .suggests((ctx, builder) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                            PhoneNetwork.knownActions(), builder))
                        .executes(c -> commandAction(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "action")))));
        // Короткий алиас: /df help, /df status, /df call danila ...
        event.getDispatcher().register(Commands.literal("df")
                .redirect(event.getDispatcher().getRoot().getChild("dfcraft")));
        event.getDispatcher().register(Commands.literal("octochat")
                .then(Commands.argument("message", StringArgumentType.greedyString())
                    .executes(c -> commandOctopusChat(c.getSource().getPlayerOrException(),
                        StringArgumentType.getString(c, "message")))));
        event.getDispatcher().register(Commands.literal("wopper")
                .then(Commands.argument("message", StringArgumentType.greedyString())
                    .executes(c -> commandDoubleWhopperChat(c.getSource().getPlayerOrException(),
                        StringArgumentType.getString(c, "message")))));
        event.getDispatcher().register(Commands.literal("podik")
            .executes(c -> {
                DanilaService.sendContactCard(c.getSource().getPlayerOrException());
                return 1;
            })
            .then(Commands.literal("danila").executes(c -> commandDanilaPod(c.getSource().getPlayerOrException()))));
        event.getDispatcher().register(Commands.literal("sandevistan")
            .executes(c -> SandevistanService.toggle(c.getSource().getPlayerOrException())));
    }
}
