package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Sandevistan: 15 s boost (speed/attack/step/fall), 35 s cooldown.
 * The chip is bound to the chest slot; the time field slows every living thing
 * and kills projectile momentum inside a 28 block bubble.
 */
public final class SandevistanService {
    public static final int DURATION = 20 * 15;
    public static final int COOLDOWN = 20 * 35;
    public static final double TIME_FIELD_RADIUS = 28.0;

    private static final String INSTALLED_TAG = "sandInstalled";
    private static final String ACTIVE_TAG = "sandActive";
    private static final String COOLDOWN_TAG = "sandCooldownUntil";

    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, DFcraft.ID);
    public static final RegistryObject<MobEffect> SAND_EVISTAN = EFFECTS.register("sandevistan", () ->
            new SandEffect()
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED,
                            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "sandevistan_speed"),
                            2.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.ATTACK_SPEED,
                            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "sandevistan_attack_speed"),
                            5.0, AttributeModifier.Operation.ADD_VALUE)
                    .addAttributeModifier(Attributes.ATTACK_DAMAGE,
                            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "sandevistan_damage"),
                            1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE)
                    .addAttributeModifier(Attributes.STEP_HEIGHT,
                            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "sandevistan_step"),
                            0.6, AttributeModifier.Operation.ADD_VALUE)
                    .addAttributeModifier(Attributes.SAFE_FALL_DISTANCE,
                            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "sandevistan_safe_fall"),
                            12.0, AttributeModifier.Operation.ADD_VALUE)
                    .addAttributeModifier(Attributes.JUMP_STRENGTH,
                            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "sandevistan_jump"),
                            0.25, AttributeModifier.Operation.ADD_VALUE));

    /**
     * Debuff of the time field: strongly reduces speed, jump, gravity and attack speed.
     * Entities that are NOT Sandevistan users receive it from {@link SandevistanAbilities}; users never do,
     * so two users are always on equal footing. Hidden (no icon / particles). Mobs additionally lose
     * 3 of 4 ticks (see SandevistanAbilities#onLivingTick) - players cannot be tick-skipped because
     * their movement is client-authoritative, so for them the attribute drag is the slowdown.
     */
    public static final RegistryObject<MobEffect> TIME_DRAG = EFFECTS.register("time_drag", () ->
            new DragEffect()
                    .addAttributeModifier(Attributes.MOVEMENT_SPEED,
                            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "time_drag_speed"),
                            -0.92, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.JUMP_STRENGTH,
                            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "time_drag_jump"),
                            -0.6, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.GRAVITY,
                            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "time_drag_gravity"),
                            -0.7, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL)
                    .addAttributeModifier(Attributes.ATTACK_SPEED,
                            ResourceLocation.fromNamespaceAndPath(DFcraft.ID, "time_drag_attack_speed"),
                            -0.75, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));

    public SandevistanService() {
    }

    public static Holder<MobEffect> drag() {
        return TIME_DRAG.getHolder().orElseThrow();
    }

    public static Holder<MobEffect> sand() {
        return SAND_EVISTAN.getHolder().orElseThrow();
    }

    /** Client-safe: is the local/remote player currently boosted? */
    public static boolean hasSand(LivingEntity entity) {
        return entity.hasEffect(sand());
    }

    /** @Nullable synced effect instance (duration counts down on the client too). */
    public static MobEffectInstance activeEffect(LivingEntity entity) {
        return entity.getEffect(sand());
    }

    /** Equipment-based, safe to call on the client (back renderer). */
    public static boolean isInstalled(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.CHEST).is(DFcraft.SANDEVISTAN.get());
    }

    public static boolean isActive(ServerPlayer player) {
        return player.getPersistentData().getBoolean(ACTIVE_TAG) && player.hasEffect(sand());
    }

    public static boolean canActivate(ServerPlayer player) {
        CompoundTag s = player.getPersistentData();
        long now = player.level().getGameTime();
        return isInstalled(player)
                && !player.hasEffect(sand())
                && s.getLong(COOLDOWN_TAG) <= now;
    }

    /** V key / /sandevistan: toggle the implant. */
    public static int toggle(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel lvl)) {
            return 0;
        }
        CompoundTag s = player.getPersistentData();
        if (s.getBoolean(ACTIVE_TAG) || player.hasEffect(sand())) {
            end(player, lvl, true);
            return 1;
        }
        if (!isInstalled(player)) {
            DFcraft.message(player, "Сначала установите «Сандевистан» в слот нагрудника.");
            return 0;
        }
        long now = player.level().getGameTime();
        if (s.getLong(COOLDOWN_TAG) > now) {
            long left = (s.getLong(COOLDOWN_TAG) - now + 19) / 20;
            DFcraft.message(player, "Перезарядка: ещё " + left + " с.");
            return 0;
        }
        s.putBoolean(ACTIVE_TAG, true);
        player.addEffect(new MobEffectInstance(sand(), DURATION, 0, false, false, true));
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.6F);
        lvl.sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getY() + 1.0, player.getZ(), 24, 0.4, 0.7, 0.4, 0.05);
        DFcraft.message(player, "⚡ Сандевистан активен — " + (DURATION / 20) + " секунд.");
        return 1;
    }

    private static void end(ServerPlayer player, ServerLevel lvl, boolean early) {
        CompoundTag s = player.getPersistentData();
        boolean wasActive = s.getBoolean(ACTIVE_TAG);
        s.putBoolean(ACTIVE_TAG, false);
        player.removeEffect(sand());
        s.putLong(COOLDOWN_TAG, player.level().getGameTime() + COOLDOWN);
        if (!wasActive) {
            return;
        }
        // Nosebleed + come-down: slowness, hunger, exhaustion.
        lvl.sendParticles(ParticleTypes.DAMAGE_INDICATOR, player.getX(), player.getY() + 1.6, player.getZ(), 14, 0.12, 0.1, 0.12, 0.02);
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1, false, true, false));
        player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 200, 0, false, true, false));
        player.getFoodData().addExhaustion(3.0F);
        player.playNotifySound(SoundEvents.WITHER_HURT, SoundSource.PLAYERS, 0.6F, 1.4F);
        DFcraft.message(player, early
                ? "Сандевистан выключен — нос закровоточил. Перезарядка " + (COOLDOWN / 20) + " с."
                : "Сандевистан разрядился — нос закровоточил. Перезарядка " + (COOLDOWN / 20) + " с.");
    }

    /**
     * Keep the chip bound to the chest slot: any copy in the cursor,
     * offhand or main inventory is returned to the chest slot.
     */
    public static void enforceInstalled(ServerPlayer player) {
        if (!player.getPersistentData().getBoolean(INSTALLED_TAG)) {
            // Auto-bind once the chip enters the chest slot.
            if (isInstalled(player)) {
                player.getPersistentData().putBoolean(INSTALLED_TAG, true);
                DFcraft.message(player, "Сандевистан установлен в слот нагрудника — активация: V.");
            }
            return;
        }
        ItemStack chest = player.getInventory().armor.get(2);
        if (!chest.is(DFcraft.SANDEVISTAN.get())) {
            // Chip was removed from the chest slot: pull any copy back or unbind.
            if (moveOneToChest(player)) {
                return;
            }
            player.getPersistentData().putBoolean(INSTALLED_TAG, false);
            player.getPersistentData().putBoolean(ACTIVE_TAG, false);
            return;
        }
        // Return stray copies (cursor / offhand / main inventory).
        moveOneToChest(player);
    }

    private static boolean moveOneToChest(ServerPlayer player) {
        ItemStack chest = player.getInventory().armor.get(2);
        if (chest.is(DFcraft.SANDEVISTAN.get())) {
            // Chest already holds the chip: clear stray copies without merging.
            boolean changed = false;
            if (player.containerMenu.getCarried().is(DFcraft.SANDEVISTAN.get())) {
                player.containerMenu.setCarried(ItemStack.EMPTY);
                changed = true;
            }
            if (player.getOffhandItem().is(DFcraft.SANDEVISTAN.get())) {
                player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                changed = true;
            }
            for (int i = 0; i < player.getInventory().items.size(); i++) {
                if (player.getInventory().items.get(i).is(DFcraft.SANDEVISTAN.get())) {
                    player.getInventory().items.set(i, ItemStack.EMPTY);
                    changed = true;
                }
            }
            return changed;
        }
        // Chest is free: pull the first copy we find.
        if (player.containerMenu.getCarried().is(DFcraft.SANDEVISTAN.get())) {
            ItemStack stack = player.containerMenu.getCarried();
            player.containerMenu.setCarried(ItemStack.EMPTY);
            player.getInventory().armor.set(2, stack);
            return true;
        }
        if (player.getOffhandItem().is(DFcraft.SANDEVISTAN.get())) {
            player.getInventory().armor.set(2, player.getOffhandItem().copy());
            player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            return true;
        }
        for (int i = 0; i < player.getInventory().items.size(); i++) {
            ItemStack stack = player.getInventory().items.get(i);
            if (stack.is(DFcraft.SANDEVISTAN.get())) {
                player.getInventory().items.set(i, ItemStack.EMPTY);
                player.getInventory().armor.set(2, stack);
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent.Post event) {
        if (!(event.player instanceof ServerPlayer player) || player.tickCount % 20 != 0 && !player.hasEffect(sand())) {
            return;
        }
        if (!(player.level() instanceof ServerLevel lvl)) {
            return;
        }
        enforceInstalled(player);
        CompoundTag s = player.getPersistentData();
        boolean active = player.hasEffect(sand());
        if (s.getBoolean(ACTIVE_TAG) && !active) {
            end(player, lvl, false);
            return;
        }
        if (!active) {
            return;
        }
        // Visual only. The time field itself (slow-down of everything except Sandevistan users)
        // lives in SandevistanAbilities so there is exactly one implementation.
        if (player.tickCount % 2 == 0) {
            lvl.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 0.9, player.getZ(), 1, 0.15, 0.35, 0.15, 0.01);
        }
    }

    @SubscribeEvent
    public void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && isActive(player)) {
            event.setDistance(Math.max(0.0F, event.getDistance() - 6.0F));
        }
    }

    @SubscribeEvent
    public void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (!(event.getEntity() instanceof ItemEntity item) || !item.getItem().is(DFcraft.SANDEVISTAN.get())) {
            return;
        }
        if (!(item.getOwner() instanceof ServerPlayer sp) || !sp.isAlive()
                || !sp.getPersistentData().getBoolean(INSTALLED_TAG)) {
            return; // death drop or foreign item — allowed
        }
        // Manual toss is canceled: the chip stays with its owner.
        if (!sp.getInventory().add(item.getItem())) {
            if (sp.getInventory().armor.get(2).isEmpty()) {
                sp.getInventory().armor.set(2, item.getItem());
            } else {
                return; // nowhere to return — let it drop
            }
        }
        event.setCanceled(true);
        DFcraft.message(sp, "Сандевистан вшит в тело — выбросить нельзя.");
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer old && event.getEntity() instanceof ServerPlayer fresh) {
            boolean installed = old.getPersistentData().getBoolean(INSTALLED_TAG)
                    || old.getItemBySlot(EquipmentSlot.CHEST).is(DFcraft.SANDEVISTAN.get());
            fresh.getPersistentData().putBoolean(INSTALLED_TAG, installed);
            fresh.getPersistentData().putBoolean(ACTIVE_TAG, false);
        }
    }

    /** 1.21.1 keeps {@code MobEffect}'s constructor protected, so expose a tiny subclass. */
    public static final class SandEffect extends MobEffect {
        SandEffect() {
            super(MobEffectCategory.BENEFICIAL, 0x33FFEE);
        }
    }

    /** Hidden debuff of the time field (see {@link #TIME_DRAG}). */
    public static final class DragEffect extends MobEffect {
        DragEffect() {
            super(MobEffectCategory.HARMFUL, 0x2A9DFF);
        }
    }
}
