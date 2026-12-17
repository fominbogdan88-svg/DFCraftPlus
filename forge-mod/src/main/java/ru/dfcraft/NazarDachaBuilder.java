package ru.dfcraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.UUID;

/** Builds the detailed 48x48 multi-building Nazar's Dacha arena (Mansion, Bathhouse, Outhouse, Shed, Gazebo & Yard). */
public final class NazarDachaBuilder {
    public static final int[][] RELAYS = {{24, 66, 17}, {13, 65, 22}, {35, 65, 22}};
    public static final int[] FINAL_CORE = {24, 65, 28};
    public static final int[][] LECTERNS = {{20, 66, 17}, {13, 65, 25}, {35, 65, 25}};
    public static final int[] PLAYER_SPAWN = {24, 65, 44};
    public static final int[] BOSS_SPAWN = {24, 65, 20};

    private NazarDachaBuilder() { }

    private static int ox(UUID id) { return ((int) (id.getMostSignificantBits() & 0x3ffffL) - 131072) * 64; }
    private static int oz(UUID id) { return ((int) (id.getLeastSignificantBits() & 0x3ffffL) - 131072) * 64; }

    public static BlockPos pos(UUID host, int x, int y, int z) {
        return new BlockPos(ox(host) + x, y, oz(host) + z);
    }

    private static void set(ServerLevel lvl, UUID host, int x, int y, int z, Block b) {
        lvl.setBlockAndUpdate(pos(host, x, y, z), b.defaultBlockState());
    }

    private static void setState(ServerLevel lvl, UUID host, int x, int y, int z, BlockState st) {
        lvl.setBlockAndUpdate(pos(host, x, y, z), st);
    }

    private static void fill(ServerLevel lvl, UUID host, int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    set(lvl, host, x, y, z, b);
                }
            }
        }
    }

    public static void build(ServerLevel lvl, UUID host) {
        // 1. Clear airspace & lay lush grass courtyard + bedrock subfloor
        fill(lvl, host, 0, 63, 0, 48, 63, 48, Blocks.STONE_BRICKS);
        fill(lvl, host, 0, 64, 0, 48, 64, 48, Blocks.GRASS_BLOCK);
        fill(lvl, host, 0, 65, 0, 48, 82, 48, Blocks.AIR);
        // Invisible perimeter so nobody can fall or jump off the map (north/south/west/east walls, roof).
        fill(lvl, host, -1, 62, -1, 49, 62, 49, Blocks.BARRIER);
        fill(lvl, host, -1, 63, -1, -1, 90, 49, Blocks.BARRIER);
        fill(lvl, host, 49, 63, -1, 49, 90, 49, Blocks.BARRIER);
        fill(lvl, host, 0, 63, -1, 48, 90, -1, Blocks.BARRIER);
        fill(lvl, host, 0, 63, 49, 48, 90, 49, Blocks.BARRIER);
        fill(lvl, host, -1, 91, -1, 49, 91, 49, Blocks.BARRIER);

        // Gravel & cobblestone walkways connecting Gate -> Gazebo -> Mansion, Bathhouse, Shed & Outhouse
        fill(lvl, host, 22, 64, 17, 26, 64, 47, Blocks.COBBLESTONE);
        fill(lvl, host, 23, 64, 18, 25, 64, 46, Blocks.STONE_BRICKS);
        fill(lvl, host, 12, 64, 21, 36, 64, 24, Blocks.GRAVEL);
        fill(lvl, host, 26, 64, 37, 40, 64, 38, Blocks.GRAVEL);

        // Perimeter Dacha fence + stone brick pillars + front entry arch
        for (int i = 0; i <= 48; i++) {
            boolean pillar = i % 6 == 0;
            Block edge = pillar ? Blocks.STONE_BRICKS : Blocks.SPRUCE_FENCE;
            set(lvl, host, i, 65, 0, edge);
            set(lvl, host, i, 65, 48, edge);
            set(lvl, host, 0, 65, i, edge);
            set(lvl, host, 48, 65, i, edge);
            if (pillar) {
                set(lvl, host, i, 66, 0, Blocks.STONE_BRICKS);
                set(lvl, host, i, 67, 0, Blocks.LANTERN);
                set(lvl, host, i, 66, 48, Blocks.STONE_BRICKS);
                set(lvl, host, i, 67, 48, Blocks.LANTERN);
                set(lvl, host, 0, 66, i, Blocks.STONE_BRICKS);
                set(lvl, host, 0, 67, i, Blocks.LANTERN);
                set(lvl, host, 48, 66, i, Blocks.STONE_BRICKS);
                set(lvl, host, 48, 67, i, Blocks.LANTERN);
            }
        }
        // Front entry arch clear opening
        fill(lvl, host, 22, 65, 48, 26, 67, 48, Blocks.AIR);
        fill(lvl, host, 21, 65, 48, 21, 68, 48, Blocks.BRICKS);
        fill(lvl, host, 27, 65, 48, 27, 68, 48, Blocks.BRICKS);
        fill(lvl, host, 21, 69, 48, 27, 69, 48, Blocks.DARK_OAK_SLAB);

        // 2. ОСОБНЯК (Handsome 2-Story Mansion, x=16..32, z=4..16)
        fill(lvl, host, 16, 64, 4, 32, 64, 16, Blocks.STONE_BRICKS);
        // Ground floor & upper floor walls
        for (int x = 16; x <= 32; x++) {
            for (int z = 4; z <= 16; z++) {
                boolean wall = x == 16 || x == 32 || z == 4 || z == 16;
                boolean corner = (x == 16 || x == 32) && (z == 4 || z == 16);
                for (int y = 65; y <= 72; y++) {
                    if (y == 69 && !wall) {
                        set(lvl, host, x, y, z, Blocks.SPRUCE_PLANKS);
                    } else if (wall) {
                        boolean doorGap = z == 16 && x >= 23 && x <= 25 && y >= 66 && y <= 67;
                        boolean win = (y == 67 || y == 71) && ((z == 16 && (x == 19 || x == 29)) || ((x == 16 || x == 32) && (z == 8 || z == 12)));
                        Block b = doorGap ? Blocks.AIR : win ? Blocks.GLASS_PANE : corner ? Blocks.DARK_OAK_LOG : (y <= 68 ? Blocks.BRICKS : Blocks.WHITE_CONCRETE);
                        set(lvl, host, x, y, z, b);
                    }
                }
            }
        }
        // Mansion Front Porch + Balcony
        fill(lvl, host, 19, 65, 16, 29, 65, 18, Blocks.POLISHED_ANDESITE);
        set(lvl, host, 20, 66, 18, Blocks.DARK_OAK_FENCE);
        set(lvl, host, 28, 66, 18, Blocks.DARK_OAK_FENCE);
        set(lvl, host, 20, 67, 18, Blocks.LANTERN);
        set(lvl, host, 28, 67, 18, Blocks.LANTERN);
        // Mansion Pitched Roof + Chimney
        for (int step = 0; step <= 4; step++) {
            int ry = 73 + step;
            fill(lvl, host, 15 + step, ry, 3 + step, 33 - step, ry, 17 - step,
                step == 4 ? Blocks.DARK_OAK_SLAB : Blocks.DARK_OAK_PLANKS);
        }
        fill(lvl, host, 29, 73, 6, 30, 78, 7, Blocks.BRICKS);
        set(lvl, host, 29, 79, 6, Blocks.CAMPFIRE);
        // Mansion Interior Details (fireplace, red carpet, bookshelves)
        fill(lvl, host, 22, 65, 6, 26, 65, 14, Blocks.RED_CARPET);
        fill(lvl, host, 17, 66, 5, 19, 68, 5, Blocks.BOOKSHELF);
        set(lvl, host, 29, 66, 6, Blocks.CAMPFIRE);
        set(lvl, host, 24, 68, 10, Blocks.LANTERN);

        // 3. БАНЯ (Bathhouse, x=4..12, z=18..27)
        fill(lvl, host, 4, 64, 18, 12, 64, 27, Blocks.SPRUCE_PLANKS);
        for (int x = 4; x <= 12; x++) {
            for (int z = 18; z <= 27; z++) {
                boolean wall = x == 4 || x == 12 || z == 18 || z == 27;
                for (int y = 65; y <= 68; y++) {
                    if (!wall) continue;
                    boolean door = x == 12 && z == 22 && y <= 66;
                    boolean win = y == 67 && z == 27 && x == 8;
                    set(lvl, host, x, y, z, door ? Blocks.AIR : win ? Blocks.GLASS_PANE : Blocks.SPRUCE_LOG);
                }
            }
        }
        fill(lvl, host, 3, 69, 17, 13, 69, 28, Blocks.SPRUCE_SLAB);
        fill(lvl, host, 5, 70, 19, 11, 70, 26, Blocks.SPRUCE_PLANKS);
        // Bathhouse stone stove, cauldron & benches
        fill(lvl, host, 5, 65, 19, 6, 67, 20, Blocks.COBBLESTONE);
        set(lvl, host, 6, 65, 21, Blocks.WATER_CAULDRON);
        fill(lvl, host, 5, 65, 25, 9, 65, 25, Blocks.OAK_STAIRS);
        set(lvl, host, 8, 68, 22, Blocks.LANTERN);

        // 4. САРАЙ (Shed, x=36..44, z=18..27)
        fill(lvl, host, 36, 64, 18, 44, 64, 27, Blocks.OAK_PLANKS);
        for (int x = 36; x <= 44; x++) {
            for (int z = 18; z <= 27; z++) {
                boolean wall = x == 36 || x == 44 || z == 18 || z == 27;
                for (int y = 65; y <= 68; y++) {
                    if (!wall) continue;
                    boolean door = x == 36 && z == 22 && y <= 66;
                    set(lvl, host, x, y, z, door ? Blocks.AIR : Blocks.STRIPPED_OAK_LOG);
                }
            }
        }
        fill(lvl, host, 35, 69, 17, 45, 69, 28, Blocks.OAK_SLAB);
        fill(lvl, host, 37, 70, 19, 43, 70, 26, Blocks.OAK_PLANKS);
        set(lvl, host, 42, 65, 20, Blocks.BARREL);
        set(lvl, host, 42, 65, 21, Blocks.BARREL);
        set(lvl, host, 42, 65, 24, Blocks.HAY_BLOCK);
        set(lvl, host, 42, 66, 24, Blocks.HAY_BLOCK);
        set(lvl, host, 39, 65, 19, Blocks.CRAFTING_TABLE);
        set(lvl, host, 40, 65, 19, Blocks.ANVIL);

        // 5. УЛИЧНЫЙ ТУАЛЕТ (Rustic Outhouse, x=40..43, z=36..39)
        fill(lvl, host, 40, 64, 36, 43, 64, 39, Blocks.OAK_PLANKS);
        for (int x = 40; x <= 43; x++) {
            for (int z = 36; z <= 39; z++) {
                boolean wall = x == 40 || x == 43 || z == 36 || z == 39;
                for (int y = 65; y <= 67; y++) {
                    if (!wall) continue;
                    boolean door = x == 40 && (z == 37 || z == 38) && y <= 66;
                    if (!door) set(lvl, host, x, y, z, Blocks.SPRUCE_PLANKS);
                }
            }
        }
        setState(lvl, host, 40, 65, 37, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        setState(lvl, host, 40, 66, 37, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        fill(lvl, host, 40, 68, 36, 43, 68, 39, Blocks.SPRUCE_SLAB);
        set(lvl, host, 42, 65, 38, Blocks.CAULDRON);

        // 6. Central Gazebo (x=21..27, z=25..31) housing Phase-3 core
        fill(lvl, host, 21, 64, 25, 27, 64, 31, Blocks.POLISHED_ANDESITE);
        for (int[] c : new int[][]{{21, 25}, {27, 25}, {21, 31}, {27, 31}}) {
            fill(lvl, host, c[0], 65, c[1], c[0], 68, c[1], Blocks.QUARTZ_PILLAR);
        }
        fill(lvl, host, 20, 69, 24, 28, 69, 32, Blocks.DARK_OAK_SLAB);
        fill(lvl, host, 22, 70, 26, 26, 70, 30, Blocks.DARK_OAK_PLANKS);
        set(lvl, host, 24, 68, 28, Blocks.SEA_LANTERN);

        // 7. Yard Details: Mangal/BBQ, Benches, Birch Trees & Flower Beds
        set(lvl, host, 14, 65, 36, Blocks.CAMPFIRE);
        set(lvl, host, 12, 65, 36, Blocks.OAK_STAIRS);
        set(lvl, host, 16, 65, 36, Blocks.OAK_STAIRS);
        buildTree(lvl, host, 6, 65, 8);
        buildTree(lvl, host, 42, 65, 8);
        for (int fx = 8; fx <= 13; fx += 2) {
            set(lvl, host, fx, 65, 14, Blocks.POPPY);
            set(lvl, host, 48 - fx, 65, 14, Blocks.DANDELION);
        }

        // 8. Boss Relays, Central Core & Lore Lecterns
        for (int[] r : RELAYS) set(lvl, host, r[0], r[1], r[2], Blocks.REDSTONE_LAMP);
        set(lvl, host, FINAL_CORE[0], FINAL_CORE[1], FINAL_CORE[2], Blocks.PURPLE_GLAZED_TERRACOTTA);
        for (int[] l : LECTERNS) set(lvl, host, l[0], l[1], l[2], Blocks.LECTERN);
    }

    private static void buildTree(ServerLevel lvl, UUID host, int x, int y, int z) {
        fill(lvl, host, x, y, z, x, y + 4, z, Blocks.BIRCH_LOG);
        fill(lvl, host, x - 2, y + 3, z - 2, x + 2, y + 4, z + 2, Blocks.BIRCH_LEAVES);
        fill(lvl, host, x - 1, y + 5, z - 1, x + 1, y + 5, z + 1, Blocks.BIRCH_LEAVES);
        set(lvl, host, x, y + 6, z, Blocks.BIRCH_LEAVES);
    }
}
