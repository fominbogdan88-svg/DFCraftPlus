package ru.dfcraft;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Map;

/** Server-authoritative protein/potassium balances with cleanly separated K+ sources and drainers. */
public final class NutritionSystem {
    public static final int MAX_PROTEIN_GRAMS = 200;
    public static final int MAX_POTASSIUM_MG = 5_000;
    public static final int HIGH_PROTEIN_GRAMS = 150;
    public static final int INITIAL_PROTEIN_GRAMS = 0;
    /** Start at the neutral reserve: a new player is neither fat nor skinny. */
    public static final int INITIAL_POTASSIUM_MG = 2_500;
    /** Level at which the character is "neutral": no fat belly, no horizontal shrinkage. */
    public static final int NEUTRAL_POTASSIUM_MG = 2_500;
    /** Below this level the player is fat: the belly bulges out and normal chest/leg armor stops fitting. */
    public static final int FAT_ARMOR_THRESHOLD_MG = 1_600;
    /** Fat mode slows potassium intake: food only tops up 40% of its listed value. */
    public static final double FOOD_POTASSIUM_GAIN = 0.4;
    private static final int LOW_POTASSIUM_ONSET_MG = NEUTRAL_POTASSIUM_MG;
    private static final String PROTEIN_KEY = "nutritionProteinGrams";
    private static final String POTASSIUM_KEY = "nutritionPotassiumMg";

    public enum FoodCategory { FAST_FOOD, HEALTHY, NEUTRAL }

    /** Clean nutrient profile: an item NEVER grants and drains potassium simultaneously. */
    public record Profile(int proteinGrams, int potassiumMg, int potassiumDrainMg) {
        public int potassiumChangeMg() { return potassiumMg > 0 ? potassiumMg : -potassiumDrainMg; }
    }

    /** Calculated hunger and nutrient values for any placeable block item. */
    public record BlockMeal(int hungerPoints, float saturationModifier, Profile nutrients) { }

    private static final Map<String, Profile> VANILLA_PROFILES = Map.ofEntries(
        // Healthy & natural potassium sources (potassiumDrainMg = 0)
        Map.entry("apple", new Profile(0, 120, 0)),
        Map.entry("golden_apple", new Profile(0, 180, 0)),
        Map.entry("enchanted_golden_apple", new Profile(0, 260, 0)),
        Map.entry("bread", new Profile(8, 115, 0)),
        Map.entry("baked_potato", new Profile(4, 535, 0)),
        Map.entry("potato", new Profile(2, 421, 0)),
        Map.entry("poisonous_potato", new Profile(2, 0, 220)),
        Map.entry("carrot", new Profile(1, 320, 0)),
        Map.entry("golden_carrot", new Profile(1, 240, 0)),
        Map.entry("beetroot", new Profile(2, 325, 0)),
        Map.entry("beetroot_soup", new Profile(5, 550, 0)),
        Map.entry("melon_slice", new Profile(1, 140, 0)),
        Map.entry("sweet_berries", new Profile(1, 90, 0)),
        Map.entry("glow_berries", new Profile(1, 110, 0)),
        Map.entry("chorus_fruit", new Profile(1, 250, 0)),
        Map.entry("dried_kelp", new Profile(3, 440, 0)),
        Map.entry("mushroom_stew", new Profile(5, 550, 0)),
        Map.entry("suspicious_stew", new Profile(4, 350, 0)),
        Map.entry("rabbit_stew", new Profile(20, 900, 0)),
        Map.entry("beef", new Profile(22, 318, 0)),
        Map.entry("cooked_beef", new Profile(26, 384, 0)),
        Map.entry("porkchop", new Profile(21, 350, 0)),
        Map.entry("cooked_porkchop", new Profile(27, 410, 0)),
        Map.entry("chicken", new Profile(20, 240, 0)),
        Map.entry("cooked_chicken", new Profile(26, 270, 0)),
        Map.entry("banana", new Profile(4, 1_200, 0)),
        Map.entry("mutton", new Profile(21, 310, 0)),
        Map.entry("cooked_mutton", new Profile(25, 330, 0)),
        Map.entry("rabbit", new Profile(29, 380, 0)),
        Map.entry("cooked_rabbit", new Profile(32, 430, 0)),
        Map.entry("cod", new Profile(18, 413, 0)),
        Map.entry("cooked_cod", new Profile(23, 413, 0)),
        Map.entry("salmon", new Profile(20, 490, 0)),
        Map.entry("cooked_salmon", new Profile(25, 526, 0)),
        Map.entry("tropical_fish", new Profile(17, 380, 0)),
        Map.entry("pufferfish", new Profile(17, 0, 350)),
        Map.entry("rotten_flesh", new Profile(6, 0, 300)),
        Map.entry("spider_eye", new Profile(1, 0, 180)),

        // Fast food & sugary potassium-draining items (potassiumMg = 0, potassiumDrainMg > 0)
        Map.entry("shawarma", new Profile(22, 0, 260)),
        Map.entry("pumpkin_pie", new Profile(4, 0, 320)),
        Map.entry("cake", new Profile(2, 0, 240)),
        Map.entry("cookie", new Profile(1, 0, 120)),
        Map.entry("honey_bottle", new Profile(0, 0, 90))
    );

    private NutritionSystem() { }

    static void initialize(CompoundTag state) {
        if (!state.contains(PROTEIN_KEY)) state.putInt(PROTEIN_KEY, INITIAL_PROTEIN_GRAMS);
        if (!state.contains(POTASSIUM_KEY)) state.putInt(POTASSIUM_KEY, INITIAL_POTASSIUM_MG);
        state.putInt(PROTEIN_KEY, Math.clamp(state.getInt(PROTEIN_KEY), 0, MAX_PROTEIN_GRAMS));
        state.putInt(POTASSIUM_KEY, Math.clamp(state.getInt(POTASSIUM_KEY), 0, MAX_POTASSIUM_MG));
    }

    public static int proteinGrams(CompoundTag state) {
        initialize(state);
        return state.getInt(PROTEIN_KEY);
    }

    public static int potassiumMg(CompoundTag state) {
        initialize(state);
        return state.getInt(POTASSIUM_KEY);
    }

    public static FoodCategory category(ItemStack stack) {
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        String path = key == null ? "" : key.getPath();
        if (path.equals("shawarma") || path.equals("cookie") || path.equals("cake")
            || path.equals("pumpkin_pie") || path.equals("honey_bottle")
            || hasAny(path, "burger", "fries", "pizza", "candy", "sweet", "donut", "chips")) {
            return FoodCategory.FAST_FOOD;
        }
        if (path.equals("apple") || path.equals("golden_apple") || path.equals("carrot")
            || path.equals("golden_carrot") || path.equals("melon_slice") || path.equals("banana")
            || path.equals("baked_potato") || path.equals("beetroot") || path.equals("beetroot_soup")
            || path.equals("cooked_salmon") || path.equals("cooked_cod") || path.equals("rabbit_stew")
            || path.equals("mushroom_stew") || path.equals("dried_kelp") || path.equals("sweet_berries")
            || path.equals("glow_berries")) {
            return FoodCategory.HEALTHY;
        }
        return FoodCategory.NEUTRAL;
    }

    /** Spend potassium (muscle work, air jumps, boss drain). Fails without changing anything if not enough is stored. */
    public static boolean spendPotassium(ServerPlayer player, int mg) {
        if (mg <= 0) return false;
        CompoundTag state = DFcraft.state(player);
        initialize(state);
        int current = state.getInt(POTASSIUM_KEY);
        if (current < mg) return false;
        state.putInt(POTASSIUM_KEY, current - mg);
        return true;
    }

    /** Forced loss (boss drain, honey): drains up to {@code mg}, never below zero. Returns what was actually removed. */
    public static int drainPotassium(ServerPlayer player, int mg) {
        if (mg <= 0) return 0;
        CompoundTag state = DFcraft.state(player);
        initialize(state);
        int current = state.getInt(POTASSIUM_KEY);
        int removed = Math.min(current, mg);
        state.putInt(POTASSIUM_KEY, current - removed);
        return removed;
    }

    /** Spend stored protein without allowing the balance to go negative. */
    public static boolean spendProtein(ServerPlayer player, int grams) {
        if (grams <= 0) return false;
        CompoundTag state = DFcraft.state(player);
        initialize(state);
        int current = state.getInt(PROTEIN_KEY);
        if (current < grams) return false;
        int remaining = current - grams;
        state.putInt(PROTEIN_KEY, remaining);
        if (remaining < MAX_PROTEIN_GRAMS) state.putInt(DfKeys.PROTEIN_EXCESS_TICKS, 0);
        return true;
    }

    /** Continuous low-potassium severity: zero at the starting reserve and one at depletion. */
    public static double lowPotassiumSeverity(int potassiumMg) {
        int safe = Math.clamp(potassiumMg, 0, MAX_POTASSIUM_MG);
        return Math.clamp((LOW_POTASSIUM_ONSET_MG - safe) / (double) LOW_POTASSIUM_ONSET_MG, 0.0, 1.0);
    }

    /** Horizontal player width multiplier: unchanged at the neutral reserve, 30% narrower at the cap. */
    public static double potassiumWidthScale(int potassiumMg) {
        int safe = Math.clamp(potassiumMg, 0, MAX_POTASSIUM_MG);
        double severity = Math.clamp((safe - NEUTRAL_POTASSIUM_MG) /
            (double) (MAX_POTASSIUM_MG - NEUTRAL_POTASSIUM_MG), 0.0, 1.0);
        return 1.0 - severity * 0.30;
    }

    /** Fat severity: zero from {@link #FAT_ARMOR_THRESHOLD_MG} upwards, one at an empty potassium bar. */
    public static double fatSeverity(int potassiumMg) {
        int safe = Math.clamp(potassiumMg, 0, MAX_POTASSIUM_MG);
        return Math.clamp((FAT_ARMOR_THRESHOLD_MG - safe) / (double) FAT_ARMOR_THRESHOLD_MG, 0.0, 1.0);
    }

    /** True while the player is fat, i.e. normal chest/leg armor no longer fits. */
    public static boolean isFat(int potassiumMg) {
        return potassiumMg < FAT_ARMOR_THRESHOLD_MG;
    }

    /** Extra hitbox width for the belly: 1.0 at the threshold, up to +25% at an empty bar. */
    public static double fatHitboxScale(int potassiumMg) {
        return 1.0 + 0.25 * fatSeverity(potassiumMg);
    }

    /** Dopamine decay multiplier in fat mode: ×1 at the threshold, ×2.5 at an empty bar. */
    public static double fatDopamineDecayMultiplier(int potassiumMg) {
        return 1.0 + 1.5 * fatSeverity(potassiumMg);
    }

    /** Gain penalty is applied at consume() time (only while fat), so profiles keep their listed values. */
    private static Profile scaleGain(Profile profile) {
        return profile;
    }

    /** Visual bulk width multiplier from Protein (1.0 at 0g up to 1.16 at 200g). */
    public static double proteinBulkScale(int proteinGrams) {
        int safe = Math.clamp(proteinGrams, 0, MAX_PROTEIN_GRAMS);
        return 1.0 + 0.16 * (safe / (double) MAX_PROTEIN_GRAMS);
    }

    /** Returns a clean non-overlapping nutrient profile for any edible item. */
    public static Profile profile(ItemStack stack) {
        if (stack.is(Items.CAKE)) return VANILLA_PROFILES.get(DfKeys.CAKE);
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food == null) {
            BlockMeal blockMeal = blockMeal(stack);
            return blockMeal == null ? null : blockMeal.nutrients();
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        String path = key == null ? "" : key.getPath();
        Profile known = VANILLA_PROFILES.get(path);
        if (known != null) return scaleGain(known);

        int nutrition = Math.max(1, food.nutrition());
        boolean proteinRich = hasAny(path, "beef", "pork", "chicken", "mutton", "rabbit", "cod", "salmon", "fish", "meat", "egg");
        int protein = proteinRich ? 4 + nutrition * 3 : hasAny(path, "stew", "soup", "bread")
            ? nutrition * 2 : Math.max(1, nutrition / 2);
        boolean drainer = hasAny(path, "cookie", "cake", "pie", "honey", "candy", "sweet", "sugar", "shawarma", "burger", "cola");
        if (drainer) {
            return new Profile(protein, 0, Math.max(80, nutrition * 60));
        }
        int potassium = nutrition * 110 + (hasAny(path, "fruit", "berry", "berries", "vegetable", "carrot", "potato") ? 100 : 0);
        return scaleGain(new Profile(protein, potassium, 0));
    }

    public static BlockMeal blockMeal(ItemStack stack) {
        if (stack.is(Items.CAKE)) return new BlockMeal(2, 0.1f, VANILLA_PROFILES.get(DfKeys.CAKE));
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food != null) return new BlockMeal(food.nutrition(), food.saturation(), profile(stack));
        if (!(stack.getItem() instanceof BlockItem)) return null;

        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        String path = key == null ? "" : key.getPath();
        boolean richPlant = hasAny(path, "hay", "wheat", "mushroom", "fungus", "kelp", "bamboo",
            "melon", "pumpkin", "carrot", "potato", "beetroot", "nether_wart", "cocoa", "sugar_cane");
        boolean plant = richPlant || hasAny(path, "leaves", "moss", "grass", "flower", "vine", "root",
            "cactus", "sapling", "bush", "berry", "wood", "log", "planks", "sponge", "wool", "honey");
        boolean mineral = hasAny(path, "stone", "deepslate", "ore", "iron", "gold", "copper", "diamond",
            "emerald", "lapis", "redstone", "quartz", "amethyst", "netherite", "obsidian", "andesite",
            "diorite", "granite", "blackstone", "basalt", "tuff", "calcite");
        boolean softNatural = hasAny(path, "dirt", "sand", "clay", "mud", "snow", "ice", "slime");

        int hunger = richPlant ? 4 : plant || softNatural ? 2 : 1;
        int protein = hasAny(path, "wool", "honey") ? 4 : richPlant ? 2 + hunger * 2 : plant ? 2 : 0;
        int potassium = plant ? 120 + hunger * 100 : mineral ? 15 : 25 + hunger * 25;
        // Sweet/salty/absorbent blocks flush potassium out of the body instead of adding it.
        if (path.equals("honey_block")) potassium = -2450;      // almost zeroes the K+ bar
        else if (path.equals("slime_block")) potassium = -1200;
        else if (path.equals("sponge") || path.equals("wet_sponge")) potassium = -800;
        else if (hasAny(path, "sugar", "cake")) potassium = -300;
        float saturation = richPlant ? 0.35f : plant ? 0.20f : softNatural ? 0.10f : 0.05f;
        return new BlockMeal(hunger, saturation,
            scaleGain(new Profile(protein, Math.max(0, potassium), Math.max(0, -potassium))));
    }

    static void consume(ServerPlayer player, ItemStack stack) {
        Profile profile = profile(stack);
        if (profile == null) return;
        CompoundTag state = DFcraft.state(player);
        initialize(state);
        int protein = Math.clamp(state.getInt(PROTEIN_KEY) + Math.max(0, profile.proteinGrams()),
            0, MAX_PROTEIN_GRAMS);
        state.putInt(PROTEIN_KEY, protein);
        if (protein < MAX_PROTEIN_GRAMS) state.putInt(DfKeys.PROTEIN_EXCESS_TICKS, 0);
        int currentK = state.getInt(POTASSIUM_KEY);
        int change = profile.potassiumChangeMg();
        // Fat mode slows recovery; a healthy player gets the full listed value.
        if (change > 0 && isFat(currentK)) change = (int) Math.round(change * FOOD_POTASSIUM_GAIN);
        state.putInt(POTASSIUM_KEY, Math.clamp(currentK + change, 0, MAX_POTASSIUM_MG));
    }

    private static boolean hasAny(String text, String... parts) {
        for (String part : parts) if (text.contains(part)) return true;
        return false;
    }
}
