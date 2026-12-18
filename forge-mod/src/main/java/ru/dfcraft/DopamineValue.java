package ru.dfcraft;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.ShulkerBoxBlock;

import java.util.HashMap;
import java.util.Map;

/**
 * Цена любого предмета игры в «дофамине» (ДП). Единая шкала для апгрейдера, колеса и всех кликеров.
 *
 * <p>Принципы: сырьё оценивается по таблице материалов (1 слиток железа = 6 ДП, алмаз = 40,
 * незерит = 160); инструменты и броня — сумма материала по рецепту; блоки материалов — ×9;
 * еда — по сытности; уникальные предметы мода и редкие ванильные предметы — отдельной таблицей;
 * всё остальное — по редкости и стаку. Чем реже и сложнее предмет, тем дороже.
 */
public final class DopamineValue {
    public static final int MAX_PRICE = 5000;

    private static final Map<String, Integer> FIXED = new HashMap<>();
    private static final Map<String, Integer> MATERIAL = new HashMap<>();
    private static final Map<String, Integer> TOOL_UNITS = new HashMap<>();
    private static final Map<String, Integer> TIER = new HashMap<>();

    static {
        // --- предметы мода DFcraft ---
        fixed("dfcraft:banana", 8); fixed("dfcraft:shawarma", 14); fixed("dfcraft:energy_drink", 16);
        fixed("dfcraft:vodka_husky", 60); fixed("dfcraft:powerbank", 45); fixed("dfcraft:phone", 120);
        fixed("dfcraft:sandevistan", 500); fixed("dfcraft:charging_dock", 60); fixed("dfcraft:detox_safe", 90);
        fixed("dfcraft:holed_melon", 12); fixed("dfcraft:octopus_banner", 10);
        fixed("dfcraft:sugar_spark", 25); fixed("dfcraft:sugar_wave", 40); fixed("dfcraft:sugar_black", 60);
        fixed("dfcraft:nazar_pod", 70); fixed("dfcraft:danila_pod", 70); fixed("dfcraft:nazar_badge", 150);
        fixed("dfcraft:cyber_scooter", 220); fixed("dfcraft:sports_car", 350); fixed("dfcraft:hype_crate", 80);
        fixed("dfcraft:cyber_sneakers", 130); fixed("dfcraft:stream_camera", 110);
        fixed("dfcraft:surge_pickaxe", 110); fixed("dfcraft:surge_axe", 110); fixed("dfcraft:surge_shovel", 60);
        fixed("dfcraft:surge_hoe", 70); fixed("dfcraft:surge_sword", 100);
        fixed("dfcraft:surge_netherite_pickaxe", 420); fixed("dfcraft:surge_netherite_axe", 420);
        fixed("dfcraft:surge_netherite_shovel", 240); fixed("dfcraft:surge_netherite_sword", 380);
        fixed("dfcraft:fat_leather_chestplate", 30); fixed("dfcraft:fat_golden_chestplate", 120);
        fixed("dfcraft:fat_netherite_chestplate", 480);
        fixed("dfcraft:phone_grown_1", 1); fixed("dfcraft:phone_grown_2", 1); fixed("dfcraft:phone_grown_3", 1);

        // --- редкие ванильные предметы ---
        fixed("minecraft:dragon_egg", 1000); fixed("minecraft:nether_star", 400); fixed("minecraft:beacon", 600);
        fixed("minecraft:elytra", 450); fixed("minecraft:totem_of_undying", 200); fixed("minecraft:trident", 220);
        fixed("minecraft:heart_of_the_sea", 300); fixed("minecraft:nautilus_shell", 40);
        fixed("minecraft:enchanted_golden_apple", 250); fixed("minecraft:golden_apple", 45);
        fixed("minecraft:echo_shard", 60); fixed("minecraft:recovery_compass", 120);
        fixed("minecraft:wither_skeleton_skull", 180); fixed("minecraft:dragon_head", 300);
        fixed("minecraft:creeper_head", 60); fixed("minecraft:zombie_head", 50); fixed("minecraft:skeleton_skull", 50);
        fixed("minecraft:player_head", 50); fixed("minecraft:piglin_head", 60);
        fixed("minecraft:conduit", 350); fixed("minecraft:mace", 380); fixed("minecraft:heavy_core", 90);
        fixed("minecraft:shulker_shell", 30); fixed("minecraft:ender_pearl", 14); fixed("minecraft:ender_eye", 24);
        fixed("minecraft:blaze_rod", 10); fixed("minecraft:blaze_powder", 5); fixed("minecraft:ghast_tear", 25);
        fixed("minecraft:breeze_rod", 12); fixed("minecraft:wind_charge", 4); fixed("minecraft:slime_ball", 3);
        fixed("minecraft:phantom_membrane", 8); fixed("minecraft:rabbit_foot", 10); fixed("minecraft:turtle_scute", 10);
        fixed("minecraft:armadillo_scute", 8); fixed("minecraft:prismarine_shard", 3); fixed("minecraft:prismarine_crystals", 4);
        fixed("minecraft:netherite_scrap", 60); fixed("minecraft:ancient_debris", 70); fixed("minecraft:netherite_ingot", 160);
        fixed("minecraft:enchanted_book", 40); fixed("minecraft:experience_bottle", 20); fixed("minecraft:name_tag", 20);
        fixed("minecraft:saddle", 40); fixed("minecraft:lead", 6); fixed("minecraft:diamond_horse_armor", 80);
        fixed("minecraft:golden_horse_armor", 40); fixed("minecraft:iron_horse_armor", 20); fixed("minecraft:leather_horse_armor", 6);
        fixed("minecraft:wolf_armor", 30); fixed("minecraft:sculk_catalyst", 50); fixed("minecraft:sculk_shrieker", 35);
        fixed("minecraft:sculk_sensor", 20); fixed("minecraft:reinforced_deepslate", 200); fixed("minecraft:spawner", 300);
        fixed("minecraft:trial_spawner", 200); fixed("minecraft:vault", 120); fixed("minecraft:trial_key", 25);
        fixed("minecraft:ominous_trial_key", 80); fixed("minecraft:ominous_bottle", 30); fixed("minecraft:end_crystal", 90);
        fixed("minecraft:respawn_anchor", 80); fixed("minecraft:lodestone", 70); fixed("minecraft:crying_obsidian", 8);
        fixed("minecraft:obsidian", 5); fixed("minecraft:end_portal_frame", 500); fixed("minecraft:command_block", 2000);
        fixed("minecraft:bedrock", 2000); fixed("minecraft:barrier", 2000); fixed("minecraft:debug_stick", 2000);
        fixed("minecraft:knowledge_book", 2000); fixed("minecraft:structure_block", 2000);
        fixed("minecraft:jigsaw", 2000); fixed("minecraft:light", 2000);
        fixed("minecraft:bundle", 15); fixed("minecraft:shield", 14); fixed("minecraft:crossbow", 18);
        fixed("minecraft:bow", 8); fixed("minecraft:arrow", 1); fixed("minecraft:spectral_arrow", 3);
        fixed("minecraft:tipped_arrow", 6); fixed("minecraft:fishing_rod", 6); fixed("minecraft:flint_and_steel", 7);
        fixed("minecraft:shears", 12); fixed("minecraft:compass", 14); fixed("minecraft:clock", 26);
        fixed("minecraft:spyglass", 30); fixed("minecraft:brush", 12); fixed("minecraft:carrot_on_a_stick", 6);
        fixed("minecraft:warped_fungus_on_a_stick", 8); fixed("minecraft:elytra_dummy", 1);
        fixed("minecraft:diamond_block", 360); fixed("minecraft:netherite_block", 1440);
        fixed("minecraft:enchanting_table", 80); fixed("minecraft:anvil", 60); fixed("minecraft:ender_chest", 70);
        fixed("minecraft:brewing_stand", 18); fixed("minecraft:cauldron", 15); fixed("minecraft:jukebox", 50);
        fixed("minecraft:tnt", 14); fixed("minecraft:piston", 10); fixed("minecraft:sticky_piston", 14);
        fixed("minecraft:observer", 9); fixed("minecraft:hopper", 14); fixed("minecraft:dispenser", 9);
        fixed("minecraft:dropper", 8); fixed("minecraft:daylight_detector", 16); fixed("minecraft:crafter", 16);
        fixed("minecraft:chest", 4); fixed("minecraft:trapped_chest", 6); fixed("minecraft:barrel", 4);
        fixed("minecraft:crafting_table", 3); fixed("minecraft:furnace", 3); fixed("minecraft:blast_furnace", 22);
        fixed("minecraft:smoker", 8); fixed("minecraft:beehive", 12); fixed("minecraft:honeycomb", 4);
        fixed("minecraft:wither_rose", 25); fixed("minecraft:torchflower", 8); fixed("minecraft:pitcher_plant", 8);
        fixed("minecraft:sniffer_egg", 120); fixed("minecraft:turtle_egg", 30); fixed("minecraft:frogspawn", 8);
        fixed("minecraft:dragon_breath", 40); fixed("minecraft:glass_bottle", 2); fixed("minecraft:potion", 12);
        fixed("minecraft:splash_potion", 16); fixed("minecraft:lingering_potion", 24);
        fixed("minecraft:written_book", 6); fixed("minecraft:writable_book", 8); fixed("minecraft:book", 3);
        fixed("minecraft:filled_map", 8); fixed("minecraft:map", 8); fixed("minecraft:firework_rocket", 3);
        fixed("minecraft:firework_star", 4); fixed("minecraft:leather", 2); fixed("minecraft:string", 1);
        fixed("minecraft:feather", 1); fixed("minecraft:bone", 1); fixed("minecraft:gunpowder", 2);
        fixed("minecraft:ink_sac", 2); fixed("minecraft:glow_ink_sac", 4); fixed("minecraft:spider_eye", 2);
        fixed("minecraft:fermented_spider_eye", 4); fixed("minecraft:magma_cream", 6); fixed("minecraft:glowstone_dust", 3);
        fixed("minecraft:glowstone", 12); fixed("minecraft:nether_wart", 3); fixed("minecraft:glistering_melon_slice", 8);
        fixed("minecraft:golden_carrot", 12); fixed("minecraft:end_rod", 6); fixed("minecraft:chorus_fruit", 4);
        fixed("minecraft:popped_chorus_fruit", 5); fixed("minecraft:purpur_block", 3);

        fixed("minecraft:bucket", 19); fixed("minecraft:water_bucket", 20); fixed("minecraft:lava_bucket", 22);
        fixed("minecraft:milk_bucket", 21); fixed("minecraft:powder_snow_bucket", 22); fixed("minecraft:iron_bars", 4);
        fixed("minecraft:iron_door", 12); fixed("minecraft:iron_trapdoor", 24); fixed("minecraft:chain", 3);
        fixed("minecraft:cauldron_dummy", 1); fixed("minecraft:rail", 2); fixed("minecraft:powered_rail", 8);
        fixed("minecraft:detector_rail", 4); fixed("minecraft:activator_rail", 4); fixed("minecraft:heavy_weighted_pressure_plate", 12);
        fixed("minecraft:light_weighted_pressure_plate", 24); fixed("minecraft:lightning_rod", 9);
        fixed("minecraft:redstone_torch", 3); fixed("minecraft:redstone_lamp", 10); fixed("minecraft:repeater", 8);
        fixed("minecraft:comparator", 12); fixed("minecraft:lever", 2); fixed("minecraft:tripwire_hook", 5);

        // --- материалы: цена «слитка» (единицы для инструментов/брони и блоков) ---
        MATERIAL.put("iron", 6); MATERIAL.put("gold", 12); MATERIAL.put("copper", 3); MATERIAL.put("diamond", 40);
        MATERIAL.put("emerald", 18); MATERIAL.put("netherite", 160); MATERIAL.put("lapis", 4); MATERIAL.put("redstone", 2);
        MATERIAL.put("coal", 3); MATERIAL.put("quartz", 4); MATERIAL.put("amethyst", 5);
        // --- материалы инструментов и брони ---
        TIER.put("wooden", 1); TIER.put("stone", 1); TIER.put("leather", 2); TIER.put("chainmail", 5);
        TIER.put("iron", 6); TIER.put("golden", 12); TIER.put("diamond", 40); TIER.put("netherite", 160);
        TIER.put("turtle", 6);
        // --- сколько «единиц материала» нужно на предмет ---
        TOOL_UNITS.put("sword", 2); TOOL_UNITS.put("axe", 3); TOOL_UNITS.put("pickaxe", 3);
        TOOL_UNITS.put("shovel", 1); TOOL_UNITS.put("hoe", 2); TOOL_UNITS.put("helmet", 5);
        TOOL_UNITS.put("chestplate", 8); TOOL_UNITS.put("leggings", 7); TOOL_UNITS.put("boots", 4);
    }

    private DopamineValue() { }

    private static void fixed(String id, int price) { FIXED.put(id, price); }

    /** Предметы, которые телефон никогда не принимает: сам телефон, сандевистан и шалкеры. */
    public static boolean forbidden(ItemStack stack) {
        if (stack.isEmpty()) return true;
        if (stack.is(DFcraft.PHONE.get()) || stack.is(DFcraft.SANDEVISTAN.get())) return true;
        return stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof ShulkerBoxBlock;
    }

    /** Цена ОДНОЙ штуки в ДП (0 — предмет не принимается). Учитывает чары и износ. */
    public static int price(ItemStack stack) {
        if (forbidden(stack)) return 0;
        int base = basePrice(stack.getItem(), stack);
        if (stack.isDamageableItem() && stack.getMaxDamage() > 0) {
            double left = 1.0 - stack.getDamageValue() / (double) stack.getMaxDamage();
            base = (int) Math.round(base * (0.4 + 0.6 * left));
        }
        int levels = 0;
        ItemEnchantments ench = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (var entry : ench.entrySet()) levels += entry.getIntValue();
        ItemEnchantments stored = stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (var entry : stored.entrySet()) levels += entry.getIntValue();
        return Math.clamp(base + levels * 12, 1, MAX_PRICE);
    }

    /** Цена по умолчанию для вида предмета (без чар и износа) — для списков и таблиц. */
    public static int price(Item item) { return price(new ItemStack(item)); }

    private static int basePrice(Item item, ItemStack stack) {
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
        String full = key.toString();
        Integer fixed = FIXED.get(full);
        if (fixed != null) return fixed;
        String path = key.getPath();

        // Инструменты и броня: <материал>_<вид>
        int us = path.indexOf('_');
        if (us > 0) {
            Integer tier = TIER.get(path.substring(0, us));
            Integer units = TOOL_UNITS.get(path.substring(us + 1));
            if (tier != null && units != null) return units * tier + 2;
        }
        if (path.endsWith("_horse_armor") || path.equals("turtle_helmet")) return 20;
        if (path.endsWith("_spawn_egg")) return 60;
        if (path.startsWith("music_disc_")) return path.equals("music_disc_pigstep") || path.equals("music_disc_otherside")
            ? 70 : 35;
        if (path.equals("disc_fragment_5")) return 12;
        if (path.endsWith("_pottery_sherd")) return 12;
        if (path.endsWith("_banner_pattern")) return path.equals("piglin_banner_pattern") ? 50 : 10;
        if (path.endsWith("_smithing_template")) return path.equals("netherite_upgrade_smithing_template") ? 120 : 30;
        if (path.endsWith("_boat") || path.endsWith("_chest_boat") || path.endsWith("_raft")) return 6;
        if (path.endsWith("_minecart") || path.equals("minecart")) return 12;
        if (path.endsWith("_bed")) return 8;
        if (path.endsWith("_candle")) return 3;
        if (path.endsWith("_dye")) return 2;
        if (path.endsWith("_banner")) return 7;
        if (path.endsWith("_sign") || path.endsWith("_hanging_sign")) return 3;
        if (path.endsWith("_shulker_box") || path.equals("shulker_box")) return 70;

        // Материалы и их блоки/руды
        String mat = materialOf(path);
        if (mat != null) {
            int unit = MATERIAL.get(mat);
            if (path.startsWith("raw_") && path.endsWith("_block")) return unit * 8;
            if (path.startsWith("raw_")) return Math.max(1, unit - 1);
            if (path.endsWith("_block") && !path.contains("_ore")) return unit * 9;
            if (path.endsWith("_ore")) return unit + 2;
            if (path.endsWith("_nugget")) return Math.max(1, unit / 9 + 1);
            if (path.endsWith("_ingot") || path.equals(mat) || path.equals("copper") || path.equals("redstone")
                || path.equals("coal") || path.equals("diamond") || path.equals("emerald")) return unit;
            if (path.equals("lapis_lazuli") || path.equals("amethyst_shard") || path.equals("quartz")) return unit;
        }
        if (path.equals("charcoal")) return 2;

        // Еда — по сытности
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food != null) {
            return Math.max(2, 2 + food.nutrition() * 2 + Math.round(food.saturation()));
        }

        // Блоки без особой цены
        if (item instanceof BlockItem) {
            return switch (stack.getRarity()) {
                case COMMON -> item.getDefaultMaxStackSize() >= 64 ? 1 : 3;
                case UNCOMMON -> 12;
                case RARE -> 40;
                case EPIC -> 120;
            };
        }
        // Остальное — по редкости и стаку
        int byRarity = switch (stack.getRarity()) {
            case COMMON -> 2;
            case UNCOMMON -> 14;
            case RARE -> 45;
            case EPIC -> 130;
        };
        if (item.getDefaultMaxStackSize() == 1) byRarity *= 2;
        return byRarity;
    }

    private static String materialOf(String path) {
        for (String m : MATERIAL.keySet()) {
            if (path.equals(m) || path.startsWith(m + "_") || path.startsWith("raw_" + m)
                || path.startsWith("deepslate_" + m) || path.startsWith("nether_" + m)
                || path.startsWith("waxed_") && path.contains(m)) {
                // «iron_bars», «iron_door» и т.п. считаются как ингредиенты материала ниже по таблице
                if (path.equals(m + "_bars") || path.contains("_door") || path.contains("_trapdoor")
                    || path.contains("_pressure_plate") || path.contains("_chain") || path.contains("_golem")
                    || path.contains("_helmet") || path.contains("_chestplate") || path.contains("_leggings")
                    || path.contains("_boots") || path.contains("_sword") || path.contains("_pickaxe")
                    || path.contains("_axe") || path.contains("_shovel") || path.contains("_hoe")) {
                    return null;
                }
                return m;
            }
        }
        return null;
    }
}
