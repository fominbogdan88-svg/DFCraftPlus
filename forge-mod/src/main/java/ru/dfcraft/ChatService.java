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
import static ru.dfcraft.PodikService.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static ru.dfcraft.DFcraft.*;

/// Чаты телефона: Дабл Воперр, Момо такси и переписка с OCTOPUS (F23, шаг 2).
/// Тексты и ограничения перенесены без изменений; состояние живёт в DFcraft.
final class ChatService {
    private ChatService() { }

    static void doubleWhopperLine(CompoundTag state, String line) {
        String history = state.getString(DfKeys.DOUBLE_WHOPPER_CHAT) + line + "\n";
        while (history.length() > 1800 && history.indexOf('\n') >= 0)
            history = history.substring(history.indexOf('\n') + 1);
        state.putString(DfKeys.DOUBLE_WHOPPER_CHAT, history);
    }

    static void taxiReply(ServerPlayer player, String text) {
        CompoundTag s = state(player);
        doubleWhopperLine(s, "Момо такси: " + text);
        message(player, text);
        NpcDialogGate.say(player, "momo",
            Component.translatable("dfcraft.auto.momo_taksi_s", text).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        PhoneNetwork.sync(player);
    }

    /** The group replaces submitted text; repeated attempts during cooldown trigger a temporary group mute. */
    static int doubleWhopperChat(ServerPlayer sender, String text) {
        if (AbandonedWorld.inside(sender) || NazarArena.inside(sender)) {
            message(sender, "Telegram здесь недоступен."); return 0;
        }
        if (!hasPhone(sender)) { message(sender, "Для чата нужен телефон."); return 0; }
        String submitted = text == null ? "" : text.strip().replace('\n', ' ').replace('\r', ' ');
        if (submitted.isEmpty() || submitted.length() > 160) {
            message(sender, "Сообщение должно содержать от 1 до 160 символов."); return 0;
        }
        CompoundTag state = state(sender);
        long now = System.currentTimeMillis();
        long muteUntil = state.getLong(DfKeys.DOUBLE_WHOPPER_MUTE_UNTIL_MS);
        if (muteUntil > now) {
            long remainingMinutes = Math.max(1L, (muteUntil - now + 59_999L) / 60_000L);
            message(sender, "Мьют: ещё " + remainingMinutes + " мин.");
            return 0;
        }
        if (muteUntil != 0) state.remove(DfKeys.DOUBLE_WHOPPER_MUTE_UNTIL_MS);
        if (state.getInt(DfKeys.DOUBLE_WHOPPER_COOLDOWN) > 0) {
            long[] storedAttempts = state.getLongArray(DfKeys.DOUBLE_WHOPPER_SPAM_TIMES_MS);
            java.util.List<Long> recent = new java.util.ArrayList<>(DOUBLE_WHOPPER_SPAM_LIMIT);
            int first = Math.max(0, storedAttempts.length - DOUBLE_WHOPPER_SPAM_LIMIT);
            for (int i = first; i < storedAttempts.length; i++) {
                long timestamp = storedAttempts[i];
                if (timestamp <= now && now - timestamp < DOUBLE_WHOPPER_SPAM_WINDOW_MS) recent.add(timestamp);
            }
            recent.add(now);
            if (recent.size() >= DOUBLE_WHOPPER_SPAM_LIMIT) {
                state.putLongArray("doubleWhopperSpamTimesMs", new long[0]);
                state.putLong(DfKeys.DOUBLE_WHOPPER_MUTE_UNTIL_MS, now + DOUBLE_WHOPPER_MUTE_MS);
                String notice = "Мьют: 10 мин. · спам 8/8";
                message(sender, notice);
                sender.sendSystemMessage(Component.translatable("dfcraft.chat.muted")
                    .withStyle(ChatFormatting.RED));
            } else {
                long[] attempts = new long[recent.size()];
                for (int i = 0; i < recent.size(); i++) attempts[i] = recent.get(i);
                state.putLongArray("doubleWhopperSpamTimesMs", attempts);
                message(sender, "Подождите. Спам: " + recent.size() + "/" + DOUBLE_WHOPPER_SPAM_LIMIT);
            }
            return 0;
        }
        if (MomoTaxiService.handleTelegram(sender, submitted)) return 1;
        state.putInt(DfKeys.DOUBLE_WHOPPER_COOLDOWN, 3);
        String[] replacements = {"ебать карину", "дрочить писюн"};
        String replacement = replacements[sender.getRandom().nextInt(replacements.length)];
        String line = sender.getGameProfile().getName() + ": " + replacement;
        for (ServerPlayer recipient : sender.getServer().getPlayerList().getPlayers()) {
            if (!hasPhone(recipient)) continue;
            doubleWhopperLine(state(recipient), line);
            PhoneNetwork.sync(recipient);
        }
        int gained = state.getBoolean(DfKeys.FREEDOM) ? 0 : addToleratedDopamine(state, "double_whopper", 5);
        message(sender, "Сообщение заменено на «" + replacement + "». Дофамин +" + gained + ".");
        return 1;
    }

    static void octopusLine(CompoundTag s, String line) {
        String history = s.getString(DfKeys.OCTOPUS_CHAT) + line + "\n";
        while (history.length() > 1800 && history.indexOf('\n') >= 0)
            history = history.substring(history.indexOf('\n') + 1);
        s.putString(DfKeys.OCTOPUS_CHAT, history);
    }

    /** Deliver story messages privately and retain them in the phone conversation. */
    static void storyOctopus(ServerPlayer p, String text) {
        octopusLine(state(p), "OCTOPUS: " + text);
        // Сюжетные сообщения OCTOPUS доставляются всегда (quest = true), но проходят через тот же шлюз.
        NpcDialogGate.say(p, "octopus", Component.literal("OCTOPUS: ").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
            .append(Component.literal(text).withStyle(ChatFormatting.RESET)), true);
        p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, .25f, 1.4f);
    }

    /** A private scripted conversation; not a player-to-player broadcast or a command. */
    static int octopusChat(ServerPlayer p, String text) {
        if (AbandonedWorld.inside(p) || NazarArena.inside(p) || !hasPhone(p)) {
            message(p, "Телефон сейчас недоступен."); return 0;
        }
        text = text.strip().replace('\n', ' ').replace('\r', ' ');
        if (text.isEmpty() || text.length() > 160) return 0;
        CompoundTag s = state(p);
        if (s.getInt(DfKeys.OCTOPUS_CHAT_COOLDOWN) > 0) {
            message(p, "Подождите перед следующим сообщением."); return 0;
        }
        s.putInt(DfKeys.OCTOPUS_CHAT_COOLDOWN, 3);
        octopusLine(s, "Вы: " + text);
        String lower = text.toLowerCase(java.util.Locale.ROOT);
        String reply = lower.contains("наркот") || lower.contains("куп") || lower.contains("цен")
            ? "OCTOPUS: Загляните в магазин: оплата только криптой (DFC). Осторожно, восстановление замедлится."
            : lower.contains("заряд") || lower.contains("дофамин")
                ? "OCTOPUS: В телефоне доступен только магазин наркоты."
                : "OCTOPUS: Мы вас слышим. В магазине есть несколько видов наркоты.";
        octopusLine(s, reply);
        return 1;
    }
}
