package ru.dfcraft;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/// Блоки мода и их предметы-блоки (F23, шаг 2). Реестры регистрирует DFcraft
/// в конструкторе; остальные предметы мода остаются в DFcraft.ITEMS.
public final class ModBlocks {
    private ModBlocks() { }

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, DFcraft.ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, DFcraft.ID);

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
}
