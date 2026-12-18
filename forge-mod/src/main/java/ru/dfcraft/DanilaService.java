package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.brewing.BrewingRecipeRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Danila: arrives by car on call (6 s), stays 4 min, trades Vodka "Husky"
 * for a 3-in-game-day "Podik" and brews more of it in a brewing stand.
 */
public final class DanilaService {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    public static final int STAY_TICKS = 4 * 60 * 20;
    public static final int MAX_PODS_PER_DAY = 3;
    public static final int POD_DAYS = 3;
    private static final int[] RADIUS = {8, 7, 9, 6, 5, 4, 3};
    private static final int[] DYS = {0, 0, 1, 0, -1, 1, -1, 0};
    private static final String BREWED_DAY_STATE = "danilaPodBrewDay";
    private static final String BREWED_COUNT_STATE = "danilaPodBrewCount";
    private static final String EXPIRY_STATE = "danilaPodExpiresAtTick";
    private static final String OWNER_TAG = "dfcraftDanilaOwner";

    private static final java.util.Map<java.util.UUID, Long> LAST_CALL = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<java.util.UUID, Long> PENDING_CALLS = new java.util.concurrent.ConcurrentHashMap<>();

    public DanilaService() {
    }

    public static AttributeSupplier.Builder createAttributes() {
        return DanilaEntity.attributes();
    }

    /** Идентификатор Данила в NpcDialogGate. */
    public static final String NPC = "danila";

    public static void sendContactCard(ServerPlayer player) {
        NpcDialogGate.begin(player, NPC);
        NpcDialogGate.say(player, NPC,
            Component.translatable("dfcraft.danila.contact").withStyle(ChatFormatting.GOLD), false);
        NpcDialogGate.say(player, NPC, Component.translatable("dfcraft.danila.wrote"), false);
    }

    public static boolean hasActiveDanilaPod(ServerPlayer player) {
        CompoundTag s = DFcraft.state(player);
        long expiresAt = s.getLong(EXPIRY_STATE);
        return expiresAt > 0 && player.level().getGameTime() < expiresAt;
    }

    public static String danilaRemainingText(ServerPlayer player) {
        CompoundTag s = DFcraft.state(player);
        long expiresAt = s.getLong(EXPIRY_STATE);
        long remaining = Math.max(0L, expiresAt - player.level().getGameTime());
        return String.format("%.1f", remaining / 24000.0) + " игр. дн.";
    }

    /** Called when a 3-day pod expires: clear state and report the daily balance. */
    public static void consumeDanilaPod(ServerPlayer player) {
        CompoundTag s = DFcraft.state(player);
        boolean ownedIssue = s.getBoolean(OWNER_TAG);
        long issuedExpiry = s.getLong(EXPIRY_STATE);
        long now = player.level().getGameTime();
        if (!ownedIssue || issuedExpiry > now) {
            return;
        }
        s.putBoolean(OWNER_TAG, false);
        s.putLong(EXPIRY_STATE, 0);
        s.putBoolean(DfKeys.DANILA_POD_SMOKED, false);
        DFcraft.message(player, "«Подик Данила» испарился — как и обещал Данил.");
        DFcraft.message(player, "Сегодня сварено: " + brewedToday(s, now) + "/" + MAX_PODS_PER_DAY + ".");
    }

    /** Per-player daily counter; resets itself when the in-game day changes. */
    private static int brewedToday(CompoundTag s, long now) {
        int day = (int) (now / 24000L);
        if (s.getInt(BREWED_DAY_STATE) != day) {
            s.putInt(BREWED_DAY_STATE, day);
            s.putInt(BREWED_COUNT_STATE, 0);
        }
        return s.getInt(BREWED_COUNT_STATE);
    }

    /** Give the brew slot back when the pod could not be handed over. */
    static void refundBrew(ServerPlayer player) {
        CompoundTag s = DFcraft.state(player);
        s.putInt(BREWED_COUNT_STATE, Math.max(0, s.getInt(BREWED_COUNT_STATE) - 1));
    }

    /** Right-click trade: Vodka "Husky" -> 3 in-game-day Podik. */
    public static boolean talk(ServerLevel lvl, Player player, DanilaEntity danila, Vec3 doorPos) {
        if (!(player instanceof ServerPlayer sp)) return false;
        CompoundTag s = DFcraft.state(sp);
        long now = player.level().getGameTime();
        NpcDialogGate.begin(sp, NPC);

        if (danila.isLeaving()) {
            NpcDialogGate.sayPhone(sp, NPC, "Данил: «Мне уже пора, брат — в следующий раз.»", false);
            return true;
        }
        if (hasActiveDanilaPod(sp)) {
            NpcDialogGate.sayPhone(sp, NPC, "Ваш подик ещё держится (осталось " + danilaRemainingText(sp)
                + ") — не тратьте лишнюю чекушку!", false);
            return true;
        }
        if (brewedToday(s, now) >= MAX_PODS_PER_DAY) {
            NpcDialogGate.sayPhone(sp, NPC, "Данил: «Сегодня столько же сварил — приходи завтра, а то вода кончится.»", false);
            return true;
        }
        ItemStack vodka = sp.getInventory().getSelected();
        if (vodka.isEmpty() || !vodka.is(DFcraft.VODKA_HUSKY.get())) {
            NpcDialogGate.sayPhone(sp, NPC, "Данил: «Давай чекушку — Водка «Хаски» в руках. Без неё не сварю.»", false);
            return true;
        }
        if (sp.getInventory().getFreeSlot() < 0) {
            NpcDialogGate.sayPhone(sp, NPC, "Данил: «Руки заняты — освободи слот, мне подик некуда положить.»", false);
            return true;
        }
        // Take the vodka only if the pod was really issued.
        if (PodikService.requestDanilaPod(sp) != 1) return true;
        vodka.shrink(1);
        if (vodka.isEmpty()) {
            sp.getInventory().setItem(sp.getInventory().selected, ItemStack.EMPTY);
        }

        NpcDialogGate.sayPhone(sp, NPC, "Данил: «Держи кремовый подик — сам варил. Только чур не жалуйся!»", false);
        lvl.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 0.9F);
        lvl.sendParticles(ParticleTypes.HEART, danila.getX(), danila.getY() + 2.0, danila.getZ(), 4, 0.3, 0.2, 0.3, 0.0);
        // ДАНИЛ УХОДИТ ПОСЛЕ СДЕЛКИ: сделка закрыта, стоять рядом больше незачем.
        sp.getInventory().setChanged();
        sp.inventoryMenu.broadcastChanges();
        danila.setBrewing(false);
        danila.startLeaving(60);
        return true;
    }

    /** Daily brew limit bookkeeping shared with {@link PodikService#requestDanilaPod}. */
    static boolean tryRegisterBrew(ServerPlayer player) {
        CompoundTag s = DFcraft.state(player);
        int brewed = brewedToday(s, player.level().getGameTime());
        if (brewed >= MAX_PODS_PER_DAY) {
            DFcraft.message(player, "Сегодня сварено уже " + MAX_PODS_PER_DAY + " подика — приходите завтра.");
            return false;
        }
        s.putInt(BREWED_COUNT_STATE, brewed + 1);
        return true;
    }

    public static void startBrewing(ServerLevel lvl, DanilaEntity danila) {
        danila.setBrewing(true);
        lvl.playSound(null, danila.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.NEUTRAL, 1.0F, 0.7F);
        for (int i = 0; i < 10; i++) {
            lvl.sendParticles(ParticleTypes.SMOKE, danila.getX(), danila.getY() + 1.2, danila.getZ(), 1, 0.2, 0.1, 0.2, 0.01);
        }
    }

    private static boolean standable(ServerLevel lvl, BlockPos p) {
        return lvl.getBlockState(p.below()).isSolidRender(lvl, p.below())
                && lvl.getBlockState(p).getCollisionShape(lvl, p).isEmpty()
                && lvl.getBlockState(p.above()).getCollisionShape(lvl, p.above()).isEmpty();
    }

    private static BlockPos findSafeSpot(ServerLevel lvl, BlockPos center, int radius, int dy) {
        for (int r = 0; r <= radius; r++) {
            for (int a = 0; a < 16; a++) {
                double ang = a * Math.PI * 2.0 / 16.0;
                int x = center.getX() + (int) Math.round(Math.cos(ang) * r);
                int z = center.getZ() + (int) Math.round(Math.sin(ang) * r);
                BlockPos p = new BlockPos(x, center.getY() + dy, z);
                if (standable(lvl, p)) {
                    return p;
                }
            }
        }
        return null;
    }

    private static BlockPos findSpawnSpot(ServerLevel lvl, BlockPos center) {
        for (int i = 0; i < RADIUS.length; i++) {
            BlockPos p = findSafeSpot(lvl, center, RADIUS[i], DYS[i]);
            if (p != null) {
                return p;
            }
        }
        return null;
    }

    /** Call Danila: 30 s cooldown, arrival after 6 s. */
    public static int call(ServerPlayer player) {
        if (player.level().isClientSide()) {
            return 0;
        }
        long now = System.currentTimeMillis();
        Long last = LAST_CALL.get(player.getUUID());
        if (last != null && now - last < 30_000L) {
            long left = (30_000L - (now - last) + 999L) / 1000L;
            NpcDialogGate.sayPhone(player, NPC, "Данил занят, подождите " + left + " с.", false);
            return 0;
        }
        if (PENDING_CALLS.containsKey(player.getUUID())) {
            NpcDialogGate.sayPhone(player, NPC, "Данил уже в пути — ещё немного.", false);
            return 0;
        }
        LAST_CALL.put(player.getUUID(), now);
        PENDING_CALLS.put(player.getUUID(), now);
        NpcDialogGate.begin(player, NPC);
        NpcDialogGate.sayPhone(player, NPC, "Данил уже выезжает к вам! (≈6 с)", false);
        player.playNotifySound(SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 1.0F, 1.1F);
        return 1;
    }

    /** Admin/test summon: Danila appears right now instead of the usual 6 s call delay. */
    static boolean summonNow(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel lvl) || !player.isAlive()) {
            return false;
        }
        PENDING_CALLS.remove(player.getUUID());
        LAST_CALL.put(player.getUUID(), System.currentTimeMillis());
        startDanila(player);
        return true;
    }

    private static void startDanila(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel lvl) || !player.isAlive()) {
            return;
        }
        BlockPos safe = findSpawnSpot(lvl, player.blockPosition());
        if (safe == null) {
            DFcraft.message(player, "Поблизости нет места для Данила — освободите площадку.");
            return;
        }
        DanilaEntity danila = ModEntities.DANILA.get().spawn(lvl, safe, MobSpawnType.TRIGGERED);
        if (danila == null) {
            DFcraft.message(player, "Данил не смог подъехать — освободите дорогу.");
            return;
        }
        danila.setNoAi(true);
        danila.setInvulnerable(true);
        danila.setPersistenceRequired();
        danila.setPos(safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5);
        lvl.playSound(null, safe, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.9F, 1.2F);
        lvl.playSound(null, safe, SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.1F);
        lvl.sendParticles(ParticleTypes.CLOUD, safe.getX() + 0.5, safe.getY() + 1.0, safe.getZ() + 0.5, 12, 0.3, 0.4, 0.3, 0.02);
        danila.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 200, 1, false, false));
        startBrewing(lvl, danila);
        NpcDialogGate.sayPhone(player, NPC, "Данил: «Я уже подъехал, брат!»", false);
    }

    private static void teleportNear(ServerLevel lvl, DanilaEntity danila, ServerPlayer player) {
        BlockPos target = findSpawnSpot(lvl, player.blockPosition());
        if (target == null) {
            return;
        }
        danila.teleportTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
        lvl.sendParticles(ParticleTypes.CLOUD, target.getX() + 0.5, target.getY() + 1.0, target.getZ() + 0.5, 10, 0.3, 0.4, 0.3, 0.02);
        lvl.playSound(null, target, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.7F, 1.3F);
    }

    @SubscribeEvent
    public void onLevelTick(TickEvent.LevelTickEvent.Post event) {
        if (!(event.level instanceof ServerLevel lvl)) {
            return;
        }
        tick(lvl);
    }

    public static void tick(ServerLevel lvl) {
        long now = System.currentTimeMillis();
        long gameNow = lvl.getGameTime();
        for (Player p : lvl.players()) {
            if (p instanceof ServerPlayer sp) {
                long exp = DFcraft.state(sp).getLong(EXPIRY_STATE);
                if (exp > 0 && gameNow >= exp) {
                    consumeDanilaPod(sp);
                }
            }
        }
        if (!PENDING_CALLS.isEmpty()) {
            for (java.util.Map.Entry<java.util.UUID, Long> e : new java.util.ArrayList<>(PENDING_CALLS.entrySet())) {
                if (now - e.getValue() < 6_000L) continue;
                ServerPlayer caller = lvl.getServer().getPlayerList().getPlayer(e.getKey());
                if (caller == null) { PENDING_CALLS.remove(e.getKey()); continue; }
                if (caller.level() != lvl) continue; // подхватит тик нужного измерения
                PENDING_CALLS.remove(e.getKey());
                startDanila(caller);
            }
        }
        // Snapshot first: the loop below discards entities, which would break a live iterator.
        java.util.List<DanilaEntity> danilas = new java.util.ArrayList<>();
        for (Entity e : lvl.getAllEntities()) {
            if (e instanceof DanilaEntity danila) {
                danilas.add(danila);
            }
        }
        for (DanilaEntity danila : danilas) {
            try {
                tickDanila(lvl, danila);
            } catch (RuntimeException ex) {
                LOGGER.warn("Danila tick failed, skipping", ex);
                danila.discard();
            }
        }
    }

    private static void tickDanila(ServerLevel lvl, DanilaEntity danila) {
        {
            if (!danila.isAlive() || danila.getVehicle() != null) {
                return;
            }
            if (danila.isLeaving()) {
                return;
            }
            if (danila.tickCount > STAY_TICKS) {
                // Четыре минуты без сделки — Данил не исчезает молча, а прощается и уходит сам.
                danila.startLeaving(40);
                return;
            }
            ServerPlayer nearest = null;
            double nearestDist = Double.MAX_VALUE;
            for (Player p : lvl.players()) {
                double d = p.distanceToSqr(danila);
                if (d < nearestDist) {
                    nearestDist = d;
                    nearest = (ServerPlayer) p;
                }
            }
            if (nearest == null) {
                return;
            }
            // Только «игрок ушёл далеко». Прежнее условие по скорости телепортировало стоящего Данила
            // каждые 6 секунд со страшным звуком — это и была жалоба.
            if (nearestDist > 40.0 * 40.0) {
                teleportNear(lvl, danila, nearest);
            }
        }
    }

    /** Awkward Potion + Wheat -> Vodka Husky in a brewing stand. */
    @SubscribeEvent
    public static void onBrewingRecipeRegister(BrewingRecipeRegisterEvent event) {
        Ingredient awkwardInput = new Ingredient(java.util.stream.Stream.of()) {
            @Override
            public boolean test(ItemStack stack) {
                if (!stack.is(Items.POTION)) {
                    return false;
                }
                PotionContents contents = stack.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
                return contents != null && contents.potion().isPresent()
                        && contents.potion().get().unwrapKey()
                                .map(key -> key.location().equals(ResourceLocation.fromNamespaceAndPath("minecraft", "awkward")))
                                .orElse(false);
            }
        };
        event.addRecipe(awkwardInput, Ingredient.of(Items.WHEAT), new ItemStack(DFcraft.VODKA_HUSKY.get()));
        System.out.println("[Danila] Brewing recipe registered");
    }
}
