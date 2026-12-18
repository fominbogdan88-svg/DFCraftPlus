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
import static ru.dfcraft.ChatService.*;
import static ru.dfcraft.PodikService.*;

/// Тик игрока, вынесенный из DFcraft (F23, шаг 2). Всё состояние и помощники остаются
/// в DFcraft; статический импорт нужен, чтобы перенос не потребовал правки ~60 обращений.
final class PlayerTickService {
    private PlayerTickService() { }

    static void tick(TickEvent.PlayerTickEvent.Post event) {
        if (!(event.player instanceof ServerPlayer p)) return;
        CompoundTag s = state(p);
        PhoneUpgrader.tickWheel(p);
        if (tickProteinOverload(p, s)) return;
        tickTemporaryShawarmaShield(p, s);
        emitShawarmaParticles(p);
        // Fat mode replaced the old uniform low-potassium scale with a separate belly; drop it once from old saves.
        if (!s.getBoolean(DfKeys.POTASSIUM_SCALE_CLEARED)) {
            s.putBoolean(DfKeys.POTASSIUM_SCALE_CLEARED, true);
            var legacyScale = p.getAttribute(Attributes.SCALE);
            if (legacyScale != null && legacyScale.getModifier(LOW_POTASSIUM_SCALE_MODIFIER) != null) {
                legacyScale.removeModifier(LOW_POTASSIUM_SCALE_MODIFIER);
            }
        }
        applyPotassiumWidth(p, s);
        ProteinSystem.tick(p, s);
        expireDanilaPod(p, s, true);
        int vodkaTrip = s.getInt(DfKeys.VODKA_TRIP_TICKS);
        if (vodkaTrip > 0) s.putInt(DfKeys.VODKA_TRIP_TICKS, vodkaTrip - 1);
        int ffCrash = s.getInt(DfKeys.FAST_FOOD_CRASH_TICKS);
        if (ffCrash > 0) {
            ffCrash--;
            s.putInt(DfKeys.FAST_FOOD_CRASH_TICKS, ffCrash);
            if (ffCrash == 0 && !s.getBoolean(DfKeys.FREEDOM)) {
                s.putInt(DfKeys.DOPAMINE, Math.max(0, s.getInt(DfKeys.DOPAMINE) - 6));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 160, 0, true, false, true));
                p.addEffect(new MobEffectInstance(MobEffects.HUNGER, 160, 0, true, false, true));
                p.displayClientMessage(Component.translatable("dfcraft.fastfood.crash").withStyle(ChatFormatting.YELLOW), true);
            }
        }
        applyHappinessEffects(p, s);
        applyNazarPodEffects(p, s);
        applyDanilaPodEffects(p, s);
        if (!AbandonedWorld.inside(p)) trackWalking(p, s);
        else walking.remove(p.getUUID());
        int happiness = Math.clamp(s.getInt(DfKeys.SUGAR_VISION_SECONDS), 0, HAPPINESS_BAR_MAX_SECONDS);
        boolean showHappinessBar = happiness > 0;
        if (showHappinessBar) mirrorHappinessToDopamine(s);
        else s.putBoolean(DfKeys.HAPPINESS_BAR_CONVERTED, false);
        ServerBossEvent bar = bars.get(p.getUUID());
        // Freedom removes all phone scales; temporary sugar bars are disabled after the ending.
        if (bar == null && !s.getBoolean(DfKeys.FREEDOM)) {
            bar = new ServerBossEvent(Component.translatable("dfcraft.hud.dopamine"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
            bar.addPlayer(p);
            bars.put(p.getUUID(), bar);
        }
        if (bar != null && s.getBoolean(DfKeys.FREEDOM)) {
            bar.removeAllPlayers();
            bars.remove(p.getUUID());
        } else if (bar != null) {
            if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
            bar.setName(showHappinessBar ? Component.translatable("dfcraft.auto.bar_happiness") : Component.translatable("dfcraft.auto.bar_dopamine"));
            bar.setColor(showHappinessBar ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.PURPLE);
            bar.setProgress(showHappinessBar
                ? happiness / (float)HAPPINESS_BAR_MAX_SECONDS
                : Math.clamp(s.getInt(DfKeys.DOPAMINE) / 100f, 0f, 1f));
        }
        updateAddictionBar(p, s);
        int vapeExhale = s.getInt(DfKeys.VAPE_EXHALE_TICKS);
        if (vapeExhale > 0) {
            s.putInt(DfKeys.VAPE_EXHALE_TICKS, vapeExhale - 1);
            if ((vapeExhale & 1) == 0 && p.level() instanceof ServerLevel srv) {
                emitVaporBillow(srv, p, s.getBoolean(DfKeys.VAPE_EXHALE_DANILA));
            }
        }
        int ticks = s.getInt(DfKeys.TICKS) + 1;
        s.putInt(DfKeys.TICKS, ticks);
        if (s.getBoolean(DfKeys.SPOTIFY_ACTIVE) && !s.getBoolean(DfKeys.SPOTIFY_PAUSED) && s.getInt(DfKeys.LIPSTICK_LEASE) > 0 && !AbandonedWorld.inside(p) && !NazarArena.inside(p)) {
            // Refresh continuously while playing; the short remaining duration expires on pause.
            maintainEffect(lipstickEffects, p, MobEffects.MOVEMENT_SPEED, 6, 1);
            maintainEffect(lipstickEffects, p, MobEffects.DAMAGE_BOOST, 6, 0);
            maintainEffect(lipstickEffects, p, MobEffects.DAMAGE_RESISTANCE, 6, 0);
            if (p.tickCount % 30 == 0 && p.onGround() && !p.isShiftKeyDown() && !p.isPassenger() && !p.isInWater() && !p.isInLava() && !p.getAbilities().flying && p.level().isEmptyBlock(p.blockPosition().above(2))) {
                var motion = p.getDeltaMovement();
                p.setDeltaMovement(motion.x, 0.42, motion.z);
                p.hurtMarked = true;
            }
            if (p.tickCount % 60 == 0) lipstickFireworks(p);
        }
        if (!s.getBoolean(DfKeys.FREEDOM) && !showHappinessBar && !p.isCreative() && !p.isSpectator()
            && !hasPhone(p) && !DigitalDetoxSafeBlock.isLocked(s)) {
            // Twenty server ticks per second: lose one point every two ticks (0.1 s)
            // while the phone is absent, unless safely locked in the Digital Detox Safe.
            if (ticks % Math.max(1, ServerConfig.noPhoneDrainTicks()) == 0) s.putInt(DfKeys.DOPAMINE, Math.max(0, s.getInt(DfKeys.DOPAMINE) - 1));
        }
        if (ticks % 20 != 0) return;
        PhoneBatteryService.tickSecond(p, s);
        PhoneAppsService.tickSecond(p, s);
        DigitalDetoxSafeBlock.tickSecond(p, s);
        if (s.getInt(DfKeys.HEALTHY_CALM_SECONDS) > 0) s.putInt(DfKeys.HEALTHY_CALM_SECONDS, s.getInt(DfKeys.HEALTHY_CALM_SECONDS) - 1);
        applyDopamineEffects(p, s.getInt(DfKeys.DOPAMINE));
        for (String timer : SECOND_TIMERS)
            if (s.getInt(timer) > 0) s.putInt(timer, s.getInt(timer) - 1);
        if (!s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.DI_BARGAIN) && !AbandonedWorld.inside(p) &&
            !NazarArena.inside(p) && hasPhone(p) && s.getInt(DfKeys.ADDICTION) >= 25 && !s.getBoolean(DfKeys.STORY_ADDICTION_NOTICE)) {
            s.putBoolean(DfKeys.STORY_ADDICTION_NOTICE, true);
            storyOctopus(p, "Обычные впечатления начинают надоедать? Мы всегда рядом, когда захочется чего-то нового.");
        }
        if (s.getBoolean(DfKeys.DI_BARGAIN) && !AbandonedWorld.inside(p) && !NazarArena.inside(p)) {
            int timer = s.getInt(DfKeys.OCTOPUS_MESSAGE_TIMER);
            if (timer <= 0 && hasPhone(p)) {
                String[] messages = {
                    "Мы знаем, что мир поблек. В нашем магазине есть то, что вернёт ему краски.",
                    "Наш особый состав уже ждёт вас. Закажите его в переписке с нами.",
                    "Немного цвета никогда не помешает. Загляните в наш магазин."
                };
                String text = messages[Math.floorMod(s.getInt(DfKeys.OCTOPUS_MESSAGE_INDEX), messages.length)];
                s.putInt(DfKeys.OCTOPUS_MESSAGE_INDEX, s.getInt(DfKeys.OCTOPUS_MESSAGE_INDEX) + 1);
                storyOctopus(p, text);
                s.putInt(DfKeys.OCTOPUS_MESSAGE_TIMER, 300);
            } else if (timer > 0) s.putInt(DfKeys.OCTOPUS_MESSAGE_TIMER, timer - 1);
        }
        if (s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.STORY_EPILOGUE_DONE) && !AbandonedWorld.inside(p) && !NazarArena.inside(p)) {
            int elapsed = s.getInt(DfKeys.STORY_EPILOGUE_SECONDS) + 1;
            s.putInt(DfKeys.STORY_EPILOGUE_SECONDS, elapsed);
            if (elapsed >= 60) {
                s.putBoolean(DfKeys.STORY_EPILOGUE_DONE, true);
                p.sendSystemMessage(Component.translatable("dfcraft.freedom.epilogue"));
                p.sendSystemMessage(Component.translatable("dfcraft.freedom.title"));
                p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.AMBIENT, .3f, 1.2f);
            }
        }
        if (s.getInt(DfKeys.SUGAR_VISION_SECONDS) > 0) s.putInt(DfKeys.SUGAR_VISION_SECONDS, s.getInt(DfKeys.SUGAR_VISION_SECONDS) - 1);
        deliverOrder(p, s);
        advanceSession(p, s);
        // Player-local online clock: rewards expire individually after a sliding 60-second window.
        s.putLong(DfKeys.NATURAL_CLOCK, s.getLong(DfKeys.NATURAL_CLOCK) + 1);
        int seconds = s.getInt(DfKeys.SECONDS) + 1;
        if (seconds >= 30) seconds = 0;
        s.putInt(DfKeys.SECONDS, seconds);
        if (AbandonedWorld.inside(p)) { PhoneNetwork.sync(p); return; }
        boolean spotifyPlaying = s.getBoolean(DfKeys.SPOTIFY_ACTIVE) &&
            !s.getBoolean(DfKeys.SPOTIFY_PAUSED) && s.getInt(DfKeys.SPOTIFY_LEASE) > 0 && !NazarArena.inside(p);
        boolean phonePresent = hasPhone(p);
        if (s.getBoolean(DfKeys.FREEDOM)) {
            if (!showHappinessBar) s.putInt(DfKeys.DOPAMINE, 60);
        } else if (showHappinessBar) {
            // Happiness temporarily replaces dopamine one-for-one, so normal decay is paused.
            s.putInt(DfKeys.DOPAMINE_DRAIN_SECONDS, 0);
        } else if (!phonePresent) {
            // The rapid tick-based drain above replaces the normal phone-present decay.
            s.putInt(DfKeys.DOPAMINE_DRAIN_SECONDS, 0);
        } else if (!spotifyPlaying && !DigitalDetoxSafeBlock.isLocked(s)) {
            // With the phone present, decay remains scaled by addiction and ServerConfig, slowed by healthy food.
            int addiction = Math.clamp(s.getInt(DfKeys.ADDICTION), 0, 100);
            int originalInterval = s.getBoolean(DfKeys.DI_BARGAIN) ? 12 : 12 - 9 * addiction / 100;
            double mult = Math.max(0.25, ServerConfig.dopamineDecayMultiplier());
            if (s.getInt(DfKeys.HEALTHY_CALM_SECONDS) > 0) mult *= 0.5;
            mult *= NutritionSystem.fatDopamineDecayMultiplier(NutritionSystem.potassiumMg(s));
            int interval = Math.max(1, (int) Math.round(originalInterval / mult));
            int elapsed = s.getInt(DfKeys.DOPAMINE_DRAIN_SECONDS) + 1;
            if (elapsed >= interval) {
                s.putInt(DfKeys.DOPAMINE, Math.max(0, s.getInt(DfKeys.DOPAMINE) - 1));
                elapsed = 0;
            }
            s.putInt(DfKeys.DOPAMINE_DRAIN_SECONDS, elapsed);
        }
        if (!s.getBoolean(DfKeys.FREEDOM) && !showHappinessBar) {
            int dopamine = s.getInt(DfKeys.DOPAMINE);
            int band = dopamine < 9 ? 2 : dopamine <= 25 ? 1 : 0;
            int previousBand = s.getInt(DfKeys.DOPAMINE_WARNING_BAND);
            if (band > previousBand) p.sendSystemMessage(band == 2
                ? Component.translatable("dfcraft.auto.dopamine_critical", dopamine)
                : Component.translatable("dfcraft.auto.dopamine_low", dopamine));
            s.putInt(DfKeys.DOPAMINE_WARNING_BAND, band);
        } else if (showHappinessBar) {
            s.putInt(DfKeys.DOPAMINE_WARNING_BAND, 0);
        }
        PhoneNetwork.sync(p);
        if (ticks >= 1200) s.putInt(DfKeys.TICKS, 0);
    }
}
