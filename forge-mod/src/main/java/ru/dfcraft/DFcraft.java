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

@Mod(DFcraft.ID)
public final class DFcraft {
    public static final String ID = "dfcraft";
    private static final String DATA = "DFcraftState";
    private static final int SOURCE_TOLERANCE_MAX = 75;
    private static final int SOURCE_TOLERANCE_PER_REWARD = 5;
    private static final long SOURCE_TOLERANCE_RECOVERY_MS = 60_000L;
    /** Fixed-point scale for config multipliers (2.5x -> 250 / 100). */
    private static final int RATE_SCALE = 100;
    private static final int SUGAR_EFFECT_DURATION_MULTIPLIER = 5;
    private static final ResourceLocation LOW_POTASSIUM_SCALE_MODIFIER =
        ResourceLocation.fromNamespaceAndPath(ID, "low_potassium_player_scale");
    private static final int PODIK_RECOVERY_PENALTY_SECONDS = 300;
    private static final int NAZAR_POD_DOPAMINE_BASE = 10;
    private static final int NAZAR_POD_ADDICTION_BASE = 4;
    private static final int DANILA_POD_DOPAMINE_BASE = 16;
    private static final int DANILA_POD_ADDICTION_BASE = 8;
    private static final String SHAWARMA_SHIELD_MARKER = "dfcraftTemporaryShawarmaShield";
    private static final int SHAWARMA_SHIELD_DURATION_TICKS = 80;
    // A lightweight successful call costs 10 g, separate from the 20 g shawarma recipe; failures cost nothing.
    private static final int KARINA_SIGNAL_PROTEIN_COST_GRAMS = 10;
    private static final int HAPPINESS_BAR_MAX_SECONDS = 300;
    private static final int PROTEIN_OVERLOAD_DURATION_TICKS = 120 * 20;
    private static final int PROTEIN_OVERLOAD_WARNING_TICKS = 30 * 20;
    private static final float PROTEIN_OVERLOAD_EXPLOSION_POWER = 5.0f;
    private static final int DOUBLE_WHOPPER_SPAM_LIMIT = 8;
    private static final long DOUBLE_WHOPPER_SPAM_WINDOW_MS = 30_000L;
    private static final long DOUBLE_WHOPPER_MUTE_MS = 600_000L;
    private static final int TIKTOK_MAX_VIEWS = 40;
    private static final long TIKTOK_MIN_VIDEO_MS = 250L;
    private static final long TIKTOK_MAX_VIDEO_MS = 86_400_000L;
    private static final long TIKTOK_COMPLETION_GRACE_MS = 4_000L;
    private static final long TIKTOK_COMPLETION_MAX_EXTRA_MS = 60_000L;
    private static final String[] SECOND_TIMERS = {
        "cooldown", "restCooldown", "foodCooldown", "craftCooldown", "walkCooldown",
        "sugarCooldown", "sugarRecovery", "sugarConfirmTimer", "sparkEffectSeconds",
        "waveEffectSeconds", "blackEffectSeconds", "nazarPodSeconds", "doubleWhopperCooldown",
        "octopusChatCooldown", "lipstickLease", "lipstickCooldown"
    };
    private static final DustParticleOptions NAZAR_VAPE_DUST = new DustParticleOptions(new Vector3f(0.78f, 0.25f, 1.0f), 1.35f);
    private static final DustParticleOptions DANILA_VAPE_DUST = new DustParticleOptions(new Vector3f(1.0f, 0.88f, 0.62f), 1.35f);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    private static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
        DeferredRegister.create(Registries.ARMOR_MATERIAL, ID);
    private static final ArmorMaterial CYBER_SNEAKERS_MAT = createCyberSneakersMaterial();
    public static final RegistryObject<ArmorMaterial> CYBER_SNEAKERS_MATERIAL =
        ARMOR_MATERIALS.register("cyber_sneakers", () -> CYBER_SNEAKERS_MAT);
    private static ArmorMaterial createCyberSneakersMaterial() {
        EnumMap<ArmorItem.Type, Integer> def = new EnumMap<>(ArmorItem.Type.class);
        def.put(ArmorItem.Type.BOOTS, 3);
        def.put(ArmorItem.Type.LEGGINGS, 5);
        def.put(ArmorItem.Type.CHESTPLATE, 6);
        def.put(ArmorItem.Type.HELMET, 2);
        def.put(ArmorItem.Type.BODY, 4);
        return new ArmorMaterial(def, 15, SoundEvents.ARMOR_EQUIP_LEATHER,
            () -> Ingredient.of(Items.DIAMOND),
            List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(ID, "cyber_sneakers"))),
            1.5f, 0.0f);
    }
    private static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    public static final RegistryObject<Block> OCTOPUS_BANNER = BLOCKS.register("octopus_banner", () ->
        new OctopusBannerBlock(BlockBehaviour.Properties.of().noCollission().instabreak().sound(SoundType.WOOL)));
    public static final RegistryObject<Item> OCTOPUS_BANNER_ITEM = ITEMS.register("octopus_banner", () ->
        new BlockItem(OCTOPUS_BANNER.get(), new Item.Properties()));
    public static final RegistryObject<Block> CHARGING_DOCK = BLOCKS.register("charging_dock", () ->
        new ChargingDockBlock(BlockBehaviour.Properties.of().strength(1.5f).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> CHARGING_DOCK_ITEM = ITEMS.register("charging_dock", () ->
        new BlockItem(CHARGING_DOCK.get(), new Item.Properties()));
    public static final RegistryObject<Block> DETOX_SAFE = BLOCKS.register("detox_safe", () ->
        new DigitalDetoxSafeBlock(BlockBehaviour.Properties.of().strength(3.5f).sound(SoundType.METAL).noOcclusion()));
    public static final RegistryObject<Item> DETOX_SAFE_ITEM = ITEMS.register("detox_safe", () ->
        new BlockItem(DETOX_SAFE.get(), new Item.Properties()));
    public static final RegistryObject<Block> HOLED_MELON = BLOCKS.register("holed_melon", () ->
        new HoledMelonBlock(BlockBehaviour.Properties.of().strength(1.0f).sound(SoundType.WOOD)));
    public static final RegistryObject<Item> HOLED_MELON_ITEM = ITEMS.register("holed_melon", () ->
        new BlockItem(HOLED_MELON.get(), new Item.Properties()));
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final RegistryObject<EntityType<DiEntity>> DI = ENTITIES.register("di", () ->
        EntityType.Builder.of(DiEntity::new, MobCategory.CREATURE).sized(0.6f, 1.8f).clientTrackingRange(10).build("di"));
    public static final RegistryObject<EntityType<NazarEntity>> NAZAR = ENTITIES.register("nazar", () ->
        EntityType.Builder.of(NazarEntity::new, MobCategory.MONSTER).sized(1.2f, 3.6f).clientTrackingRange(10).build("nazar"));
    public static final RegistryObject<EntityType<MomoTaxiEntity>> MOMO_TAXI = ENTITIES.register("momo_taxi", () ->
        EntityType.Builder.of(MomoTaxiEntity::new, MobCategory.MISC).sized(2.3f, 1.75f)
            .clientTrackingRange(64).updateInterval(1).setShouldReceiveVelocityUpdates(true).build("momo_taxi"));
    public static final RegistryObject<EntityType<KarinaEntity>> KARINA = ENTITIES.register("karina", () ->
        EntityType.Builder.of(KarinaEntity::new, MobCategory.CREATURE).sized(0.6f, 1.8f)
            .clientTrackingRange(10).updateInterval(3).build("karina"));
    public static final RegistryObject<EntityType<MomoEntity>> MOMO = ENTITIES.register("momo", () ->
        EntityType.Builder.of(MomoEntity::new, MobCategory.CREATURE).sized(0.6f, 1.8f)
            .clientTrackingRange(10).updateInterval(3).build("momo"));
    public static final RegistryObject<EntityType<SonEntity>> SON = ENTITIES.register("son", () ->
        EntityType.Builder.of(SonEntity::new, MobCategory.CREATURE).sized(0.3f, 0.75f)
            .clientTrackingRange(8).updateInterval(3).build("son"));
    public static final RegistryObject<EntityType<MamoEntity>> MAMO = ENTITIES.register("mamo", () ->
        EntityType.Builder.of(MamoEntity::new, MobCategory.CREATURE).sized(0.6f, 1.95f)
            .clientTrackingRange(10).updateInterval(3).build("mamo"));
    public static final RegistryObject<EntityType<CyberScooterEntity>> CYBER_SCOOTER = ENTITIES.register("cyber_scooter", () ->
        EntityType.Builder.of(CyberScooterEntity::new, MobCategory.MISC).sized(0.85f, 1.15f)
            .clientTrackingRange(48).updateInterval(1).setShouldReceiveVelocityUpdates(true).build("cyber_scooter"));
    public static final RegistryObject<EntityType<SportsCarEntity>> SPORTS_CAR = ENTITIES.register("sports_car", () ->
        EntityType.Builder.of(SportsCarEntity::new, MobCategory.MISC).sized(2.3f, 1.75f)
            .clientTrackingRange(64).updateInterval(1).setShouldReceiveVelocityUpdates(true).build("sports_car"));
    public static final RegistryObject<EntityType<MathTutorEntity>> MATH_TUTOR = ENTITIES.register("math_tutor", () ->
        EntityType.Builder.of(MathTutorEntity::new, MobCategory.CREATURE).sized(0.6f, 1.9f)
            .clientTrackingRange(16).updateInterval(3).build("math_tutor"));
    public static final RegistryObject<EntityType<DanilaEntity>> DANILA = ENTITIES.register("danila", () ->
        EntityType.Builder.of(DanilaEntity::new, MobCategory.CREATURE).sized(0.6f, 1.8f)
            .clientTrackingRange(16).updateInterval(3).fireImmune().build("danila"));
    public static final RegistryObject<EntityType<SquirrelManEntity>> SQUIRREL_MAN = ENTITIES.register("squirrel_man", () ->
        EntityType.Builder.of(SquirrelManEntity::new, MobCategory.MONSTER).sized(0.75f, 2.05f)
            .clientTrackingRange(24).updateInterval(2).build("squirrel_man"));
    public static final RegistryObject<Item> ENERGY_DRINK = ITEMS.register("energy_drink", () ->
        new YouthItems.EnergyDrinkItem(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> POWERBANK = ITEMS.register("powerbank", () ->
        new PowerbankItem(new Item.Properties().stacksTo(1).durability(3)));
    public static final RegistryObject<Item> VODKA_HUSKY = ITEMS.register("vodka_husky", () ->
        new VodkaHuskyItem(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> SPORTS_CAR_ITEM = ITEMS.register("sports_car", () ->
        new YouthItems.SportsCarItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> CYBER_SCOOTER_ITEM = ITEMS.register("cyber_scooter", () ->
        new YouthItems.CyberScooterItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> HYPE_CRATE = ITEMS.register("hype_crate", () ->
        new YouthItems.HypeCrateItem(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> CYBER_SNEAKERS = ITEMS.register("cyber_sneakers", () ->
        // wrapAsHolder returns the registry holder when the material is already registered and falls back
        // to a direct holder during early registration, so the item never compares a foreign Holder.
        new YouthItems.CyberSneakersItem(
            net.minecraft.core.registries.BuiltInRegistries.ARMOR_MATERIAL.wrapAsHolder(CYBER_SNEAKERS_MAT),
            new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> STREAM_CAMERA = ITEMS.register("stream_camera", () ->
        new YouthItems.StreamCameraItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> NAZAR_BADGE = ITEMS.register("nazar_badge", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PHONE = ITEMS.register("phone", () -> new Phone(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> PHONE_GROWN_1 = ITEMS.register("phone_grown_1", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PHONE_GROWN_2 = ITEMS.register("phone_grown_2", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> PHONE_GROWN_3 = ITEMS.register("phone_grown_3", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SPARK = ITEMS.register("sugar_spark", () -> new OctopusSugar(25, 8, 0));
    public static final RegistryObject<Item> WAVE = ITEMS.register("sugar_wave", () -> new OctopusSugar(40, 15, 1));
    public static final RegistryObject<Item> BLACK = ITEMS.register("sugar_black", () -> new OctopusSugar(60, 25, 2));
    public static final RegistryObject<Item> NAZAR_POD = ITEMS.register("nazar_pod", () ->
        new NazarPod(new Item.Properties().stacksTo(1).durability(6)));
    public static final RegistryObject<Item> DANILA_POD = ITEMS.register("danila_pod", () ->
        new DanilaPod(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> SANDEVISTAN = ITEMS.register("sandevistan", () ->
        new SandevistanItem(new Item.Properties().stacksTo(1).fireResistant()));
    public static final RegistryObject<Item> SHAWARMA = ITEMS.register("shawarma", Shawarma::new);
    public static final RegistryObject<Item> BANANA = ITEMS.register("banana", Banana::new);
    public static final RegistryObject<Item> SURGE_PICKAXE = ITEMS.register("surge_pickaxe", () ->
        new PickaxeItem(Tiers.DIAMOND, new Item.Properties().attributes(PickaxeItem.createAttributes(Tiers.DIAMOND, 1, -2.8f))));
    public static final RegistryObject<Item> SURGE_AXE = ITEMS.register("surge_axe", () ->
        new AxeItem(Tiers.DIAMOND, new Item.Properties().attributes(AxeItem.createAttributes(Tiers.DIAMOND, 5f, -3f))));
    public static final RegistryObject<Item> SURGE_SHOVEL = ITEMS.register("surge_shovel", () ->
        new ShovelItem(Tiers.DIAMOND, new Item.Properties().attributes(ShovelItem.createAttributes(Tiers.DIAMOND, 1.5f, -3f))));
    public static final RegistryObject<Item> SURGE_HOE = ITEMS.register("surge_hoe", () ->
        new HoeItem(Tiers.DIAMOND, new Item.Properties().attributes(HoeItem.createAttributes(Tiers.DIAMOND, -3, 0f))));
    public static final RegistryObject<Item> SURGE_SWORD = ITEMS.register("surge_sword", () ->
        new SwordItem(Tiers.DIAMOND, new Item.Properties().attributes(SwordItem.createAttributes(Tiers.DIAMOND, 3, -2.4f))));
    public static final RegistryObject<Item> SURGE_NETHERITE_PICKAXE = ITEMS.register("surge_netherite_pickaxe", () ->
        new PickaxeItem(Tiers.NETHERITE, new Item.Properties().attributes(PickaxeItem.createAttributes(Tiers.NETHERITE, 1, -2.8f))));
    public static final RegistryObject<Item> SURGE_NETHERITE_AXE = ITEMS.register("surge_netherite_axe", () ->
        new AxeItem(Tiers.NETHERITE, new Item.Properties().attributes(AxeItem.createAttributes(Tiers.NETHERITE, 5f, -3f))));
    public static final RegistryObject<Item> SURGE_NETHERITE_SHOVEL = ITEMS.register("surge_netherite_shovel", () ->
        new ShovelItem(Tiers.NETHERITE, new Item.Properties().attributes(ShovelItem.createAttributes(Tiers.NETHERITE, 1.5f, -3f))));
    public static final RegistryObject<Item> SURGE_NETHERITE_SWORD = ITEMS.register("surge_netherite_sword", () ->
        new SwordItem(Tiers.NETHERITE, new Item.Properties().attributes(SwordItem.createAttributes(Tiers.NETHERITE, 3, -2.4f))));
    public static final RegistryObject<CreativeModeTab> ITEM_TAB = CREATIVE_TABS.register("items", () ->
        CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.dfcraft"))
            .icon(() -> new ItemStack(BANANA.get()))
            .displayItems((parameters, output) -> {
                for (Item item : userFacingCustomItems()) output.accept(item);
            }).build());
    private static final Map<UUID, ServerBossEvent> bars = new HashMap<>();
    private static final Map<UUID, ServerBossEvent> addictionBars = new HashMap<>();
    private final Map<UUID, WalkSample> walking = new HashMap<>();

    private record WalkSample(Level level, double x, double z) {}

    public DFcraft(FMLJavaModLoadingContext context) {
        PhoneNetwork.init();
        BLOCKS.register(context.getModEventBus());
        context.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        context.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC);
        ARMOR_MATERIALS.register(context.getModEventBus());
        ITEMS.register(context.getModEventBus());
        CREATIVE_TABS.register(context.getModEventBus());
        ENTITIES.register(context.getModEventBus());
        SandevistanService.EFFECTS.register(context.getModEventBus());
        context.getModEventBus().addListener(this::attributes);
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new PotassiumWidth());
        MinecraftForge.EVENT_BUS.register(new FatSystem());
        MinecraftForge.EVENT_BUS.register(new YouthSystems());
        MinecraftForge.EVENT_BUS.register(new GreyWorld());
        MinecraftForge.EVENT_BUS.register(new OreHistory());
        MinecraftForge.EVENT_BUS.register(new Surge());
        MinecraftForge.EVENT_BUS.register(new PhoneGrowth());
        MinecraftForge.EVENT_BUS.register(new PhoneLock());
        MinecraftForge.EVENT_BUS.register(new LipstickDomain());
        MinecraftForge.EVENT_BUS.register(new MomoTaxiService());
        MinecraftForge.EVENT_BUS.register(new KarinaService());
        MinecraftForge.EVENT_BUS.register(new FamilyService());
        MinecraftForge.EVENT_BUS.register(new MomoService());
        MinecraftForge.EVENT_BUS.register(new MamoService());
        MinecraftForge.EVENT_BUS.register(new NazarArena());
        MinecraftForge.EVENT_BUS.register(new MathTutorService());
        MinecraftForge.EVENT_BUS.register(new DanilaService());
        MinecraftForge.EVENT_BUS.register(new SandevistanService());
        MinecraftForge.EVENT_BUS.register(new SandevistanAbilities());
        MinecraftForge.EVENT_BUS.register(new MultiplayerVibeService());
        MinecraftForge.EVENT_BUS.register(new TestCommands());
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(DI.get(), Mob.createMobAttributes().build());
        event.put(NAZAR.get(), NazarEntity.attributes().build());
        event.put(MOMO_TAXI.get(), MomoTaxiEntity.attributes().build());
        event.put(KARINA.get(), KarinaEntity.attributes().build());
        event.put(MOMO.get(), KarinaEntity.attributes().build());
        event.put(SON.get(), SonEntity.attributes().build());
        event.put(MAMO.get(), MamoEntity.attributes().build());
        event.put(CYBER_SCOOTER.get(), CyberScooterEntity.attributes().build());
        event.put(SPORTS_CAR.get(), SportsCarEntity.attributes().build());
        event.put(MATH_TUTOR.get(), MathTutorEntity.attributes().build());
        event.put(DANILA.get(), DanilaEntity.attributes().build());
        event.put(SQUIRREL_MAN.get(), SquirrelManEntity.attributes().build());
    }

    static List<Item> userFacingCustomItems() {
        // Phone-growth entries are render-only overlays. Surge tools need owner data;
        // the legacy hoe has no phone option, so raw stacks are excluded as well.
        return List.of(NAZAR_BADGE.get(), PHONE.get(), SANDEVISTAN.get(),
            POWERBANK.get(), CHARGING_DOCK_ITEM.get(), DETOX_SAFE_ITEM.get(), HOLED_MELON_ITEM.get(),
            VODKA_HUSKY.get(),
            SPARK.get(), WAVE.get(), BLACK.get(), NAZAR_POD.get(), DANILA_POD.get(),
            SHAWARMA.get(), BANANA.get(), ENERGY_DRINK.get(),
            CYBER_SCOOTER_ITEM.get(), HYPE_CRATE.get(),
            CYBER_SNEAKERS.get(), STREAM_CAMERA.get());
    }

    static CompoundTag state(ServerPlayer p) {
        CompoundTag persistent = p.getPersistentData();
        if (!persistent.contains(DATA)) {
            CompoundTag tag = new CompoundTag();
            tag.putInt(DfKeys.DOPAMINE, 60);
            persistent.put(DATA, tag);
        }
        CompoundTag state = persistent.getCompound(DATA);
        StateSchema.ensure(state);
        NutritionSystem.initialize(state);
        mirrorHappinessToDopamine(state);
        return state;
    }

    static void message(ServerPlayer p, String text) {
        state(p).putString(DfKeys.PHONE_STATUS, text.length() > 500 ? text.substring(0, 500) : text);
    }

    private static Component button(String label, String action) {
        return Component.literal("[" + label + "] ").withStyle(s -> s.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/dfcraft " + action)));
    }

    static boolean hasPhone(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().items) if (stack.is(PHONE.get())) return true;
        return player.getOffhandItem().is(PHONE.get()) || player.containerMenu.getCarried().is(PHONE.get());
    }

    private static void menu(ServerPlayer p) {
        p.sendSystemMessage(Component.literal("Возьмите телефон в руку и нажмите ПКМ, чтобы открыть меню."));
    }

    private static int dopamineGainNumerator() {
        return (int) Math.round(ServerConfig.dopamineGainMultiplier() * RATE_SCALE);
    }

    private static int addictionGainNumerator() {
        return (int) Math.round(ServerConfig.addictionGainMultiplier() * RATE_SCALE);
    }

    private static void addAddiction(CompoundTag s, int amount) {
        if (amount <= 0) return;
        int current = Math.clamp(s.getInt(DfKeys.ADDICTION), 0, 100);
        int remainder = Math.clamp(s.getInt(DfKeys.ADDICTION_GAIN_REMAINDER), 0, RATE_SCALE - 1);
        long scaled = (long) amount * addictionGainNumerator() + remainder;
        int increase = (int) Math.min(100L, scaled / RATE_SCALE);
        int next = Math.min(100, current + increase);
        s.putInt(DfKeys.ADDICTION, next);
        s.putInt(DfKeys.ADDICTION_GAIN_REMAINDER, next >= 100 ? 0 : (int) (scaled % RATE_SCALE));
        // Keep clearing the unused fraction key left by older builds.
        s.putInt(DfKeys.ADDICTION_FRACTION, 0);
    }

    private static boolean happinessActive(CompoundTag state) {
        return Math.clamp(state.getInt(DfKeys.SUGAR_VISION_SECONDS), 0, HAPPINESS_BAR_MAX_SECONDS) > 0;
    }

    private static int happinessAsDopamine(CompoundTag state) {
        int seconds = Math.clamp(state.getInt(DfKeys.SUGAR_VISION_SECONDS), 0, HAPPINESS_BAR_MAX_SECONDS);
        return Math.clamp(Math.round(seconds * 100.0f / HAPPINESS_BAR_MAX_SECONDS), 0, 100);
    }

    private static void mirrorHappinessToDopamine(CompoundTag state) {
        if (!happinessActive(state)) return;
        state.putInt(DfKeys.DOPAMINE, happinessAsDopamine(state));
        state.putInt(DfKeys.DOPAMINE_DRAIN_SECONDS, 0);
        state.putBoolean(DfKeys.HAPPINESS_BAR_CONVERTED, false);
    }

    private static int addToleratedDopamine(CompoundTag s, String source, int requested) {
        return addToleratedDopamine(s, source, requested, dopamineGainNumerator(), RATE_SCALE);
    }

    private static int addToleratedDopamine(CompoundTag s, String source, int requested,
                                             int gainNumerator, int gainDenominator) {
        if (happinessActive(s)) {
            mirrorHappinessToDopamine(s);
            return 0;
        }
        if (s.getBoolean(DfKeys.FREEDOM) || requested <= 0 || gainNumerator <= 0 || gainDenominator <= 0) return 0;
        String toleranceKey = "dopamineTolerance_" + source;
        String lastUseKey = "dopamineToleranceLastUse_" + source;
        String remainderKey = "dopamineRewardRemainder_" + source;
        String remainderVersionKey = "dopamineRewardRemainderVersion_" + source;
        long now = System.currentTimeMillis();
        int sourceTolerance = Math.clamp(s.getInt(toleranceKey), 0, SOURCE_TOLERANCE_MAX);
        if (s.contains(lastUseKey)) {
            long elapsed = Math.max(0L, now - s.getLong(lastUseKey));
            int recovered = (int)Math.min(sourceTolerance, elapsed / SOURCE_TOLERANCE_RECOVERY_MS);
            sourceTolerance -= recovered;
        }
        int addiction = Math.clamp(s.getInt(DfKeys.ADDICTION), 0, 100);
        int remainder = Math.max(0, s.getInt(remainderKey));
        if (!s.getBoolean(remainderVersionKey)) {
            // Legacy remainders were recorded at denominator 10,000; scale them
            // when migrating to the new half-speed (denominator 20,000) reward.
            remainder *= gainDenominator;
            s.putBoolean(remainderVersionKey, true);
        }
        long denominator = 10_000L * gainDenominator;
        long scaledReward = (long)requested * gainNumerator * (100 - addiction) * (100 - sourceTolerance)
            + remainder;
        int requestedCredit = (int)(scaledReward / denominator);
        int nextRemainder = (int)(scaledReward % denominator);
        int dopamine = Math.clamp(s.getInt(DfKeys.DOPAMINE), 0, 100);
        int credited = Math.min(requestedCredit, 100 - dopamine);
        if (credited > 0) s.putInt(DfKeys.DOPAMINE, dopamine + credited);
        s.putInt(remainderKey, dopamine == 100 || credited < requestedCredit ? 0 : nextRemainder);
        s.putInt(toleranceKey, Math.min(SOURCE_TOLERANCE_MAX, sourceTolerance + SOURCE_TOLERANCE_PER_REWARD));
        s.putLong(lastUseKey, now);
        return credited;
    }

    /** YouTube grants half a base point for each full second watched, before tolerance. */
    private static int addYouTubeDopamine(CompoundTag s) {
        return addToleratedDopamine(s, "youtube", 1, 1, 2);
    }

    private record PodikReward(int dopamine, int addiction, int addictionTotal, boolean scalesActive) { }

    /** Apply half-speed dopamine (2.5x base) and 5/3 addiction growth, with separate tolerance per podik. */
    private static PodikReward applyPodikReward(CompoundTag s, String source, int dopamineBase, int addictionBase) {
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

    private static String podikRewardText(PodikReward reward) {
        if (!reward.scalesActive()) return "После «Свободы?» шкалы не меняются.";
        return "Дофамин +" + reward.dopamine() + "; зависимость +" + reward.addiction() + " п.п. (итого " +
            reward.addictionTotal() + "%). Восстановление замедлено вдвое на 5 минут игрового времени.";
    }

    private static void podikNotice(ServerPlayer player, String text) {
        podikNotice(player, Component.literal(text));
    }

    private static void podikNotice(ServerPlayer player, Component text) {
        player.displayClientMessage(text, false);
        player.sendSystemMessage(text.copy().withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static void reward(ServerPlayer p, int dopamine, int addiction, int cooldown, boolean octopus, String source) {
        CompoundTag s = state(p);
        int actual = (!s.getBoolean(DfKeys.FREEDOM) && (!s.getBoolean(DfKeys.DI_BARGAIN) || octopus))
            ? addToleratedDopamine(s, source, dopamine) : 0;
        addAddiction(s, addiction);
        s.putInt(DfKeys.COOLDOWN, cooldown);
        message(p, s.getBoolean(DfKeys.FREEDOM) || (s.getBoolean(DfKeys.DI_BARGAIN) && !octopus)
            ? "Приложение завершено без дофамина."
            : (long)actual * RATE_SCALE < (long)dopamine * dopamineGainNumerator()
                ? "Получен заряд с толерантностью: +" + actual
                : "Получен заряд: +" + actual);
    }

    private static void startSession(ServerPlayer p, String session, int duration) {
        CompoundTag s = state(p);
        CompoundTag sessions = s.getCompound(DfKeys.SESSIONS);
        if (sessions.contains(session)) { message(p, "Это приложение уже открыто."); return; }
        sessions.putInt(session, duration);
        s.put("sessions", sessions);
        String primary = s.getString(DfKeys.SESSION);
        if (primary.isEmpty() || primary.equals("spotify")) s.putString(DfKeys.SESSION, session);
        s.putInt(DfKeys.SESSION_TIMER, duration);
        if (session.equals("dota")) {
            s.putInt(DfKeys.DOTA_STEP, 0);
            s.putBoolean(DfKeys.DOTA_COMPLETED, false);
            s.putInt(DfKeys.DOTA_CHOICE, 0);
            message(p, "Выберите героя: ОГРМАГ или другого героя.");
        }
        if (!session.equals("dota")) message(p, "Приложение открыто. Осталось: " + duration + " с.");
    }

    private static void advanceSession(ServerPlayer p, CompoundTag s) {
        if (NazarArena.inside(p)) {
            boolean active = s.getBoolean(DfKeys.SPOTIFY_ACTIVE) || s.getBoolean(DfKeys.TIKTOK_FEED_ACTIVE) ||
                s.getBoolean(DfKeys.YOUTUBE_ACTIVE) || !s.getCompound(DfKeys.SESSIONS).getAllKeys().isEmpty();
            s.remove(DfKeys.SESSIONS);
            s.putString(DfKeys.SESSION, ""); s.putInt(DfKeys.SESSION_TIMER, 0);
            s.putBoolean(DfKeys.SPOTIFY_ACTIVE, false); s.putBoolean(DfKeys.SPOTIFY_PAUSED, false);
            s.putInt(DfKeys.SPOTIFY_LEASE, 0); s.putInt(DfKeys.LIPSTICK_LEASE, 0);
            LipstickDomain.release(p);
            stopTikTokFeed(s);
            stopYouTubePlayback(s);
            if (active) message(p, "Телефонные приложения отключены на время встречи.");
            return;
        }
        if (GreyWorld.inside(p)) {
            if (s.getBoolean(DfKeys.TIKTOK_FEED_ACTIVE)) {
                stopTikTokFeed(s);
                message(p, "Лента TikTok отключена в Сером мире.");
            }
            if (s.getBoolean(DfKeys.YOUTUBE_ACTIVE)) {
                stopYouTubePlayback(s);
                message(p, "Видео YouTube отключено в Сером мире.");
            }
        }
        CompoundTag sessions = s.getCompound(DfKeys.SESSIONS);
        String legacy = s.getString(DfKeys.SESSION);
        if (sessions.getAllKeys().isEmpty() && !legacy.isEmpty() && !legacy.equals("spotify")) {
            int legacyTimer = s.getInt(DfKeys.SESSION_TIMER);
            if (legacyTimer > 0) sessions.putInt(legacy, legacyTimer);
        }
        if (!hasPhone(p)) {
            boolean active = s.getBoolean(DfKeys.SPOTIFY_ACTIVE) || s.getBoolean(DfKeys.TIKTOK_FEED_ACTIVE) ||
                s.getBoolean(DfKeys.YOUTUBE_ACTIVE) || !s.getString(DfKeys.SESSION).isEmpty() ||
                !s.getCompound(DfKeys.SESSIONS).getAllKeys().isEmpty();
            s.putString(DfKeys.SESSION, "");
            s.putInt(DfKeys.SESSION_TIMER, 0);
            s.remove(DfKeys.SESSIONS);
            s.putBoolean(DfKeys.SPOTIFY_ACTIVE, false);
            s.putBoolean(DfKeys.SPOTIFY_PAUSED, false);
            s.putInt(DfKeys.SPOTIFY_LEASE, 0);
            s.putInt(DfKeys.LIPSTICK_LEASE, 0);
            LipstickDomain.release(p);
            stopTikTokFeed(s);
            stopYouTubePlayback(s);
            if (active) message(p, "Сеанс прерван: телефон больше не в инвентаре.");
            return;
        }
        advanceYouTubePlayback(p, s);
        String session = s.getString(DfKeys.SESSION);
        if (s.getBoolean(DfKeys.SPOTIFY_ACTIVE)) {
            if (GreyWorld.inside(p) || NazarArena.inside(p) || s.getBoolean(DfKeys.DI_BARGAIN) || s.getInt(DfKeys.SPOTIFY_LEASE) <= 0) {
                s.putBoolean(DfKeys.SPOTIFY_ACTIVE, false); s.putBoolean(DfKeys.SPOTIFY_PAUSED, false);
                s.putString(DfKeys.SESSION, "");
                s.putInt(DfKeys.SPOTIFY_LEASE, 0); s.putInt(DfKeys.LIPSTICK_LEASE, 0);
                LipstickDomain.release(p);
                message(p, "Музыка остановлена.");
            } else if (!s.getBoolean(DfKeys.SPOTIFY_PAUSED)) {
                s.putInt(DfKeys.SPOTIFY_LEASE, s.getInt(DfKeys.SPOTIFY_LEASE) - 1);
                int time = s.getInt(DfKeys.SPOTIFY_TIMER) + 1;
                if (time >= 10) {
                    time = 0;
                    if (!s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.DI_BARGAIN))
                        addToleratedDopamine(s, "spotify", 1);
                    addAddiction(s, 3);
                }
                s.putInt(DfKeys.SPOTIFY_TIMER, time);
            }
        }
        for (String key : new java.util.ArrayList<>(sessions.getAllKeys())) {
            int remaining = sessions.getInt(key) - 1;
            if (remaining > 0) {
                sessions.putInt(key, remaining);
                continue;
            }
            sessions.remove(key);
            finishSession(p, s, key);
        }
        s.put("sessions", sessions);
        if (!sessions.getAllKeys().isEmpty()) {
            String next = sessions.getAllKeys().iterator().next();
            s.putString(DfKeys.SESSION, next);
            s.putInt(DfKeys.SESSION_TIMER, sessions.getInt(next));
        } else if (s.getBoolean(DfKeys.SPOTIFY_ACTIVE)) {
            s.putString(DfKeys.SESSION, "spotify");
            s.putInt(DfKeys.SESSION_TIMER, s.getInt(DfKeys.SPOTIFY_TIMER));
        } else {
            s.putString(DfKeys.SESSION, "");
            s.putInt(DfKeys.SESSION_TIMER, 0);
        }
    }

    private static void finishSession(ServerPlayer p, CompoundTag s, String session) {
        if (session.equals("dota") && s.getInt(DfKeys.DOTA_STAGE) < 4) {
            s.putInt(DfKeys.DOTA_STAGE, 4);
            s.putBoolean(DfKeys.DOTA_COMPLETED, false);
            s.putString(DfKeys.DOTA_LOG, "Время катки вышло.");
            message(p, "Мини-матч завершился без награды: раунды не пройдены.");
            return;
        }
        switch (session) {
            case "tiktok" -> message(p, "Просмотр без завершённого видео не засчитан.");
            case "youtube" -> { /* Retire the old fixed-timer reward for saved sessions. */ }
            case "dota" -> { /* Handled interactively at stage 4. */ }
            case "octopus" -> reward(p, 15, 4, 25, true, "octopus");
            case "adult" -> reward(p, 18, 5, 30, false, "adult");
            default -> { }
        }
    }

    private static void beginTikTokVideo(ServerPlayer p, CompoundTag s, String durationText) {
        if (NazarArena.inside(p) || GreyWorld.inside(p) || !hasPhone(p)) {
            message(p, "TikTok сейчас недоступен.");
            return;
        }
        s.putBoolean(DfKeys.TIKTOK_FEED_ACTIVE, true);
        if (s.getInt(DfKeys.VIEWS) >= TIKTOK_MAX_VIEWS) {
            stopTikTokFeed(s);
            message(p, "Лента больше не радует. Проверьте сообщения OCTOPUS.");
            return;
        }
        long duration;
        try {
            duration = Long.parseLong(durationText);
        } catch (NumberFormatException exception) {
            message(p, "Не удалось проверить длительность видео.");
            return;
        }
        if (duration < TIKTOK_MIN_VIDEO_MS || duration > TIKTOK_MAX_VIDEO_MS) {
            message(p, "Длительность видео вне допустимого диапазона.");
            return;
        }
        clearTikTokVideo(s);
        s.putLong(DfKeys.TIKTOK_VIDEO_STARTED_AT, System.currentTimeMillis());
        s.putLong(DfKeys.TIKTOK_VIDEO_DURATION_MS, duration);
        s.putBoolean(DfKeys.TIKTOK_VIDEO_IN_PROGRESS, true);
        message(p, "Видео TikTok воспроизводится.");
    }

    private static void completeTikTokVideo(ServerPlayer p, CompoundTag s) {
        if (!s.getBoolean(DfKeys.TIKTOK_FEED_ACTIVE) || !s.getBoolean(DfKeys.TIKTOK_VIDEO_IN_PROGRESS)) {
            message(p, "Нет активного просмотра для награды.");
            return;
        }
        long duration = s.getLong(DfKeys.TIKTOK_VIDEO_DURATION_MS);
        long elapsed = Math.max(0L, System.currentTimeMillis() - s.getLong(DfKeys.TIKTOK_VIDEO_STARTED_AT));
        clearTikTokVideo(s);
        long maxAllowed = Math.max(duration * 3L, duration + TIKTOK_COMPLETION_MAX_EXTRA_MS);
        if (duration < TIKTOK_MIN_VIDEO_MS || duration > TIKTOK_MAX_VIDEO_MS ||
            elapsed + TIKTOK_COMPLETION_GRACE_MS < duration || elapsed > maxAllowed) {
            message(p, "Видео не было просмотрено до конца. Награды нет.");
            return;
        }
        if (s.getInt(DfKeys.VIEWS) >= TIKTOK_MAX_VIEWS) {
            s.putBoolean(DfKeys.TIKTOK_FEED_ACTIVE, false);
            message(p, "Лента больше не радует. Проверьте сообщения OCTOPUS.");
            return;
        }

        int views = s.getInt(DfKeys.VIEWS) + 1;
        s.putInt(DfKeys.VIEWS, views);
        reward(p, 8, 2, 10, false, "tiktok");
        YouthSystems.addHypeCoins(p, 8);
        if (views >= TIKTOK_MAX_VIEWS) {
            s.putBoolean(DfKeys.TIKTOK_FEED_ACTIVE, false);
            storyOctopus(p, "Лента больше не радует? Ты привык к прежним впечатлениям. У нас есть кое-что интереснее — загляни в магазин.");
        }
    }

    private static void clearTikTokVideo(CompoundTag s) {
        s.putBoolean(DfKeys.TIKTOK_VIDEO_IN_PROGRESS, false);
        s.putLong(DfKeys.TIKTOK_VIDEO_STARTED_AT, 0L);
        s.putLong(DfKeys.TIKTOK_VIDEO_DURATION_MS, 0L);
    }

    private static void stopTikTokFeed(CompoundTag s) {
        s.putBoolean(DfKeys.TIKTOK_FEED_ACTIVE, false);
        clearTikTokVideo(s);
    }

    private static void startYouTubePlayback(ServerPlayer p, CompoundTag s) {
        if (!hasPhone(p)) {
            message(p, "Для YouTube нужен телефон в инвентаре.");
            return;
        }
        if (NazarArena.inside(p) || GreyWorld.inside(p)) {
            message(p, "YouTube отключён в этой зоне.");
            return;
        }
        CompoundTag sessions = s.getCompound(DfKeys.SESSIONS);
        sessions.remove(DfKeys.YOUTUBE);
        s.put("sessions", sessions);
        if (s.getString(DfKeys.SESSION).equals("youtube")) {
            s.putString(DfKeys.SESSION, "");
            s.putInt(DfKeys.SESSION_TIMER, 0);
        }
        clearYouTubeVideo(s);
        s.putBoolean(DfKeys.YOUTUBE_PAUSED, false);
        s.putLong(DfKeys.YOUTUBE_PAUSED_AT_MS, 0L);
        s.putBoolean(DfKeys.YOUTUBE_ACTIVE, true);
        message(p, "YouTube открыт. Начисляется до +0,5 базового дофамина в секунду и Хайпкоины.");
    }

    private static void beginYouTubeVideo(ServerPlayer p, CompoundTag s, String durationText) {
        if (!hasPhone(p) || NazarArena.inside(p) || GreyWorld.inside(p)) {
            message(p, "YouTube недоступен в этой зоне.");
            return;
        }
        s.putBoolean(DfKeys.YOUTUBE_ACTIVE, true);
        long duration;
        try {
            duration = Long.parseLong(durationText);
        } catch (NumberFormatException exception) {
            message(p, "Не удалось проверить длительность видео YouTube.");
            return;
        }
        if (duration < TIKTOK_MIN_VIDEO_MS || duration > TIKTOK_MAX_VIDEO_MS) {
            message(p, "Длительность видео YouTube вне допустимого диапазона.");
            return;
        }
        clearYouTubeVideo(s);
        s.putBoolean(DfKeys.YOUTUBE_PAUSED, false);
        s.putLong(DfKeys.YOUTUBE_PAUSED_AT_MS, 0L);
        s.putLong(DfKeys.YOUTUBE_VIDEO_STARTED_AT, System.currentTimeMillis());
        s.putLong(DfKeys.YOUTUBE_VIDEO_DURATION_MS, duration);
        s.putInt(DfKeys.YOUTUBE_VIDEO_REWARDED_SECONDS, 0);
        s.putBoolean(DfKeys.YOUTUBE_VIDEO_IN_PROGRESS, true);
        message(p, "Видео YouTube воспроизводится.");
    }

    private static void advanceYouTubePlayback(ServerPlayer p, CompoundTag s) {
        if (!s.getBoolean(DfKeys.YOUTUBE_ACTIVE) || !s.getBoolean(DfKeys.YOUTUBE_VIDEO_IN_PROGRESS) || s.getBoolean(DfKeys.YOUTUBE_PAUSED)) return;
        long duration = s.getLong(DfKeys.YOUTUBE_VIDEO_DURATION_MS);
        long startedAt = s.getLong(DfKeys.YOUTUBE_VIDEO_STARTED_AT);
        if (duration < TIKTOK_MIN_VIDEO_MS || duration > TIKTOK_MAX_VIDEO_MS || startedAt <= 0) {
            clearYouTubeVideo(s);
            message(p, "Сеанс YouTube сброшен: длительность видео не прошла проверку.");
            return;
        }
        long elapsed = Math.max(0L, System.currentTimeMillis() - startedAt);
        int fullSeconds = (int)Math.min(duration / 1_000L, elapsed / 1_000L);
        int maximumSeconds = (int)(duration / 1_000L);
        int rewardedSeconds = Math.clamp(s.getInt(DfKeys.YOUTUBE_VIDEO_REWARDED_SECONDS), 0, maximumSeconds);
        while (rewardedSeconds < fullSeconds) {
            if (!s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.DI_BARGAIN))
                addYouTubeDopamine(s);
            rewardedSeconds++;
        }
        s.putInt(DfKeys.YOUTUBE_VIDEO_REWARDED_SECONDS, rewardedSeconds);
    }

    private static void completeYouTubeVideo(ServerPlayer p, CompoundTag s) {
        if (!s.getBoolean(DfKeys.YOUTUBE_ACTIVE) || !s.getBoolean(DfKeys.YOUTUBE_VIDEO_IN_PROGRESS)) {
            message(p, "Нет активного видео YouTube для завершения.");
            return;
        }
        if (!hasPhone(p) || NazarArena.inside(p) || GreyWorld.inside(p)) {
            stopYouTubePlayback(s);
            message(p, "Просмотр YouTube прерван вне допустимых условий.");
            return;
        }
        if (s.getBoolean(DfKeys.YOUTUBE_PAUSED)) {
            long pausedAt = s.getLong(DfKeys.YOUTUBE_PAUSED_AT_MS);
            if (pausedAt > 0) {
                long shift = Math.max(0L, System.currentTimeMillis() - pausedAt);
                s.putLong(DfKeys.YOUTUBE_VIDEO_STARTED_AT, s.getLong(DfKeys.YOUTUBE_VIDEO_STARTED_AT) + shift);
            }
            s.putBoolean(DfKeys.YOUTUBE_PAUSED, false);
            s.putLong(DfKeys.YOUTUBE_PAUSED_AT_MS, 0L);
        }
        long duration = s.getLong(DfKeys.YOUTUBE_VIDEO_DURATION_MS);
        long elapsed = Math.max(0L, System.currentTimeMillis() - s.getLong(DfKeys.YOUTUBE_VIDEO_STARTED_AT));
        long maxAllowed = Math.max(duration * 3L, duration + TIKTOK_COMPLETION_MAX_EXTRA_MS);
        boolean complete = duration >= TIKTOK_MIN_VIDEO_MS && duration <= TIKTOK_MAX_VIDEO_MS &&
            elapsed + TIKTOK_COMPLETION_GRACE_MS >= duration && elapsed <= maxAllowed;
        if (complete) advanceYouTubePlayback(p, s);
        clearYouTubeVideo(s);
        if (!complete) {
            message(p, "Видео YouTube не было просмотрено до конца. Новая награда не начислена.");
            return;
        }
        if (!s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.DI_BARGAIN)) {
            addToleratedDopamine(s, "youtube", 3);
        }
        YouthSystems.addHypeCoins(p, 12);
        message(p, "Видео YouTube досмотрено! +12 Хайпкоинов.");
    }

    private static void clearYouTubeVideo(CompoundTag s) {
        s.putBoolean(DfKeys.YOUTUBE_VIDEO_IN_PROGRESS, false);
        s.putLong(DfKeys.YOUTUBE_VIDEO_STARTED_AT, 0L);
        s.putLong(DfKeys.YOUTUBE_VIDEO_DURATION_MS, 0L);
        s.putInt(DfKeys.YOUTUBE_VIDEO_REWARDED_SECONDS, 0);
        s.putBoolean(DfKeys.YOUTUBE_PAUSED, false);
        s.putLong(DfKeys.YOUTUBE_PAUSED_AT_MS, 0L);
    }

    private static void stopYouTubePlayback(CompoundTag s) {
        s.putBoolean(DfKeys.YOUTUBE_ACTIVE, false);
        s.putBoolean(DfKeys.YOUTUBE_CLIP_STARTED, false);
        clearYouTubeVideo(s);
    }

    private static void startOrResumeDota(ServerPlayer p, CompoundTag s, boolean forceNew) {
        if (forceNew || (!s.getCompound(DfKeys.SESSIONS).contains(DfKeys.DOTA) && s.getInt(DfKeys.DOTA_STAGE) >= 4)) {
            s.putInt(DfKeys.DOTA_STAGE, 0);
            s.putString(DfKeys.DOTA_HERO, "");
            s.putInt(DfKeys.DOTA_GOLD, 600);
            s.putString(DfKeys.DOTA_ITEM, "");
            s.putString(DfKeys.DOTA_LOG, "Драфт: выберите героя!");
            s.putBoolean(DfKeys.DOTA_COMPLETED, false);
            s.putInt(DfKeys.DOTA_STEP, 0);
            s.putInt(DfKeys.DOTA_CHOICE, 0);
            CompoundTag sessions = s.getCompound(DfKeys.SESSIONS);
            sessions.putInt(DfKeys.DOTA, 90);
            s.put("sessions", sessions);
            s.putString(DfKeys.SESSION, "dota");
            s.putInt(DfKeys.SESSION_TIMER, 90);
            if (!s.contains(DfKeys.DOTA_MMR)) s.putInt(DfKeys.DOTA_MMR, 1000);
            message(p, "Катка началась! Выберите героя.");
            return;
        }
        if (!s.getCompound(DfKeys.SESSIONS).contains(DfKeys.DOTA) && s.getInt(DfKeys.DOTA_STAGE) == 0) {
            CompoundTag sessions = s.getCompound(DfKeys.SESSIONS);
            sessions.putInt(DfKeys.DOTA, 90);
            s.put("sessions", sessions);
            s.putString(DfKeys.SESSION, "dota");
            s.putInt(DfKeys.SESSION_TIMER, 90);
            s.putInt(DfKeys.DOTA_GOLD, 600);
            s.putString(DfKeys.DOTA_LOG, "Драфт: выберите героя!");
            if (!s.contains(DfKeys.DOTA_MMR)) s.putInt(DfKeys.DOTA_MMR, 1000);
        }
    }

    private static void handleDotaAction(ServerPlayer p, CompoundTag s, String action) {
        if (action.equals("dota_new")) { startOrResumeDota(p, s, true); return; }
        if (action.equals("dota_replay")) {
            PhoneNetwork.cueDotaVideo(p, java.util.concurrent.ThreadLocalRandom.current().nextInt(2));
            return;
        }
        int stage = s.getInt(DfKeys.DOTA_STAGE);
        if (stage == 0) {
            String hero = switch (action) {
                case "dota_pick_ogrmag", "dota_ogrmag" -> "ОГРМАГ";
                case "dota_pick_pudge", "dota_other", "dota_mag", "dota_archer" -> "Пудж";
                case "dota_pick_sf" -> "Shadow Fiend";
                case "dota_pick_invoker" -> "Инвокер";
                default -> "";
            };
            if (hero.isEmpty()) return;
            s.putString(DfKeys.DOTA_HERO, hero);
            s.putInt(DfKeys.DOTA_CHOICE, hero.equals("ОГРМАГ") ? 0 : 1);
            s.putInt(DfKeys.DOTA_STAGE, 1);
            s.putInt(DfKeys.DOTA_STEP, 1);
            s.putString(DfKeys.DOTA_LOG, hero + " пикнут! Выберите тактику на лайне.");
            p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.3f, 1.2f);
            message(p, "Герой: " + hero + ". Выберите тактику лайнинга.");
            return;
        }
        if (stage == 1) {
            int gold = s.getInt(DfKeys.DOTA_GOLD);
            int bonus = switch (action) {
                case "dota_lane_farm" -> 650;
                case "dota_lane_gank" -> p.getRandom().nextFloat() < 0.7f ? 900 : 350;
                case "dota_lane_stack" -> 800;
                default -> 0;
            };
            if (bonus == 0) return;
            boolean multicast = s.getString(DfKeys.DOTA_HERO).equals("ОГРМАГ") && p.getRandom().nextFloat() < 0.4f;
            if (multicast) bonus *= 2;
            s.putInt(DfKeys.DOTA_GOLD, gold + bonus);
            s.putInt(DfKeys.DOTA_STAGE, 2);
            s.putInt(DfKeys.DOTA_STEP, 2);
            String note = multicast ? "МУЛЬТИКАСТ x2! +" + bonus + "g" : "Фарм принес +" + bonus + "g";
            s.putString(DfKeys.DOTA_LOG, note + ". Выберите ключевой слот!");
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.4f, multicast ? 1.5f : 1.1f);
            message(p, note);
            return;
        }
        if (stage == 2) {
            String item = switch (action) {
                case "dota_buy_midas" -> "Мидас";
                case "dota_buy_aghs" -> "Аганим";
                case "dota_buy_blink" -> "Блинк";
                default -> "";
            };
            if (item.isEmpty()) return;
            s.putString(DfKeys.DOTA_ITEM, item);
            s.putInt(DfKeys.DOTA_STAGE, 3);
            s.putInt(DfKeys.DOTA_STEP, 3);
            s.putString(DfKeys.DOTA_LOG, "Куплен " + item + "! Решающий тимфайт у трона!");
            p.playNotifySound(SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.3f, 1.4f);
            message(p, "Слот собран: " + item + ". Начинайте тимфайт!");
            return;
        }
        if (stage == 3) {
            int winChance = 58;
            if (s.getString(DfKeys.DOTA_HERO).equals("ОГРМАГ")) winChance += 18;
            if (s.getInt(DfKeys.DOTA_GOLD) >= 1400) winChance += 10;
            if (s.getString(DfKeys.DOTA_ITEM).equals("Аганим")) winChance += 8;
            if (action.equals("dota_fight_ult")) winChance += 6;
            boolean win = p.getRandom().nextInt(100) < Math.min(94, winChance);

            CompoundTag sessions = s.getCompound(DfKeys.SESSIONS);
            sessions.remove(DfKeys.DOTA);
            s.put("sessions", sessions);
            if (s.getString(DfKeys.SESSION).equals("dota")) {
                s.putString(DfKeys.SESSION, "");
                s.putInt(DfKeys.SESSION_TIMER, 0);
            }
            s.putInt(DfKeys.DOTA_STAGE, 4);
            s.putInt(DfKeys.DOTA_STEP, 4);
            int mmr = s.contains(DfKeys.DOTA_MMR) ? s.getInt(DfKeys.DOTA_MMR) : 1000;
            if (win) {
                int mmrGain = s.getString(DfKeys.DOTA_ITEM).equals("Мидас") ? 35 : 30;
                s.putInt(DfKeys.DOTA_MMR, mmr + mmrGain);
                s.putBoolean(DfKeys.DOTA_COMPLETED, true);
                reward(p, 24, 4, 25, false, "dota");
                YouthSystems.addHypeCoins(p, 40);
                if (p.level() instanceof ServerLevel srv)
                    net.minecraft.world.entity.ExperienceOrb.award(srv, p.position(), 40);
                s.putString(DfKeys.DOTA_LOG, "ПОБЕДА! +" + mmrGain + " MMR · +40 HC");
                p.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.6f, 1.15f);
                message(p, "GG WP! Трон врага пал! +" + mmrGain + " MMR и +40 HC.");
            } else {
                int nextMmr = Math.max(0, mmr - 15);
                s.putInt(DfKeys.DOTA_MMR, nextMmr);
                s.putBoolean(DfKeys.DOTA_COMPLETED, false);
                s.putInt(DfKeys.DOPAMINE, Math.max(0, s.getInt(DfKeys.DOPAMINE) - 5));
                p.hurt(p.damageSources().generic(), 2.0f);
                s.putString(DfKeys.DOTA_LOG, "ПОРАЖЕНИЕ −15 MMR. Не тильтуй!");
                p.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.6f, 0.9f);
                message(p, "Трон упал: −15 MMR, −5 дофамина.");
            }
        }
    }

    private static void doubleWhopperLine(CompoundTag state, String line) {
        String history = state.getString(DfKeys.DOUBLE_WHOPPER_CHAT) + line + "\n";
        while (history.length() > 1800 && history.indexOf('\n') >= 0)
            history = history.substring(history.indexOf('\n') + 1);
        state.putString(DfKeys.DOUBLE_WHOPPER_CHAT, history);
    }

    static void taxiReply(ServerPlayer player, String text) {
        CompoundTag s = state(player);
        doubleWhopperLine(s, "Момо такси: " + text);
        message(player, text);
        player.sendSystemMessage(Component.literal("Момо такси: " + text).withStyle(ChatFormatting.LIGHT_PURPLE));
        PhoneNetwork.sync(player);
    }

    /** The group replaces submitted text; repeated attempts during cooldown trigger a temporary group mute. */
    static int doubleWhopperChat(ServerPlayer sender, String text) {
        if (GreyWorld.inside(sender) || NazarArena.inside(sender)) {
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
                sender.sendSystemMessage(Component.literal("Мьют в группе «дабл воперр» на 10 минут: 8 попыток за 30 секунд.")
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

    private static void octopusLine(CompoundTag s, String line) {
        String history = s.getString(DfKeys.OCTOPUS_CHAT) + line + "\n";
        while (history.length() > 1800 && history.indexOf('\n') >= 0)
            history = history.substring(history.indexOf('\n') + 1);
        s.putString(DfKeys.OCTOPUS_CHAT, history);
    }

    /** Deliver story messages privately and retain them in the phone conversation. */
    static void storyOctopus(ServerPlayer p, String text) {
        octopusLine(state(p), "OCTOPUS: " + text);
        p.sendSystemMessage(Component.literal("OCTOPUS: ").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
            .append(Component.literal(text).withStyle(ChatFormatting.RESET)));
        p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, .25f, 1.4f);
    }

    /** A private scripted conversation; not a player-to-player broadcast or a command. */
    static int octopusChat(ServerPlayer p, String text) {
        if (GreyWorld.inside(p) || NazarArena.inside(p) || !hasPhone(p)) {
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

    static int action(ServerPlayer p, String action) {
        return action(p, action, "");
    }

    static int action(ServerPlayer p, String action, String text) {
        if (GreyWorld.inside(p) || NazarArena.inside(p)) { message(p, "Телефон здесь не работает."); return 0; }
        if (action.equals("karina_signal")) return signalKarinaForProtein(p);
        if (!hasPhone(p)) { message(p, "Нужен телефон в инвентаре."); return 0; }
        CompoundTag s = state(p);
        if (!PhoneBatteryService.hasPower(p) && !action.equals("dismiss_status") && !action.equals("cancel") && !action.startsWith("admin_")) {
            message(p, "Телефон разряжен (0%). Используйте Пауэрбанк или Док-станцию.");
            return 0;
        }
        if (action.startsWith("admin_")) {
            if (!OwnerAccess.allowed(p.createCommandSourceStack())) {
                message(p, "Нет доступа к управлению.");
                return 0;
            }
            if (action.equals("admin_reset")) return TestCommands.resetTimers(p.createCommandSourceStack(), p);
            String key = action.startsWith("admin_dopamine_") ? "dopamine" :
                action.startsWith("admin_addiction_") ? "addiction" :
                action.startsWith("admin_views_") ? "views" : "";
            if (!key.isEmpty() && (action.endsWith("_up") || action.endsWith("_down")))
                return TestCommands.value(p.createCommandSourceStack(), p, key, action.endsWith("_up") ? 10 : -10, true);
            return 0;
        }
        switch (action) {
            case "menu" -> menu(p);
            case "cancel" -> {
                // Legacy UI clients may still send this when a phone screen closes.
                // Closing a menu is navigation, not a request to stop background apps.
                s.putBoolean(DfKeys.CONFIRM, false);
                s.putInt(DfKeys.ORDER_CONFIRM, 0);
                s.putInt(DfKeys.SUGAR_CONFIRM_TIMER, 0);
            }
            case "dismiss_status" -> s.putString(DfKeys.PHONE_STATUS, "");
            case "spotify_start" -> {
                if (s.getBoolean(DfKeys.DI_BARGAIN)) { message(p, "Музыка больше не играет."); break; }
                s.putBoolean(DfKeys.SPOTIFY_ACTIVE, true);
                s.putString(DfKeys.SESSION, "spotify"); s.putInt(DfKeys.SESSION_TIMER, s.getInt(DfKeys.SPOTIFY_TIMER)); s.putInt(DfKeys.SPOTIFY_LEASE, 20); s.putBoolean(DfKeys.SPOTIFY_PAUSED, false);
                message(p, "Музыка включена. Зависимость растёт быстрее.");
            }
            case "spotify_pause" -> {
                if (s.getBoolean(DfKeys.SPOTIFY_ACTIVE)) {
                    s.putBoolean(DfKeys.SPOTIFY_PAUSED, true); s.putInt(DfKeys.LIPSTICK_LEASE, 0);
                    LipstickDomain.release(p);
                    message(p, "Музыка на паузе.");
                }
            }
            case "spotify_resume" -> {
                if (s.getBoolean(DfKeys.SPOTIFY_ACTIVE) && s.getBoolean(DfKeys.SPOTIFY_PAUSED)) {
                    s.putBoolean(DfKeys.SPOTIFY_PAUSED, false); s.putInt(DfKeys.SPOTIFY_LEASE, 20);
                    message(p, "Музыка продолжена.");
                }
            }
            case "lipstick_resume" -> {
                if (s.getBoolean(DfKeys.SPOTIFY_ACTIVE) && !s.getBoolean(DfKeys.SPOTIFY_PAUSED)) {
                    s.putInt(DfKeys.LIPSTICK_LEASE, 15); s.putInt(DfKeys.SPOTIFY_LEASE, 20);
                    LipstickDomain.start(p);
                    p.sendSystemMessage(Component.literal("LIPSTICK: праздничные эффекты возобновлены."));
                }
            }
            case "lipstick_start" -> {
                if (!s.getBoolean(DfKeys.SPOTIFY_ACTIVE) || s.getBoolean(DfKeys.SPOTIFY_PAUSED)) break;
                s.putInt(DfKeys.LIPSTICK_LEASE, 15); s.putInt(DfKeys.SPOTIFY_LEASE, 20);
                LipstickDomain.start(p);
                lipstickFireworks(p);
                p.sendSystemMessage(Component.literal("LIPSTICK: включены праздничные эффекты."));
                if (s.getInt(DfKeys.LIPSTICK_COOLDOWN) <= 0) {
                    s.putInt(DfKeys.LIPSTICK_COOLDOWN, 180);
                    if (!s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.DI_BARGAIN))
                        addToleratedDopamine(s, "lipstick", 5);
                    addAddiction(s, 8);
                    message(p, "LIPSTICK: праздничный заряд! Зависимость тоже усилилась.");
                }
            }
            case "lipstick_heartbeat" -> {
                if (s.getBoolean(DfKeys.SPOTIFY_ACTIVE) && !s.getBoolean(DfKeys.SPOTIFY_PAUSED) && s.getInt(DfKeys.LIPSTICK_LEASE) > 0) {
                    s.putInt(DfKeys.LIPSTICK_LEASE, 15); s.putInt(DfKeys.SPOTIFY_LEASE, 20);
                    LipstickDomain.start(p);
                }
            }
            case "spotify_track_normal" -> {
                if (s.getBoolean(DfKeys.SPOTIFY_ACTIVE)) {
                    s.putInt(DfKeys.LIPSTICK_LEASE, 0); s.putInt(DfKeys.SPOTIFY_LEASE, 20);
                    LipstickDomain.release(p);
                }
            }
            case "spotify_heartbeat" -> {
                if (s.getBoolean(DfKeys.SPOTIFY_ACTIVE) && !s.getBoolean(DfKeys.SPOTIFY_PAUSED)) s.putInt(DfKeys.SPOTIFY_LEASE, 20);
            }
            case "spotify_stop" -> {
                if (s.getBoolean(DfKeys.SPOTIFY_ACTIVE)) {
                    s.putBoolean(DfKeys.SPOTIFY_ACTIVE, false);
                    s.putString(DfKeys.SESSION, ""); s.putInt(DfKeys.SESSION_TIMER, 0); s.putInt(DfKeys.SPOTIFY_LEASE, 0); s.putInt(DfKeys.LIPSTICK_LEASE, 0);
                    s.putBoolean(DfKeys.SPOTIFY_PAUSED, false);
                    LipstickDomain.release(p);
                    CompoundTag sessions = s.getCompound(DfKeys.SESSIONS);
                    if (!sessions.getAllKeys().isEmpty()) {
                        String next = sessions.getAllKeys().iterator().next();
                        s.putString(DfKeys.SESSION, next);
                        s.putInt(DfKeys.SESSION_TIMER, sessions.getInt(next));
                    }
                    message(p, "Музыка остановлена.");
                }
            }
            case "tiktok" -> {
                if (s.getInt(DfKeys.VIEWS) >= TIKTOK_MAX_VIEWS) {
                    stopTikTokFeed(s);
                    message(p, "Лента больше не радует. Проверьте сообщения OCTOPUS.");
                    break;
                }
                stopTikTokFeed(s);
                s.putBoolean(DfKeys.TIKTOK_FEED_ACTIVE, true);
                message(p, "Лента TikTok открыта. Награда начисляется после полного просмотра ролика.");
            }
            case "tiktok_video_begin" -> beginTikTokVideo(p, s, text);
            case "tiktok_video_complete" -> completeTikTokVideo(p, s);
            case "tiktok_video_abort" -> {
                boolean wasInProgress = s.getBoolean(DfKeys.TIKTOK_VIDEO_IN_PROGRESS);
                clearTikTokVideo(s);
                if (wasInProgress) message(p, "Ролик пропущен без награды.");
            }
            case "tiktok_video_stop" -> {
                boolean wasActive = s.getBoolean(DfKeys.TIKTOK_FEED_ACTIVE);
                stopTikTokFeed(s);
                if (wasActive) message(p, "Лента TikTok закрыта без награды за незавершённый ролик.");
            }
            case "tiktok_like" -> {
                long now = System.currentTimeMillis();
                if (s.getLong(DfKeys.TIKTOK_LIKE_READY_AT) <= now) {
                    s.putLong(DfKeys.TIKTOK_LIKE_READY_AT, now + 2_000L);
                    s.putInt(DfKeys.TIKTOK_LIKES, s.getInt(DfKeys.TIKTOK_LIKES) + 1);
                    YouthSystems.addHypeCoins(p, 2);
                    if (p.level() instanceof ServerLevel srv) {
                        srv.sendParticles(ParticleTypes.HEART, p.getX(), p.getY() + 1.5, p.getZ(), 5, 0.3, 0.3, 0.3, 0.02);
                    }
                    p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.35f, 1.55f);
                    message(p, "♥ Лайк! +2 Хайпкоина.");
                }
            }
            case "youtube" -> startYouTubePlayback(p, s);
            case "youtube_video_begin" -> beginYouTubeVideo(p, s, text);
            case "youtube_video_complete" -> completeYouTubeVideo(p, s);
            case "youtube_pause" -> {
                if (s.getBoolean(DfKeys.YOUTUBE_ACTIVE) && s.getBoolean(DfKeys.YOUTUBE_VIDEO_IN_PROGRESS) && !s.getBoolean(DfKeys.YOUTUBE_PAUSED)) {
                    advanceYouTubePlayback(p, s);
                    s.putBoolean(DfKeys.YOUTUBE_PAUSED, true);
                    s.putLong(DfKeys.YOUTUBE_PAUSED_AT_MS, System.currentTimeMillis());
                }
            }
            case "youtube_resume" -> {
                if (s.getBoolean(DfKeys.YOUTUBE_ACTIVE) && s.getBoolean(DfKeys.YOUTUBE_VIDEO_IN_PROGRESS) && s.getBoolean(DfKeys.YOUTUBE_PAUSED)) {
                    long pausedAt = s.getLong(DfKeys.YOUTUBE_PAUSED_AT_MS);
                    if (pausedAt > 0) {
                        long shift = Math.max(0L, System.currentTimeMillis() - pausedAt);
                        s.putLong(DfKeys.YOUTUBE_VIDEO_STARTED_AT, s.getLong(DfKeys.YOUTUBE_VIDEO_STARTED_AT) + shift);
                    }
                    s.putBoolean(DfKeys.YOUTUBE_PAUSED, false);
                    s.putLong(DfKeys.YOUTUBE_PAUSED_AT_MS, 0L);
                }
            }
            case "youtube_video_abort" -> {
                boolean wasInProgress = s.getBoolean(DfKeys.YOUTUBE_VIDEO_IN_PROGRESS);
                if (wasInProgress && hasPhone(p) && !NazarArena.inside(p) && !GreyWorld.inside(p))
                    advanceYouTubePlayback(p, s);
                clearYouTubeVideo(s);
                if (wasInProgress) message(p, "Видео YouTube остановлено; неполная секунда не засчитана.");
            }
            case "youtube_video_stop" -> {
                boolean wasActive = s.getBoolean(DfKeys.YOUTUBE_ACTIVE);
                if (s.getBoolean(DfKeys.YOUTUBE_VIDEO_IN_PROGRESS) && hasPhone(p) &&
                    !NazarArena.inside(p) && !GreyWorld.inside(p)) advanceYouTubePlayback(p, s);
                stopYouTubePlayback(s);
                if (wasActive) message(p, "YouTube закрыт.");
            }
            case "surge" -> message(p, "Выберите инструменты в разделе «Плюшки» телефона.");
            case "surge_pickaxe" -> Surge.request(p, 0);
            case "surge_axe" -> Surge.request(p, 1);
            case "surge_shovel" -> Surge.request(p, 2);
            case "surge_sword" -> Surge.request(p, 3);
            case "nazar" -> NazarArena.offer(p);
            case "nazar_start" -> NazarArena.start(p);
            case "dota" -> startOrResumeDota(p, s, false);
            case "dota_new", "dota_replay",
                 "dota_pick_ogrmag", "dota_pick_pudge", "dota_pick_sf", "dota_pick_invoker",
                 "dota_lane_farm", "dota_lane_gank", "dota_lane_stack",
                 "dota_buy_midas", "dota_buy_aghs", "dota_buy_blink",
                 "dota_fight_ult", "dota_fight_backdoor", "dota_fight_save",
                 "dota_ogrmag", "dota_other", "dota_mag", "dota_archer" -> handleDotaAction(p, s, action);
            case "crypto_tap", "crypto_upgrade", "crypto_buy", "crypto_sell",
                 "shop_energy", "shop_crate", "shop_detox", "shop_sneakers", "shop_scooter",
                 "stream_start" -> YouthSystems.handlePhoneAction(p, action);
            case "octopus" -> {
                if (s.getString(DfKeys.OCTOPUS_CHAT).isEmpty())
                    octopusLine(s, "OCTOPUS: Привет! В магазине есть несколько видов наркоты.");
            }
            case "shop" -> message(p, "Наркота даёт сильный краткий заряд, но замедляет восстановление.");
            case "buy_spark", "buy_wave", "buy_black" -> {
                if (s.getInt(DfKeys.ORDER) != 0) { message(p, "Предыдущий заказ ещё не доставлен."); break; }
                int type = action.equals("buy_spark") ? 1 : action.equals("buy_wave") ? 2 : 3;
                s.putInt(DfKeys.ORDER_CONFIRM, type);
                message(p, "Подтвердите заказ за " + sugarPrice(type, s) + " DFC");
            }
            case "order_no" -> s.putInt(DfKeys.ORDER_CONFIRM, 0);
            case "order_yes" -> confirmOrder(p, s);
            case "adult" -> {
                s.putBoolean(DfKeys.CONFIRM, true);
                message(p, "Продолжить? Контент не показывается.");
            }
            case "no" -> s.putBoolean(DfKeys.CONFIRM, false);
            case "yes" -> {
                if (!s.getBoolean(DfKeys.CONFIRM)) { message(p, "Сначала откройте подтверждение."); break; }
                if (s.getCompound(DfKeys.SESSIONS).contains(DfKeys.ADULT)) { message(p, "Это приложение уже открыто."); break; }
                s.putBoolean(DfKeys.CONFIRM, false);
                p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
                startSession(p, "adult", 5);
            }
            case "rest" -> {
                s.remove(DfKeys.SESSIONS);
                s.putString(DfKeys.SESSION, "");
                s.putInt(DfKeys.SESSION_TIMER, 0);
                s.putInt(DfKeys.SPOTIFY_LEASE, 0);
                s.putInt(DfKeys.LIPSTICK_LEASE, 0);
                s.putBoolean(DfKeys.SPOTIFY_ACTIVE, false);
                s.putBoolean(DfKeys.SPOTIFY_PAUSED, false);
                LipstickDomain.release(p);
                message(p, "Все приложения закрыты.");
                if (s.getInt(DfKeys.REST_COOLDOWN) > 0) { message(p, "Пауза пока недоступна."); break; }
                int recovery = s.getInt(DfKeys.SUGAR_RECOVERY) > 0 ? 2 : 4;
                s.putInt(DfKeys.ADDICTION, Math.max(0, s.getInt(DfKeys.ADDICTION) - recovery));
                if (!s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.DI_BARGAIN))
                    addToleratedDopamine(s, "rest", 5);
                s.putInt(DfKeys.REST_COOLDOWN, 60);
                message(p, "Вы отложили телефон и отдохнули.");
            }
            default -> message(p, "Неизвестное действие.");
        }
        return 1;
    }

    private static int finishCommand(ServerPlayer p, int result) {
        String feedback = state(p).getString(DfKeys.PHONE_STATUS);
        if (!feedback.isBlank()) p.sendSystemMessage(Component.literal(feedback));
        else if (result == 0)
            p.sendSystemMessage(Component.literal("Действие не выполнено. Проверьте условия и используйте /dfcraft help.")
                .withStyle(ChatFormatting.RED));
        PhoneNetwork.sync(p);
        return result;
    }

    private static int commandAction(ServerPlayer p, String action) {
        state(p).putString(DfKeys.PHONE_STATUS, "");
        if (action.equals("lipstick_start") || action.equals("lipstick_resume") ||
            action.equals("lipstick_heartbeat")) {
            message(p, "Сигнал LIPSTICK доступен только проигрывателю после подтверждения аудио.");
            return finishCommand(p, 0);
        }
        return finishCommand(p, action(p, action));
    }

    private static int commandDoubleWhopperChat(ServerPlayer p, String text) {
        state(p).putString(DfKeys.PHONE_STATUS, "");
        return finishCommand(p, doubleWhopperChat(p, text));
    }

    private static int commandDanilaPod(ServerPlayer p) {
        state(p).putString(DfKeys.PHONE_STATUS, "");
        return finishCommand(p, DanilaService.call(p));
    }

    @SubscribeEvent public void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("dfcraft")
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    p.sendSystemMessage(Component.literal("DFcraft загружен. Используйте /dfcraft help или откройте телефон ПКМ."));
                    return 1;
                })
                .then(Commands.literal("help").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    p.sendSystemMessage(Component.literal("Команды: /dfcraft help, /dfcraft status, /octochat <текст>, /batyok [start|join <ник>] (совместимый псевдоним: /nazar), /di_return yes, /di_answer <ответ>, /podik (контакт Данила), /sandevistan. Тестовые команды владельца: /dfcraft_admin help."));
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
                .then(Commands.argument("action", StringArgumentType.word())
                        .executes(c -> commandAction(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "action")))));
        event.getDispatcher().register(Commands.literal("octochat")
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

    @SubscribeEvent public void readOctopusBanner(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || GreyWorld.inside(p) ||
            !event.getLevel().getBlockState(event.getPos()).is(OCTOPUS_BANNER.get())) return;
        event.setCanceled(true);
        boolean won = state(p).getBoolean(DfKeys.STORY_NAZAR_VICTORY);
        String text = won ? "◼ OCTOPUS: офис закрыт, но мы всегда рядом." :
            "◼ OCTOPUS: когда привычная лента перестанет радовать, мы будем рядом.";
        p.displayClientMessage(Component.literal(text), true);
        p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, .2f, .8f);
    }

    private static void updateAddictionBar(ServerPlayer p, CompoundTag s) {
        UUID id = p.getUUID();
        ServerBossEvent dependency = addictionBars.get(id);
        if (s.getBoolean(DfKeys.FREEDOM)) {
            if (dependency != null) {
                dependency.removeAllPlayers();
                addictionBars.remove(id);
            }
            return;
        }
        if (GreyWorld.inside(p) || s.getBoolean(DfKeys.GREY_ACTIVE) || s.getBoolean(DfKeys.DI_BARGAIN))
            s.putBoolean(DfKeys.ADDICTION_BAR_UNLOCKED, true);
        if (!s.getBoolean(DfKeys.ADDICTION_BAR_UNLOCKED)) {
            if (dependency != null) {
                dependency.removeAllPlayers();
                addictionBars.remove(id);
            }
            return;
        }
        if (dependency == null) {
            dependency = new ServerBossEvent(Component.literal("Зависимость"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
            addictionBars.put(id, dependency);
        }
        if (!dependency.getPlayers().contains(p)) dependency.addPlayer(p);
        dependency.setProgress(Math.clamp(s.getInt(DfKeys.ADDICTION) / 100f, 0f, 1f));
    }

    @SubscribeEvent public void startTrackingPlayerWidth(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer target)
            PhoneNetwork.sendPotassiumWidthToTracker(viewer, target);
    }

    @SubscribeEvent public void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        CompoundTag s = state(p);
        s.remove(DfKeys.POTASSIUM_WIDTH_SYNCED_MG);
        s.remove(DfKeys.PROTEIN_SYNCED_GRAMS); // transient attribute modifiers are lost on relog/respawn
        stopTikTokFeed(s);
        stopYouTubePlayback(s);
        expireDanilaPod(p, s, false);
        if (s.getBoolean(DfKeys.FREEDOM)) {
            s.putBoolean(DfKeys.RECEIVED_PHONE, true);
            PhoneLock.removePhone(p);
        } else if (!s.getBoolean(DfKeys.RECEIVED_PHONE)) {
            if (p.getInventory().add(new ItemStack(PHONE.get()))) s.putBoolean(DfKeys.RECEIVED_PHONE, true);
            else message(p, "Освободите место и войдите снова, чтобы получить телефон.");
        }
        if (hasPhone(p) && !s.getBoolean(DfKeys.DANILA_CONTACT_GIVEN)) {
            s.putBoolean(DfKeys.DANILA_CONTACT_GIVEN, true);
            p.sendSystemMessage(Component.literal("☎ Новый контакт в чате: ")
                .append(Component.literal("[Позвонить Данилу]").withStyle(style -> style
                    .withColor(ChatFormatting.GOLD)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/podik")))));
        }
        if (!s.getBoolean(DfKeys.RECEIVED_NAZAR_POD)) {
            boolean alreadyOwned = p.getInventory().items.stream().anyMatch(stack -> stack.is(NAZAR_POD.get())) ||
                p.getOffhandItem().is(NAZAR_POD.get());
            if (alreadyOwned) {
                s.putBoolean(DfKeys.RECEIVED_NAZAR_POD, true);
            } else if (p.getInventory().add(new ItemStack(NAZAR_POD.get()))) {
                s.putBoolean(DfKeys.RECEIVED_NAZAR_POD, true);
                p.sendSystemMessage(Component.literal("Стартовый предмет: Подик Назара. Он уже лежит в инвентаре."));
            } else {
                p.sendSystemMessage(Component.literal("Освободите место в инвентаре и войдите снова, чтобы получить Подик Назара."));
            }
        }
        if (!s.getBoolean(DfKeys.FREEDOM) && s.getBoolean(DfKeys.RECEIVED_PHONE) && !s.getBoolean(DfKeys.STORY_PHONE_INTRO)) {
            s.putBoolean(DfKeys.STORY_PHONE_INTRO, true);
            storyOctopus(p, "Привет! Мы заметили, что тебе нравится чувствовать себя хорошо. Мы можем помочь тебе чувствовать себя ещё лучше.");
            p.sendSystemMessage(Component.literal("Телефон открывается нажатием ПКМ. В нём есть отдельная переписка OCTOPUS."));
        }
        if (hasPhone(p)) grantAdvancement(p, "first_phone");
        if (!s.getBoolean(DfKeys.FREEDOM)) {
            ServerBossEvent bar = new ServerBossEvent(Component.literal("Дофамин"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
            bar.addPlayer(p);
            bars.put(p.getUUID(), bar);

        }
        updateAddictionBar(p, s);
        PhoneNetwork.sync(p);
    }

    static void grantFreedom(ServerPlayer p) {
        CompoundTag s = state(p);
        s.putBoolean(DfKeys.FREEDOM, true);
        // The ending is a return to ordinary Minecraft, not a new phone mode.
        // Stop every app and clear every timer before removing the item so no stale
        // session can reward the player or restore the phone later.
        s.putBoolean(DfKeys.RECEIVED_PHONE, true);
        s.remove(DfKeys.SESSIONS);
        s.putString(DfKeys.SESSION, "");
        s.putInt(DfKeys.SESSION_TIMER, 0);
        s.putBoolean(DfKeys.SPOTIFY_ACTIVE, false);
        s.putBoolean(DfKeys.SPOTIFY_PAUSED, false);
        s.putInt(DfKeys.SPOTIFY_LEASE, 0);
        s.putInt(DfKeys.LIPSTICK_LEASE, 0);
        s.putInt(DfKeys.SPOTIFY_TIMER, 0);
        LipstickDomain.release(p);
        stopTikTokFeed(s);
        stopYouTubePlayback(s);
        s.putInt(DfKeys.PHONE_GROW_STAGE, 0);
        s.putInt(DfKeys.PHONE_GROW_TIMER, 0);
        s.putInt(DfKeys.PHONE_GROW_DIRECTION, 0);
        s.putInt(DfKeys.DOPAMINE, 60);
        s.putInt(DfKeys.DOPAMINE_DRAIN_SECONDS, 0);
        s.putInt(DfKeys.SUGAR_VISION_SECONDS, 0);
        s.putBoolean(DfKeys.HAPPINESS_BAR_CONVERTED, false);
        s.putBoolean(DfKeys.CONFIRM, false);
        s.putInt(DfKeys.ORDER_CONFIRM, 0);
        s.putInt(DfKeys.SUGAR_CONFIRM_TIMER, 0);
        PhoneLock.removePhone(p);

        ServerBossEvent bar = bars.remove(p.getUUID());
        if (bar != null) bar.removeAllPlayers();
        ServerBossEvent dependency = addictionBars.remove(p.getUUID());
        if (dependency != null) dependency.removeAllPlayers();
        updateAddictionBar(p, s);
        var advancement = p.getServer().getAdvancements().get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ID, "freedom"));
        if (advancement != null) p.getAdvancements().award(advancement, "freed");
        PhoneNetwork.sync(p);
    }

    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        if (event.getEntity() instanceof ServerPlayer player) {
            CompoundTag s = state(player);
            s.putBoolean(DfKeys.CONFIRM, false);
            s.putInt(DfKeys.ORDER_CONFIRM, 0);
            s.putInt(DfKeys.SUGAR_CONFIRM_TIMER, 0);
            stopTikTokFeed(s);
            stopYouTubePlayback(s);
            if (s.getBoolean(DfKeys.SPOTIFY_ACTIVE)) {
                boolean primarySpotify = s.getString(DfKeys.SESSION).equals("spotify");
                s.putBoolean(DfKeys.SPOTIFY_ACTIVE, false); s.putBoolean(DfKeys.SPOTIFY_PAUSED, false);
                s.putInt(DfKeys.SPOTIFY_LEASE, 0); s.putInt(DfKeys.LIPSTICK_LEASE, 0);
                if (primarySpotify) { s.putString(DfKeys.SESSION, ""); s.putInt(DfKeys.SESSION_TIMER, 0); }
            }
            clearOwnedEffects(dopamineEffects, player);
            clearOwnedEffects(sparkEffects, player);
            clearOwnedEffects(waveEffects, player);
            clearOwnedEffects(blackEffects, player);
            clearOwnedEffects(nazarPodEffects, player);
            clearOwnedEffects(danilaPodEffects, player);
            clearOwnedEffects(greyEffects, player);
            clearOwnedEffects(lipstickEffects, player);
        }
        ServerBossEvent bar = bars.remove(id);
        ServerBossEvent dependency = addictionBars.remove(id);
        if (dependency != null) dependency.removeAllPlayers();
        walking.remove(id);
        if (bar != null) bar.removeAllPlayers();
        PhoneNetwork.forget(id);
    }

    /** Static caches live outside the world: they must not survive a server stop or a new save. */
    @SubscribeEvent public void serverStopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
        for (ServerBossEvent bar : bars.values()) bar.removeAllPlayers();
        for (ServerBossEvent bar : addictionBars.values()) bar.removeAllPlayers();
        bars.clear();
        addictionBars.clear();
        walking.clear();
        PhoneNetwork.clearAll();
        YouthSystems.resetMarket();
    }

    @SubscribeEvent public void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        UUID id = p.getUUID();
        ServerBossEvent dopamine = bars.get(id);
        if (dopamine != null) {
            dopamine.removeAllPlayers();
            CompoundTag s = state(p);
            if (!s.getBoolean(DfKeys.FREEDOM)) dopamine.addPlayer(p);
        }
        ServerBossEvent dependency = addictionBars.get(id);
        if (dependency != null) dependency.removeAllPlayers();
        CompoundTag s = state(p);
        s.remove(DfKeys.POTASSIUM_WIDTH_SYNCED_MG);
        s.remove(DfKeys.PROTEIN_SYNCED_GRAMS); // transient attribute modifiers are lost on relog/respawn
        updateAddictionBar(p, s);
        PhoneNetwork.sync(p);
    }

    @SubscribeEvent public void clonePlayer(PlayerEvent.Clone event) {
        if (event.getOriginal().getPersistentData().contains(DATA))
            event.getEntity().getPersistentData().put(DATA, event.getOriginal().getPersistentData().getCompound(DATA).copy());
    }

    private static int signalKarinaForProtein(ServerPlayer player) {
        CompoundTag s = state(player);
        int protein = NutritionSystem.proteinGrams(s);
        if (protein < NutritionSystem.HIGH_PROTEIN_GRAMS) {
            player.displayClientMessage(Component.literal("Белка пока недостаточно для сигнала Карине."), true);
            return 0;
        }
        long now = System.currentTimeMillis();
        if (s.getLong(DfKeys.KARINA_PROTEIN_SIGNAL_READY_AT_MS) > now) {
            player.displayClientMessage(Component.literal("Карине нужно немного времени."), true);
            return 0;
        }
        if (!(player.level() instanceof ServerLevel level)) return 0;

        var nearby = level.getEntitiesOfClass(KarinaEntity.class, player.getBoundingBox().inflate(6.0));
        KarinaEntity seated = null;
        KarinaEntity nearbyKarina = null;
        double seatedDistance = Double.MAX_VALUE;
        double nearbyDistance = Double.MAX_VALUE;
        for (KarinaEntity karina : nearby) {
            double distance = player.distanceToSqr(karina);
            if (distance < nearbyDistance) {
                nearbyDistance = distance;
                nearbyKarina = karina;
            }
            if (karina.isSitting() && distance < seatedDistance) {
                seatedDistance = distance;
                seated = karina;
            }
        }
        if (seated == null) {
            player.displayClientMessage(Component.literal(nearbyKarina == null
                ? "Подойдите к спутнице ближе, посадите её палкой и нажмите G."
                : "Сначала усадите " + nearbyKarina.companionName() + " палкой (ПКМ), затем нажмите G."), true);
            return 0;
        }

        if (!NutritionSystem.spendProtein(player, KARINA_SIGNAL_PROTEIN_COST_GRAMS)) {
            player.displayClientMessage(Component.literal("Для сигнала нужно " + KARINA_SIGNAL_PROTEIN_COST_GRAMS + " г белка."), true);
            return 0;
        }
        seated.respondToProteinSignal(player);
        s.putLong(DfKeys.KARINA_PROTEIN_SIGNAL_READY_AT_MS, now + 1_000L);
        player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false, false));
        player.displayClientMessage(Component.literal(seated.companionName() + " встала и следует за вами. Потрачено " +
            KARINA_SIGNAL_PROTEIN_COST_GRAMS + " г белка; осталось " + NutritionSystem.proteinGrams(s) + " г."), true);
        PhoneNetwork.sync(player);
        return 1;
    }

    static void grantAdvancement(ServerPlayer player, String name) {
        if (player.getServer() == null) return;
        var adv = player.getServer().getAdvancements().get(ResourceLocation.fromNamespaceAndPath(ID, name));
        if (adv == null) return;
        var progress = player.getAdvancements().getOrStartProgress(adv);
        if (!progress.isDone()) {
            for (String criterion : progress.getRemainingCriteria()) {
                player.getAdvancements().award(adv, criterion);
            }
        }
    }

    static void grantPhoneDopamine(ServerPlayer player, String source, int amount) {
        CompoundTag s = state(player);
        if (!s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.DI_BARGAIN)) {
            addToleratedDopamine(s, source, amount);
        }
    }

    static void grantPhoneAddiction(ServerPlayer player, int amount) {
        CompoundTag s = state(player);
        if (!s.getBoolean(DfKeys.FREEDOM)) addAddiction(s, amount);
    }

    static void handleProteinTransfer(ServerPlayer player, int targetEntityId, int bx, int by, int bz, int requested) {
        if (!(player.level() instanceof ServerLevel srv)) return;
        CompoundTag s = state(player);
        int available = NutritionSystem.proteinGrams(s);
        int amount = Math.min(available, Math.max(5, requested));
        if (available < 5) {
            player.displayClientMessage(Component.literal("Недостаточно белка для передачи (минимум 5 г)."), true);
            return;
        }
        Vec3 start = player.getEyePosition().add(player.getLookAngle().scale(0.45));
        if (targetEntityId >= 0) {
            Entity ent = srv.getEntity(targetEntityId);
            if (!(ent instanceof KarinaEntity karina) || player.distanceToSqr(karina) > 36.0) return;
            if (!NutritionSystem.spendProtein(player, amount)) return;
            spawnWhiteProteinStream(srv, start, karina.getEyePosition());
            karina.respondToProteinSignal(player);
            karina.heal(Math.max(2.0f, amount / 10.0f));
            srv.sendParticles(ParticleTypes.HEART, karina.getX(), karina.getY() + 1.5, karina.getZ(), 6, 0.3, 0.3, 0.3, 0.02);
            srv.playSound(null, karina.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6f, 1.4f);
            player.displayClientMessage(Component.literal("🤍 Передано " + amount + " г белка → " + karina.companionName() +
                " (осталось " + NutritionSystem.proteinGrams(s) + " г)."), true);
            PhoneNetwork.sync(player);
            return;
        }

        BlockPos pos = new BlockPos(bx, by, bz);
        if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 36.0) return;
        var blockState = srv.getBlockState(pos);
        if (!blockState.is(Blocks.MELON) && !blockState.is(HOLED_MELON.get())) return;
        if (!NutritionSystem.spendProtein(player, amount)) return;

        if (blockState.is(Blocks.MELON)) {
            Direction facing = player.getDirection().getOpposite();
            srv.setBlockAndUpdate(pos, HOLED_MELON.get().defaultBlockState().setValue(HoledMelonBlock.FACING, facing));
        }
        spawnWhiteProteinStream(srv, start, Vec3.atCenterOf(pos));
        srv.playSound(null, pos, SoundEvents.SLIME_SQUISH, SoundSource.BLOCKS, 0.7f, 1.15f);
        var slice = new net.minecraft.world.entity.item.ItemEntity(srv, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
            new ItemStack(Items.MELON_SLICE, 1 + player.getRandom().nextInt(2)));
        srv.addFreshEntity(slice);
        if (!s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.DI_BARGAIN)) addToleratedDopamine(s, "watermelon", 4);
        grantAdvancement(player, "watermelon_ritual");
        player.displayClientMessage(Component.literal("🍉 Передано " + amount + " г белка в арбуз! +дофамин."), true);
        PhoneNetwork.sync(player);
    }

    private static void spawnWhiteProteinStream(ServerLevel srv, Vec3 from, Vec3 to) {
        DustParticleOptions whiteDust = new DustParticleOptions(new Vector3f(0.98f, 0.98f, 1.0f), 1.35f);
        Vec3 delta = to.subtract(from);
        for (int i = 0; i <= 16; i++) {
            double t = i / 16.0;
            Vec3 pt = from.add(delta.scale(t));
            srv.sendParticles(whiteDust, pt.x, pt.y, pt.z, 2, 0.04, 0.04, 0.04, 0.01);
            if ((i & 1) == 0) srv.sendParticles(ParticleTypes.END_ROD, pt.x, pt.y, pt.z, 1, 0.02, 0.02, 0.02, 0.0);
        }
    }

    static void rewardKarinaHit(ServerPlayer player, String companionName) {
        if (player.isCreative() || player.isSpectator()) return;
        CompoundTag s = state(player);
        if (s.getBoolean(DfKeys.FREEDOM)) return;
        long now = System.currentTimeMillis();
        long readyAt = s.getLong(DfKeys.KARINA_HIT_REWARD_READY_AT_MS);
        if (readyAt > now) return;
        s.putLong(DfKeys.KARINA_HIT_REWARD_READY_AT_MS, now + 500L);
        int gained = addToleratedDopamine(s, "karina_hit", 4);
        if (gained > 0)
            player.displayClientMessage(Component.literal("Удар по " + companionName + ": +" + gained + " дофамина."), true);
    }

    static void naturalReward(ServerPlayer p, int amount) {
        if (amount <= 0) return;
        CompoundTag s = state(p);
        long now = s.getLong(DfKeys.NATURAL_CLOCK);
        long[] stored = s.getLongArray(DfKeys.NATURAL_REWARD_TIMES);
        long[] recent = new long[stored.length];
        int count = 0;
        for (long timestamp : stored) {
            if (timestamp <= now && now - timestamp < 60) recent[count++] = timestamp;
        }
        int credited = Math.min(Math.max(0, 12 - count), amount);
        if (credited <= 0) {
            if (count != stored.length) s.putLongArray("naturalRewardTimes", java.util.Arrays.copyOf(recent, count));
            return;
        }
        long[] updated = java.util.Arrays.copyOf(recent, count + credited);
        java.util.Arrays.fill(updated, count, updated.length, now);
        s.putLongArray("naturalRewardTimes", updated);
        if (!s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.DI_BARGAIN)) addToleratedDopamine(s, "natural", credited);
    }

    // The finish event is fired after actual consumption, not when eating starts.
    @SubscribeEvent public void food(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isSpectator()) return;
        if (!event.getItem().has(DataComponents.FOOD)) return;
        if (event.getItem().is(SHAWARMA.get())) FamilyService.playerAteShawarma(p);
        if (p.isCreative()) return;
        NutritionSystem.consume(p, event.getItem());
        if (GreyWorld.inside(p)) return;
        CompoundTag s = state(p);
        if (s.getInt(DfKeys.FOOD_COOLDOWN) > 0) return;
        NutritionSystem.FoodCategory cat = NutritionSystem.category(event.getItem());
        if (!s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.DI_BARGAIN)) {
            if (cat == NutritionSystem.FoodCategory.FAST_FOOD) {
                int gain = addToleratedDopamine(s, "fast_food", 12);
                s.putInt(DfKeys.FAST_FOOD_CRASH_TICKS, 600); // 30s post-effect crash
                p.displayClientMessage(Component.literal("🍔 Фастфуд: +" + gain + " дофамина! (Ожидается спад через 30 с)"), true);
            } else if (cat == NutritionSystem.FoodCategory.HEALTHY) {
                int gain = addToleratedDopamine(s, "healthy_food", 6);
                s.putInt(DfKeys.HEALTHY_CALM_SECONDS, 120); // Slower GreyWorld decay
                p.displayClientMessage(Component.literal("🥗 Полезная еда: +" + gain + " дофамина, замедленный распад (2 мин)."), true);
            } else {
                addToleratedDopamine(s, "food", 4);
            }
        }
        s.putInt(DfKeys.FOOD_COOLDOWN, 10);
    }

    /** Cake is consumed as a block interaction rather than an item-use event. */
    @SubscribeEvent public void cake(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) ||
            p.isCreative() || p.isSpectator() || !p.getFoodData().needsFood() ||
            !event.getLevel().getBlockState(event.getPos()).is(Blocks.CAKE)) return;
        NutritionSystem.consume(p, new ItemStack(Items.CAKE));
    }

    @SubscribeEvent public void eatBlockInAir(PlayerInteractEvent.RightClickItem event) {
        eatHeldBlock(event);
    }

    @SubscribeEvent public void eatBlockOnBlock(PlayerInteractEvent.RightClickBlock event) {
        eatHeldBlock(event);
    }

    /** Any placeable block item can be eaten when hungry; eating takes priority over placement. */
    private static void eatHeldBlock(PlayerInteractEvent event) {
        Player player = event.getEntity();
        if (event instanceof PlayerInteractEvent.RightClickBlock click &&
            click.getLevel().getBlockState(click.getPos()).is(Blocks.CAKE)) return;
        ItemStack stack = player.getItemInHand(event.getHand());
        if (!(stack.getItem() instanceof BlockItem) || !player.getFoodData().needsFood() ||
            player.isCreative() || player.isSpectator() || GreyWorld.inside(player) ||
            NazarArena.inside(player)) return;
        NutritionSystem.BlockMeal meal = NutritionSystem.blockMeal(stack);
        if (meal == null) return;

        event.setCancellationResult(InteractionResult.CONSUME);
        event.setCanceled(true);
        if (!(player instanceof ServerPlayer serverPlayer) || player.level().isClientSide) return;


        NutritionSystem.consume(serverPlayer, stack);
        player.getFoodData().eat(meal.hungerPoints(), meal.saturationModifier());
        if (!player.getAbilities().instabuild) stack.shrink(1);
        player.level().playSound(null, player.blockPosition(), SoundEvents.GENERIC_EAT,
            SoundSource.PLAYERS, 0.8f, 0.9f + player.getRandom().nextFloat() * 0.2f);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        PhoneNetwork.sync(serverPlayer);
    }

    // A deliberately narrow allowlist avoids rewarding reversible packing recipes.
    @SubscribeEvent public void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || GreyWorld.inside(p)) return;
        ItemStack item = event.getCrafting();
        if (item.is(SHAWARMA.get())) {
            if (p.isCreative() || p.isSpectator()) return;
            int count = Math.max(1, item.getCount());
            int proteinCost = 20 * count;
            if (!NutritionSystem.spendProtein(p, proteinCost)) {
                // The output stack is still mutable during ItemCraftedEvent. Remove it
                // and return the two consumed ingredients instead of granting a free meal.
                item.shrink(count);
                refundCraftIngredient(p, Items.CHICKEN, count);
                refundCraftIngredient(p, Items.BREAD, count);
                p.inventoryMenu.broadcastChanges();
                p.sendSystemMessage(Component.literal("Для шаурмы нужно " + proteinCost + " г белка. Курица и хлеб возвращены."));
                PhoneNetwork.sync(p);
                return;
            }
            equipTemporaryShawarmaShield(p, state(p));
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, false, false, true));
            p.sendSystemMessage(Component.literal("Шаурма под творожным соусом готова: потрачено " + proteinCost + " г белка. Щит в правой руке и Тьма действуют 4 секунды."));
            PhoneNetwork.sync(p);
            return;
        }
        if (p.isCreative() || p.isSpectator() ||
            !(item.is(Items.CRAFTING_TABLE) || item.is(Items.FURNACE) ||
              item.is(Items.STONE_PICKAXE) || item.is(Items.IRON_PICKAXE) ||
              item.is(Items.SHIELD) || item.is(Items.BOOKSHELF))) return;
        CompoundTag s = state(p);
        if (s.getInt(DfKeys.CRAFT_COOLDOWN) > 0) return;
        naturalReward(p, 1);
        s.putInt(DfKeys.CRAFT_COOLDOWN, 15);
    }

    private static void refundCraftIngredient(ServerPlayer player, Item item, int count) {
        ItemStack refund = new ItemStack(item, count);
        if (!player.getInventory().add(refund) && !refund.isEmpty()) player.drop(refund, false);
    }

    private static boolean isTemporaryShawarmaShield(ItemStack stack) {
        if (!stack.is(Items.SHIELD)) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(SHAWARMA_SHIELD_MARKER);
    }

    private static ItemStack takeTemporaryShawarmaShield(ServerPlayer player) {
        var inventory = player.getInventory();
        ItemStack mainHand = player.getMainHandItem();
        if (isTemporaryShawarmaShield(mainHand)) {
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            inventory.setChanged();
            return mainHand;
        }
        for (int slot = 0; slot < inventory.items.size(); slot++) {
            ItemStack stack = inventory.items.get(slot);
            if (!isTemporaryShawarmaShield(stack)) continue;
            inventory.items.set(slot, ItemStack.EMPTY);
            inventory.setChanged();
            return stack;
        }
        ItemStack offhand = player.getOffhandItem();
        if (isTemporaryShawarmaShield(offhand)) {
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            inventory.setChanged();
            return offhand;
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack newTemporaryShawarmaShield() {
        ItemStack shield = Items.SHIELD.getDefaultInstance();
        CompoundTag data = new CompoundTag();
        data.putBoolean(SHAWARMA_SHIELD_MARKER, true);
        shield.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return shield;
    }

    private static void equipTemporaryShawarmaShield(ServerPlayer player, CompoundTag state) {
        boolean alreadyActive = state.getBoolean(DfKeys.SHAWARMA_SHIELD_ACTIVE);
        ItemStack shield = takeTemporaryShawarmaShield(player);
        ItemStack currentMainHand = player.getMainHandItem().copy();

        if (!alreadyActive) {
            if (!currentMainHand.isEmpty())
                state.put("shawarmaShieldPrevious", currentMainHand.save(player.registryAccess()));
            else state.remove(DfKeys.SHAWARMA_SHIELD_PREVIOUS);
            state.putBoolean(DfKeys.SHAWARMA_SHIELD_ACTIVE, true);
        }

        if (shield.isEmpty()) shield = newTemporaryShawarmaShield();
        player.setItemInHand(InteractionHand.MAIN_HAND, shield);
        if (alreadyActive && !currentMainHand.isEmpty() && !isTemporaryShawarmaShield(currentMainHand)) {
            // Keep items selected while the temporary shield is active; the saved
            // pre-craft item remains reserved in player data until the effect expires.
            if (!player.getInventory().add(currentMainHand)) player.drop(currentMainHand, false);
        }
        state.putInt(DfKeys.SHAWARMA_SHIELD_TICKS, SHAWARMA_SHIELD_DURATION_TICKS);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
    }

    private static void tickTemporaryShawarmaShield(ServerPlayer player, CompoundTag state) {
        if (!state.getBoolean(DfKeys.SHAWARMA_SHIELD_ACTIVE)) return;
        int remaining = state.getInt(DfKeys.SHAWARMA_SHIELD_TICKS) - 1;
        if (remaining > 0) {
            state.putInt(DfKeys.SHAWARMA_SHIELD_TICKS, remaining);
            return;
        }

        boolean shieldWasMainHand = isTemporaryShawarmaShield(player.getMainHandItem());
        takeTemporaryShawarmaShield(player);
        ItemStack previous = ItemStack.parseOptional(player.registryAccess(),
            state.getCompound(DfKeys.SHAWARMA_SHIELD_PREVIOUS));
        if (shieldWasMainHand && player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
        } else if (!previous.isEmpty() && !player.getInventory().add(previous)) {
            player.drop(previous, false);
        }

        state.remove(DfKeys.SHAWARMA_SHIELD_PREVIOUS);
        state.remove(DfKeys.SHAWARMA_SHIELD_TICKS);
        state.putBoolean(DfKeys.SHAWARMA_SHIELD_ACTIVE, false);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
    }

    private static void emitShawarmaParticles(ServerPlayer player) {
        if (player.tickCount % 9 != 0) return;
        boolean mainHand = player.getMainHandItem().is(SHAWARMA.get());
        boolean offHand = player.getOffhandItem().is(SHAWARMA.get());
        if (!mainHand && !offHand) return;
        if (!(player.level() instanceof ServerLevel level)) return;
        if (mainHand) emitShawarmaHandParticles(level, player, false);
        if (offHand) emitShawarmaHandParticles(level, player, true);
    }

    private static void emitShawarmaHandParticles(ServerLevel level, ServerPlayer player, boolean offHand) {
        double yaw = Math.toRadians(player.getYRot());
        double forwardX = -Math.sin(yaw), forwardZ = Math.cos(yaw);
        double handSide = offHand ? -1.0 : 1.0;
        double handX = player.getX() + forwardX * 0.22 - Math.cos(yaw) * 0.28 * handSide;
        double handY = player.getY() + 0.9;
        double handZ = player.getZ() + forwardZ * 0.22 - Math.sin(yaw) * 0.28 * handSide;
        level.sendParticles(ParticleTypes.WHITE_ASH, handX, handY, handZ,
            4, 0.14, 0.08, 0.14, 0.018);
        level.sendParticles(ParticleTypes.END_ROD, handX, handY + 0.12, handZ,
            1, 0.08, 0.12, 0.08, 0.006);
    }

    private void trackWalking(ServerPlayer p, CompoundTag s) {
        WalkSample previous = walking.put(p.getUUID(), new WalkSample(p.level(), p.getX(), p.getZ()));
        if (previous == null || previous.level() != p.level() || !p.onGround() || p.isPassenger()
                || p.getAbilities().flying || p.isCreative() || p.isSpectator()) return;
        double dx = p.getX() - previous.x(), dz = p.getZ() - previous.z();
        double distance = Math.sqrt(dx * dx + dz * dz);
        // Ignore teleportation and unusually large one-tick position changes.
        if (distance <= 0 || distance > 0.8) return;
        double total = Math.min(50.0, s.getDouble(DfKeys.WALK_DISTANCE) + distance);
        if (total >= 50.0 && s.getInt(DfKeys.WALK_COOLDOWN) == 0) {
            if (!s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.DI_BARGAIN)) addToleratedDopamine(s, "walking", 2);
            int recovery = s.getInt(DfKeys.SUGAR_RECOVERY) > 0 ? 1 : 2;
            s.putInt(DfKeys.ADDICTION, Math.max(0, s.getInt(DfKeys.ADDICTION) - recovery));
            s.putInt(DfKeys.WALK_COOLDOWN, 10);
            total = 0;
        }
        s.putDouble(DfKeys.WALK_DISTANCE, total);
    }

    /** Cosmetic particles only; no exploding rockets, block damage, or dropped items. */
    private static void lipstickFireworks(ServerPlayer p) {
        var level = (net.minecraft.server.level.ServerLevel)p.level();
        double x = p.getX(), y = p.getY() + 2.5, z = p.getZ();
        level.sendParticles(ParticleTypes.FIREWORK, x, y, z, 24, 1.5, 0.8, 1.5, 0.08);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x, y, z, 12, 1.3, 0.6, 1.3, 0.02);
        level.sendParticles(ParticleTypes.WITCH, x, y, z, 12, 1.3, 0.6, 1.3, 0.03);
        p.playNotifySound(SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.35f, 1.1f);
    }

    // Track the actual instances we added, so existing beacon, potion and mod effects
    // are not overwritten or removed. Weak keys do not retain disconnected players.
    private static final Map<ServerPlayer, Map<Holder<MobEffect>, MobEffectInstance>> dopamineEffects = new java.util.WeakHashMap<>();
    private static final Map<ServerPlayer, Map<Holder<MobEffect>, MobEffectInstance>> sparkEffects = new java.util.WeakHashMap<>();
    private static final Map<ServerPlayer, Map<Holder<MobEffect>, MobEffectInstance>> waveEffects = new java.util.WeakHashMap<>();
    private static final Map<ServerPlayer, Map<Holder<MobEffect>, MobEffectInstance>> blackEffects = new java.util.WeakHashMap<>();
    private static final Map<ServerPlayer, Map<Holder<MobEffect>, MobEffectInstance>> nazarPodEffects = new java.util.WeakHashMap<>();
    private static final Map<ServerPlayer, Map<Holder<MobEffect>, MobEffectInstance>> danilaPodEffects = new java.util.WeakHashMap<>();
    private static final Map<ServerPlayer, Map<Holder<MobEffect>, MobEffectInstance>> greyEffects = new java.util.WeakHashMap<>();
    private static final Map<ServerPlayer, Map<Holder<MobEffect>, MobEffectInstance>> lipstickEffects = new java.util.WeakHashMap<>();

    private static void maintainEffect(Map<ServerPlayer, Map<Holder<MobEffect>, MobEffectInstance>> owned,
            ServerPlayer p, Holder<MobEffect> effect, int duration, int amplifier) {
        Map<Holder<MobEffect>, MobEffectInstance> effects = owned.computeIfAbsent(p, ignored -> new HashMap<>());
        MobEffectInstance current = p.getEffect(effect);
        MobEffectInstance ours = effects.get(effect);
        if (current == null) {
            MobEffectInstance fresh = new MobEffectInstance(effect, duration, amplifier, true, false, true);
            if (p.addEffect(fresh)) effects.put(effect, p.getEffect(effect));
        } else if (current == ours && current.getAmplifier() == amplifier &&
                   current.getDuration() <= duration && current.isAmbient() && !current.isVisible()) {
            // Refresh before expiry, and retain the refreshed instance so this mod keeps ownership.
            if (current.getDuration() <= duration / 2 &&
                p.addEffect(new MobEffectInstance(effect, duration, amplifier, true, false, true)))
                effects.put(effect, p.getEffect(effect));
        } else {
            effects.remove(effect);
        }
    }

    private static void clearOwnedEffects(Map<ServerPlayer, Map<Holder<MobEffect>, MobEffectInstance>> owned,
            ServerPlayer p) {
        Map<Holder<MobEffect>, MobEffectInstance> effects = owned.remove(p);
        if (effects == null) return;
        effects.forEach((effect, ours) -> {
            if (p.getEffect(effect) == ours) p.removeEffect(effect);
        });
    }

    static void applyGreySlowness(ServerPlayer player) {
        maintainEffect(greyEffects, player, MobEffects.MOVEMENT_SLOWDOWN, 6, 0);
    }

    @SafeVarargs
    private static void applyEffectSet(Map<ServerPlayer, Map<Holder<MobEffect>, MobEffectInstance>> owned,
            ServerPlayer player, int remainingSeconds, Holder<MobEffect>... effects) {
        if (remainingSeconds <= 0) {
            clearOwnedEffects(owned, player);
            return;
        }
        for (Holder<MobEffect> effect : effects) maintainEffect(owned, player, effect, 6, 0);
    }

    private static void applyHappinessEffects(ServerPlayer player, CompoundTag state) {
        if (state.getInt(DfKeys.SUGAR_VISION_SECONDS) <= 0) {
            state.putInt(DfKeys.SPARK_EFFECT_SECONDS, 0);
            state.putInt(DfKeys.WAVE_EFFECT_SECONDS, 0);
            state.putInt(DfKeys.BLACK_EFFECT_SECONDS, 0);
        }
        applyEffectSet(sparkEffects, player, state.getInt(DfKeys.SPARK_EFFECT_SECONDS),
            MobEffects.MOVEMENT_SPEED, MobEffects.JUMP);
        applyEffectSet(waveEffects, player, state.getInt(DfKeys.WAVE_EFFECT_SECONDS),
            MobEffects.DIG_SPEED, MobEffects.NIGHT_VISION);
        applyEffectSet(blackEffects, player, state.getInt(DfKeys.BLACK_EFFECT_SECONDS),
            MobEffects.DAMAGE_BOOST, MobEffects.DAMAGE_RESISTANCE);
    }

    private static void applyNazarPodEffects(ServerPlayer player, CompoundTag state) {
        applyEffectSet(nazarPodEffects, player, state.getInt(DfKeys.NAZAR_POD_SECONDS),
            MobEffects.MOVEMENT_SPEED, MobEffects.JUMP);
    }

    private static void applyDanilaPodEffects(ServerPlayer player, CompoundTag state) {
        boolean active = state.getBoolean(DfKeys.DANILA_POD_SMOKED) &&
            state.getLong(DANILA_POD_EXPIRY_STATE) > player.level().getGameTime();
        applyEffectSet(danilaPodEffects, player, active ? 1 : 0,
            MobEffects.DAMAGE_RESISTANCE, MobEffects.NIGHT_VISION);
    }

    private static boolean tickProteinOverload(ServerPlayer player, CompoundTag state) {
        if (player.isCreative() || player.isSpectator() ||
            NutritionSystem.proteinGrams(state) < NutritionSystem.MAX_PROTEIN_GRAMS) {
            state.putInt(DfKeys.PROTEIN_EXCESS_TICKS, 0);
            return false;
        }

        int elapsed = Math.max(0, state.getInt(DfKeys.PROTEIN_EXCESS_TICKS));
        if (elapsed == 0) {
            player.sendSystemMessage(Component.literal(
                "Избыток белка: снижайте запас ниже 200 г в течение двух минут, иначе произойдёт мощный взрыв."));
        }
        elapsed++;
        if (elapsed == PROTEIN_OVERLOAD_DURATION_TICKS - PROTEIN_OVERLOAD_WARNING_TICKS) {
            player.sendSystemMessage(Component.literal("До взрыва из-за избытка белка осталось 30 секунд."));
        }
        if (elapsed < PROTEIN_OVERLOAD_DURATION_TICKS) {
            state.putInt(DfKeys.PROTEIN_EXCESS_TICKS, elapsed);
            return false;
        }

        state.putInt(DfKeys.PROTEIN_EXCESS_TICKS, 0);
        player.sendSystemMessage(Component.literal("Избыток белка достиг критического уровня!"));
        ServerLevel level = (ServerLevel)player.level();
        level.explode(player, player.getX(), player.getY() + player.getBbHeight() * 0.5, player.getZ(),
            PROTEIN_OVERLOAD_EXPLOSION_POWER, Level.ExplosionInteraction.MOB); // MOB = учитывает gamerule mobGriefing
        if (!player.isDeadOrDying()) player.hurt(player.damageSources().generic(), 1_000.0f);
        return true;
    }

    private static void applyPotassiumWidth(ServerPlayer player, CompoundTag state) {
        int potassiumMg = NutritionSystem.potassiumMg(state);
        PotassiumWidth.syncDimensions(player, potassiumMg);
        if (!state.contains(DfKeys.POTASSIUM_WIDTH_SYNCED_MG) || state.getInt(DfKeys.POTASSIUM_WIDTH_SYNCED_MG) != potassiumMg) {
            state.putInt(DfKeys.POTASSIUM_WIDTH_SYNCED_MG, potassiumMg);
            PhoneNetwork.broadcastPotassiumWidth(player, potassiumMg);
        }
    }

    private static void applyDopamineEffects(ServerPlayer player, int dopamine) {
        CompoundTag s = state(player);
        boolean enabled = !s.getBoolean(DfKeys.FREEDOM) && !GreyWorld.inside(player) && !player.isCreative() && !player.isSpectator();
        int mask = !enabled ? 0 : (dopamine >= 70 ? 1 : 0) | (dopamine >= 85 ? 2 : 0) |
            (dopamine >= 95 ? 4 : 0) | (dopamine < 9 ? 8 : 0) | (dopamine < 9 ? 16 : 0);
        int newlyActive = mask & ~s.getInt(DfKeys.DOPAMINE_EFFECT_NOTICE_MASK);
        String scaleName = happinessActive(s) ? "счастье" : "дофамин";
        if ((newlyActive & 1) != 0) player.sendSystemMessage(Component.literal("Высокий уровень " + scaleName + ": скорость II и прыгучесть I."));
        if ((newlyActive & 2) != 0) player.sendSystemMessage(Component.literal("Очень высокий уровень " + scaleName + ": спешка I и ночное зрение."));
        if ((newlyActive & 4) != 0) player.sendSystemMessage(Component.literal("Пиковый уровень " + scaleName + ": сила I и сопротивление I."));
        if ((newlyActive & 8) != 0) player.sendSystemMessage(Component.literal("Низкий уровень " + scaleName + ": включена слабость."));
        if ((newlyActive & 16) != 0) player.sendSystemMessage(Component.literal("Низкий уровень " + scaleName + ": включены замедление и утомление."));
        s.putInt(DfKeys.DOPAMINE_EFFECT_NOTICE_MASK, mask);
        if ((mask & 1) != 0) {
            maintainEffect(dopamineEffects, player, MobEffects.MOVEMENT_SPEED, 45, 1);
            maintainEffect(dopamineEffects, player, MobEffects.JUMP, 45, 0);
        }
        if ((mask & 2) != 0) {
            maintainEffect(dopamineEffects, player, MobEffects.DIG_SPEED, 45, 0);
            maintainEffect(dopamineEffects, player, MobEffects.NIGHT_VISION, 45, 0);
        }
        if ((mask & 4) != 0) {
            maintainEffect(dopamineEffects, player, MobEffects.DAMAGE_BOOST, 45, 0);
            maintainEffect(dopamineEffects, player, MobEffects.DAMAGE_RESISTANCE, 45, 0);
        }
        if ((mask & 8) != 0) maintainEffect(dopamineEffects, player, MobEffects.WEAKNESS, 45, 0);
        if ((mask & 16) != 0) {
            maintainEffect(dopamineEffects, player, MobEffects.MOVEMENT_SLOWDOWN, 45, 0);
            maintainEffect(dopamineEffects, player, MobEffects.DIG_SLOWDOWN, 45, 0);
        }
    }

    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent.Post event) {
        if (!(event.player instanceof ServerPlayer p)) return;
        CompoundTag s = state(p);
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
                p.displayClientMessage(Component.literal("😵 Сахарный откат после фастфуда: −6 дофамина!").withStyle(ChatFormatting.YELLOW), true);
            }
        }
        applyHappinessEffects(p, s);
        applyNazarPodEffects(p, s);
        applyDanilaPodEffects(p, s);
        if (!GreyWorld.inside(p)) trackWalking(p, s);
        else walking.remove(p.getUUID());
        int happiness = Math.clamp(s.getInt(DfKeys.SUGAR_VISION_SECONDS), 0, HAPPINESS_BAR_MAX_SECONDS);
        boolean showHappinessBar = happiness > 0;
        if (showHappinessBar) mirrorHappinessToDopamine(s);
        else s.putBoolean(DfKeys.HAPPINESS_BAR_CONVERTED, false);
        ServerBossEvent bar = bars.get(p.getUUID());
        // Freedom removes all phone scales; temporary sugar bars are disabled after the ending.
        if (bar == null && !s.getBoolean(DfKeys.FREEDOM)) {
            bar = new ServerBossEvent(Component.literal("Дофамин"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
            bar.addPlayer(p);
            bars.put(p.getUUID(), bar);
        }
        if (bar != null && s.getBoolean(DfKeys.FREEDOM)) {
            bar.removeAllPlayers();
            bars.remove(p.getUUID());
        } else if (bar != null) {
            if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
            bar.setName(Component.literal(showHappinessBar ? "Счастье" : "Дофамин"));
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
        if (s.getBoolean(DfKeys.SPOTIFY_ACTIVE) && !s.getBoolean(DfKeys.SPOTIFY_PAUSED) && s.getInt(DfKeys.LIPSTICK_LEASE) > 0 && !GreyWorld.inside(p) && !NazarArena.inside(p)) {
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
        if (!s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.DI_BARGAIN) && !GreyWorld.inside(p) &&
            !NazarArena.inside(p) && hasPhone(p) && s.getInt(DfKeys.ADDICTION) >= 25 && !s.getBoolean(DfKeys.STORY_ADDICTION_NOTICE)) {
            s.putBoolean(DfKeys.STORY_ADDICTION_NOTICE, true);
            storyOctopus(p, "Обычные впечатления начинают надоедать? Мы всегда рядом, когда захочется чего-то нового.");
        }
        if (s.getBoolean(DfKeys.DI_BARGAIN) && !GreyWorld.inside(p) && !NazarArena.inside(p)) {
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
        if (s.getBoolean(DfKeys.FREEDOM) && !s.getBoolean(DfKeys.STORY_EPILOGUE_DONE) && !GreyWorld.inside(p) && !NazarArena.inside(p)) {
            int elapsed = s.getInt(DfKeys.STORY_EPILOGUE_SECONDS) + 1;
            s.putInt(DfKeys.STORY_EPILOGUE_SECONDS, elapsed);
            if (elapsed >= 60) {
                s.putBoolean(DfKeys.STORY_EPILOGUE_DONE, true);
                p.sendSystemMessage(Component.literal("Прошла минута. Ветер, шаги, обычные звуки мира — и больше никакой шкалы, за которой нужно следить."));
                p.sendSystemMessage(Component.literal("Свобода? Возможно, это только начало."));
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
        if (GreyWorld.inside(p)) { PhoneNetwork.sync(p); return; }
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
            if (band > previousBand) p.sendSystemMessage(Component.literal(band == 2
                ? "Дофамин критически низкий: " + dopamine + "%!"
                : "Дофамина осталось мало: " + dopamine + "%."));
            s.putInt(DfKeys.DOPAMINE_WARNING_BAND, band);
        } else if (showHappinessBar) {
            s.putInt(DfKeys.DOPAMINE_WARNING_BAND, 0);
        }
        PhoneNetwork.sync(p);
        if (ticks >= 1200) s.putInt(DfKeys.TICKS, 0);
    }

    static int sugarPrice(int type, CompoundTag s) {
        int base = type == 1 ? 3 : type == 2 ? 6 : type == 3 ? 12 : 0;
        if (base == 0) return 0;
        String key = type == 1 ? "sparkPurchases" : type == 2 ? "wavePurchases" : "blackPurchases";
        int purchases = s.getInt(key);
        return Math.min(60, base + purchases * 2);
    }

    private static void confirmOrder(ServerPlayer p, CompoundTag s) {
        int type = s.getInt(DfKeys.ORDER_CONFIRM);
        s.putInt(DfKeys.ORDER_CONFIRM, 0);
        int price = sugarPrice(type, s);
        if (price == 0 || s.getInt(DfKeys.ORDER) != 0) {
            message(p, "Нет доступного заказа для подтверждения.");
            return;
        }
        int dfc = Math.max(0, s.getInt(DfKeys.DF_COINS));
        if (dfc < price) {
            message(p, "Октопус принимает только DFC. Нужно " + price + " DFC, у вас " + dfc + ". Намайньте в приложении «Крипта».");
            return;
        }
        s.putInt(DfKeys.DF_COINS, dfc - price);
        p.getInventory().setChanged();
        s.putInt(DfKeys.ORDER, type);
        s.putInt(DfKeys.DELIVERY_TIMER, 30);
        message(p, s.getBoolean(DfKeys.DI_BARGAIN) ? "Заказ принят. Скоро сообщим координаты." : "Заказ принят. Доставка через 30 секунд игры.");
        octopusLine(s, s.getBoolean(DfKeys.DI_BARGAIN) ? "OCTOPUS: Подготовим тайник и пришлём координаты через 30 секунд." : "OCTOPUS: Заказ принят. Доставим через 30 секунд игры.");
        int purchases = s.getInt(DfKeys.OCTOPUS_PURCHASES) + 1;
        s.putInt(DfKeys.OCTOPUS_PURCHASES, purchases);
        String purchaseKey = type == 1 ? "sparkPurchases" : type == 2 ? "wavePurchases" : "blackPurchases";
        s.putInt(purchaseKey, s.getInt(purchaseKey) + 1);
        String reply = purchases == 1 ? "Спасибо за доверие. Надеемся, тебе станет легче." :
            purchases == 2 ? "С возвращением. Мы уже знаем, что тебе нравится." :
            purchases == 3 ? "Кажется, без нас стало сложнее? Не волнуйся, мы всегда рядом." :
            "OCTOPUS помнит каждый заказ. Мы знаем, что ты вернёшься.";
        storyOctopus(p, reply);
    }

    private static void deliverOrder(ServerPlayer p, CompoundTag s) {
        int type = s.getInt(DfKeys.ORDER);
        if (type == 0) return;
        int time = s.getInt(DfKeys.DELIVERY_TIMER);
        if (time > 0) { s.putInt(DfKeys.DELIVERY_TIMER, time - 1); return; }
        Item item = switch (type) {
            case 1 -> SPARK.get();
            case 2 -> WAVE.get();
            case 3 -> BLACK.get();
            default -> null;
        };
        if (item == null) return;
        if (s.getBoolean(DfKeys.DI_BARGAIN)) {
            if (GreyWorld.inside(p) || NazarArena.inside(p)) return;
            var level = (net.minecraft.server.level.ServerLevel)p.level();
            for (int attempt = 0; attempt < 80; attempt++) {
                double angle = p.getRandom().nextDouble() * Math.PI * 2;
                double radius = 12 + p.getRandom().nextDouble() * 12;
                int x = (int)Math.floor(p.getX() + Math.cos(angle) * radius);
                int z = (int)Math.floor(p.getZ() + Math.sin(angle) * radius);
                for (int offset = 0; offset <= 16; offset++) {
                    int dy = offset == 0 ? 0 : (offset % 2 == 1 ? (offset + 1) / 2 : -offset / 2);
                    var pos = new net.minecraft.core.BlockPos(x, p.blockPosition().getY() + dy, z);
                    if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos) ||
                        !level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above()) ||
                        !level.getBlockState(pos.below()).isSolidRender(level, pos.below())) continue;
                    var parcel = new net.minecraft.world.entity.item.ItemEntity(level, x + .5, pos.getY() + .15, z + .5, new ItemStack(item));
                    parcel.setGlowingTag(true);
                    parcel.setInvulnerable(true);
                    parcel.setUnlimitedLifetime();
                    parcel.setTarget(p.getUUID());
                    if (!level.addFreshEntity(parcel)) continue;
                    s.putInt(DfKeys.ORDER, 0);
                    String location = x + ", " + pos.getY() + ", " + z;
                    String note = "OCTOPUS: Заказ оставлен неподалёку: " + location + " (" + level.dimension().location() + "). Ищите подсвеченную наркоту.";
                    message(p, "Заказ на координатах: " + location);
                    octopusLine(s, note);
                    p.sendSystemMessage(Component.literal(note));
                    p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, .3f, 1.2f);
                    return;
                }
            }
            // Keep the paid order and retry when the player reaches suitable loaded terrain.
            s.putInt(DfKeys.DELIVERY_TIMER, 10);
            return;
        }
        if (p.getInventory().add(new ItemStack(item))) {
            s.putInt(DfKeys.ORDER, 0);
            message(p, "OCTOPUS доставил ваш заказ.");
            octopusLine(s, "OCTOPUS: Заказ доставлен в инвентарь. Спасибо, что выбрали нас.");
        }
    }

    /** Nazar's pod ran out: Karina-style chat nudge with a button that "messages" Danil. */
    private static void podBurnedNotice(ServerPlayer player) {
        player.sendSystemMessage(Component.literal("🔥 Испарик сгорел! Пора бы позвать Данила. ")
            .append(Component.literal("[Написать Данилу · чекушка]").withStyle(style -> style
                .withColor(net.minecraft.ChatFormatting.LIGHT_PURPLE)
                .withClickEvent(new net.minecraft.network.chat.ClickEvent(
                    net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND, "/podik danila")))));
    }

    private static final String DANILA_POD_TOKEN_TAG = "dfcraftDanilaToken";
    private static final String DANILA_POD_OWNER_TAG = "dfcraftDanilaOwner";
    private static final int DANILA_POD_DURATION_TICKS = 3 * 24000; // 3 in-game days
    private static final String DANILA_POD_EXPIRY_TAG = "dfcraftDanilaExpiryTick";
    private static final String DANILA_POD_TOKEN_STATE = "danilaPodToken";
    private static final String DANILA_POD_EXPIRY_STATE = "danilaPodExpiresAtTick";

    private static CompoundTag danilaPodData(ItemStack stack) {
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

    private static boolean expireDanilaPod(ServerPlayer player, CompoundTag s, boolean notify) {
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

    private static void smokePod(ServerPlayer player) {
        smokePod(player, false);
    }

    private static void smokePod(ServerPlayer player, boolean danilaFlavor) {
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

    private static void emitVaporBillow(ServerLevel level, ServerPlayer player, boolean danilaFlavor) {
        Vec3 look = player.getLookAngle();
        Vec3 origin = player.getEyePosition().add(look.scale(0.45)).subtract(0, 0.12, 0);
        level.sendParticles(ParticleTypes.WHITE_SMOKE, origin.x, origin.y, origin.z, 6, 0.16, 0.12, 0.16, 0.025);
        level.sendParticles(ParticleTypes.CLOUD, origin.x + look.x * 0.2, origin.y + look.y * 0.2, origin.z + look.z * 0.2,
            4, 0.18, 0.14, 0.18, 0.02);
        level.sendParticles(danilaFlavor ? DANILA_VAPE_DUST : NAZAR_VAPE_DUST,
            origin.x, origin.y, origin.z, 4, 0.16, 0.12, 0.16, 0.02);
    }

    private static final class OctopusSugar extends Item {
        private final int dopamine;
        private final int addiction;
        private final int kind;
        private OctopusSugar(int dopamine, int addiction, int kind) {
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
            if (GreyWorld.inside(p)) { message(p, "Наркота здесь не действует."); return InteractionResultHolder.fail(stack); }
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

    private static final class Shawarma extends Item {
        private Shawarma() {
            super(new Item.Properties().food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.8f).alwaysEdible().build()));
        }
        @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context,
                                              List<Component> tooltip, TooltipFlag flag) {
            super.appendHoverText(stack, context, tooltip, flag);
            tooltip.add(Component.translatable("item.dfcraft.shawarma.tooltip"));
        }
    }

    private static final class Banana extends Item {
        private Banana() {
            super(new Item.Properties().food(new FoodProperties.Builder()
                .nutrition(20).saturationModifier(1.0f).alwaysEdible().build()));
        }
        @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context,
                                              List<Component> tooltip, TooltipFlag flag) {
            super.appendHoverText(stack, context, tooltip, flag);
            tooltip.add(Component.translatable("item.dfcraft.banana.tooltip").withStyle(ChatFormatting.GREEN));
        }
    }

    private static final class NazarPod extends Item {
        private NazarPod(Properties properties) { super(properties); }
        @Override public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            super.appendHoverText(stack, context, tooltip, flag);
            tooltip.add(Component.translatable("item.dfcraft.nazar_pod.tooltip"));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
            if (GreyWorld.inside(p)) {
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

    private static final class DanilaPod extends Item {
        private DanilaPod(Properties properties) { super(properties); }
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
            if (GreyWorld.inside(p)) {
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

    private static final class Phone extends Item {
        private Phone(Properties properties) { super(properties); }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (level.isClientSide()) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> PhoneScreen::open);
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
        }
    }
}
