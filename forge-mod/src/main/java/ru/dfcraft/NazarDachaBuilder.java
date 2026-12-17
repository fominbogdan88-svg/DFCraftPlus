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

/**
 * Colored site plan (49x49) for Nazar's dacha: yellow house, blue bathhouse,
 * orange shed, red BBQ pavilion with veranda, green pool, white paths and a
 * quartz plaza in the middle of the yard.
 */
public final class NazarDachaBuilder {
    public static final int[][] RELAYS = {{30, 65, 4}, {4, 65, 21}, {44, 65, 26}};
    public static final int[] FINAL_CORE = {24, 65, 30};
    public static final int[][] LECTERNS = {{18, 65, 4}, {10, 65, 20}, {44, 65, 20}};
    public static final int[] PLAYER_SPAWN = {24, 65, 45};
    public static final int[] BOSS_SPAWN = {24, 65, 21};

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

    /** Four walls of a rectangular building + clear interior. */
    private static void shell(ServerLevel lvl, UUID host, int x1, int z1, int x2, int z2, int yBase, int height, Block wall) {
        fill(lvl, host, x1, yBase, z1, x2, yBase + height, z1, wall);
        fill(lvl, host, x1, yBase, z2, x2, yBase + height, z2, wall);
        fill(lvl, host, x1, yBase, z1 + 1, x1, yBase + height, z2 - 1, wall);
        fill(lvl, host, x2, yBase, z1 + 1, x2, yBase + height, z2 - 1, wall);
        fill(lvl, host, x1 + 1, yBase, z1 + 1, x2 - 1, yBase + height, z2 - 1, Blocks.AIR);
    }

    /** Two-slope gable roof made of stairs over a slab ridge. */
    private static void gableRoof(ServerLevel lvl, UUID host, int x1, int z1, int x2, int z2, int y, Block stair, Block slab) {
        int midZ = (z1 + z2) / 2;
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= midZ; z++) {
                int rise = z - z1;
                setState(lvl, host, x, y + rise, z,
                    stair.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH).setValue(StairBlock.HALF, rise % 2 == 0 ? net.minecraft.world.level.block.state.properties.Half.BOTTOM : net.minecraft.world.level.block.state.properties.Half.TOP));
            }
            for (int z = z2; z > midZ; z--) {
                int rise = z2 - z;
                setState(lvl, host, x, y + rise, z,
                    stair.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH).setValue(StairBlock.HALF, rise % 2 == 0 ? net.minecraft.world.level.block.state.properties.Half.BOTTOM : net.minecraft.world.level.block.state.properties.Half.TOP));
            }
            set(lvl, host, x, y + (midZ - z1), midZ, slab);
        }
    }

    /** Warm hanging lantern (sea lantern + trapdoor frame) at the given spot. */
    private static void hangingLantern(ServerLevel lvl, UUID host, int x, int y, int z) {
        set(lvl, host, x, y, z, Blocks.SEA_LANTERN);
        set(lvl, host, x, y + 1, z, Blocks.IRON_BARS);
        set(lvl, host, x - 1, y, z, Blocks.OAK_TRAPDOOR);
        set(lvl, host, x + 1, y, z, Blocks.OAK_TRAPDOOR);
        set(lvl, host, x, y, z - 1, Blocks.OAK_TRAPDOOR);
        set(lvl, host, x, y, z + 1, Blocks.OAK_TRAPDOOR);
    }

    /** Small straight stair flight climbing from y towards +z. */
    private static void stairs(ServerLevel lvl, UUID host, int x, int y, int z, int steps, Block stair, Direction facing) {
        for (int i = 0; i < steps; i++) {
            setState(lvl, host, x, y + i, z + i,
                stair.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.BOTTOM));
        }
    }

    public static void build(ServerLevel lvl, UUID host) {
        // 1. Base: stone subfloor, grass yard, clear airspace.
        fill(lvl, host, 0, 63, 0, 48, 63, 48, Blocks.STONE_BRICKS);
        fill(lvl, host, 0, 64, 0, 48, 64, 48, Blocks.GRASS_BLOCK);
        fill(lvl, host, 0, 65, 0, 48, 82, 48, Blocks.AIR);
        // Invisible perimeter (floor ring, four walls) so nobody leaves the plot.
        fill(lvl, host, -1, 62, -1, 49, 62, 49, Blocks.BARRIER);
        fill(lvl, host, -1, 63, -1, -1, 90, 49, Blocks.BARRIER);
        fill(lvl, host, 49, 63, -1, 49, 90, 49, Blocks.BARRIER);
        fill(lvl, host, 0, 63, -1, 48, 90, -1, Blocks.BARRIER);
        fill(lvl, host, 0, 63, 49, 48, 90, 49, Blocks.BARRIER);

        // 2. White paths + central quartz plaza.
        fill(lvl, host, 22, 65, 2, 26, 65, 45, Blocks.WHITE_CONCRETE);   // north-south path
        fill(lvl, host, 3, 65, 22, 45, 65, 24, Blocks.WHITE_CONCRETE);   // east-west path
        fill(lvl, host, 20, 65, 26, 28, 65, 34, Blocks.QUARTZ_BLOCK);    // plaza (core stands here)
        fill(lvl, host, 22, 65, 43, 26, 65, 47, Blocks.QUARTZ_BLOCK);    // arrival pad (player spawn)

        // 3. Yellow house (x16-32, z2-14): walls, gable roof, windows, door.
        shell(lvl, host, 16, 2, 32, 14, 65, 4, Blocks.YELLOW_CONCRETE);
        fill(lvl, host, 17, 65, 3, 31, 68, 13, Blocks.AIR);
        fill(lvl, host, 17, 65, 3, 31, 65, 13, Blocks.OAK_PLANKS);
        gableRoof(lvl, host, 15, 1, 33, 15, 70, Blocks.YELLOW_CONCRETE_STAIRS, Blocks.YELLOW_CONCRETE);
        // windows
        for (int x = 19; x <= 29; x += 5) {
            fill(lvl, host, x, 66, 2, x + 2, 67, 2, Blocks.GLASS_PANE);
            fill(lvl, host, x, 66, 14, x + 2, 67, 14, Blocks.GLASS_PANE);
        }
        fill(lvl, host, 16, 66, 7, 16, 67, 9, Blocks.GLASS_PANE);
        fill(lvl, host, 32, 66, 7, 32, 67, 9, Blocks.GLASS_PANE);
        // door (south wall, towards the yard)
        set(lvl, host, 23, 65, 14, Blocks.AIR);
        set(lvl, host, 24, 65, 14, Blocks.OAK_DOOR);
        setState(lvl, host, 24, 66, 14, Blocks.OAK_DOOR.defaultBlockState()
            .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        setState(lvl, host, 24, 65, 14, Blocks.OAK_DOOR.defaultBlockState()
            .setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(lvl, host, 25, 65, 14, Blocks.AIR);
        // interior: carpet + relay corner + lectern + lantern
        fill(lvl, host, 19, 65, 5, 27, 65, 11, Blocks.RED_CARPET);
        hangingLantern(lvl, host, 24, 67, 8);
        stairs(lvl, host, 28, 65, 5, 3, Blocks.OAK_STAIRS, Direction.NORTH);

        // 4. Blue bathhouse (x3-11, z18-28).
        shell(lvl, host, 3, 18, 11, 28, 65, 3, Blocks.LIGHT_BLUE_CONCRETE);
        fill(lvl, host, 4, 65, 19, 10, 67, 27, Blocks.AIR);
        fill(lvl, host, 4, 65, 19, 10, 65, 27, Blocks.PRISMARINE_BRICKS);
        gableRoof(lvl, host, 2, 17, 12, 29, 69, Blocks.LIGHT_BLUE_CONCRETE_STAIRS, Blocks.LIGHT_BLUE_CONCRETE);
        fill(lvl, host, 3, 66, 22, 3, 67, 24, Blocks.GLASS_PANE);
        fill(lvl, host, 11, 66, 22, 11, 67, 24, Blocks.GLASS_PANE);
        setState(lvl, host, 7, 65, 18, Blocks.OAK_DOOR.defaultBlockState()
            .setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        setState(lvl, host, 7, 66, 18, Blocks.OAK_DOOR.defaultBlockState()
            .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        fill(lvl, host, 5, 65, 21, 8, 65, 24, Blocks.WATER);          // small plunge pool
        fill(lvl, host, 5, 64, 21, 8, 64, 24, Blocks.PRISMARINE);
        hangingLantern(lvl, host, 7, 67, 23);

        // 5. Orange shed (x37-45, z18-28).
        shell(lvl, host, 37, 18, 45, 28, 65, 3, Blocks.ORANGE_CONCRETE);
        fill(lvl, host, 38, 65, 19, 44, 67, 27, Blocks.AIR);
        fill(lvl, host, 38, 65, 19, 44, 65, 27, Blocks.OAK_PLANKS);
        gableRoof(lvl, host, 36, 17, 46, 29, 69, Blocks.ORANGE_CONCRETE_STAIRS, Blocks.ORANGE_CONCRETE);
        fill(lvl, host, 41, 66, 18, 43, 67, 18, Blocks.GLASS_PANE);
        setState(lvl, host, 39, 65, 18, Blocks.OAK_DOOR.defaultBlockState()
            .setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        setState(lvl, host, 39, 66, 18, Blocks.OAK_DOOR.defaultBlockState()
            .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        fill(lvl, host, 39, 65, 21, 43, 65, 25, Blocks.HAY_BLOCK);    // storage
        set(lvl, host, 44, 66, 26, Blocks.WHITE_WOOL);

        // 6. Red BBQ pavilion + veranda (x3-13, z33-43).
        fill(lvl, host, 3, 65, 33, 13, 65, 43, Blocks.RED_CONCRETE);           // veranda deck
        for (int x = 3; x <= 13; x += 5) {
            for (int z = 33; z <= 43; z += 5) {
                fill(lvl, host, x, 66, z, x, 70, z, Blocks.OAK_FENCE);         // pillars
            }
        }
        fill(lvl, host, 3, 71, 33, 13, 71, 43, Blocks.RED_WOOL);               // canopy
        fill(lvl, host, 4, 72, 34, 12, 72, 42, Blocks.RED_CARPET);
        // grill + chimney (top at y77)
        fill(lvl, host, 6, 66, 37, 8, 66, 39, Blocks.BRICKS);
        fill(lvl, host, 6, 67, 37, 8, 67, 39, Blocks.AIR);
        set(lvl, host, 7, 67, 38, Blocks.CAMPFIRE);
        fill(lvl, host, 4, 67, 38, 4, 77, 38, Blocks.BRICKS);
        set(lvl, host, 4, 78, 38, Blocks.BRICK_SLAB);
        hangingLantern(lvl, host, 8, 69, 36);
        hangingLantern(lvl, host, 8, 69, 40);
        // table
        fill(lvl, host, 9, 66, 41, 11, 66, 42, Blocks.OAK_SLAB);

        // 7. Green pool (x34-44, z32-41, 2 deep).
        fill(lvl, host, 34, 63, 32, 44, 64, 41, Blocks.PRISMARINE);
        fill(lvl, host, 35, 64, 33, 43, 65, 40, Blocks.WATER);
        fill(lvl, host, 35, 63, 33, 43, 63, 40, Blocks.PRISMARINE_BRICKS);
        fill(lvl, host, 34, 65, 32, 44, 65, 32, Blocks.WHITE_CONCRETE);        // coping
        fill(lvl, host, 34, 65, 41, 44, 65, 41, Blocks.WHITE_CONCRETE);
        fill(lvl, host, 34, 65, 33, 34, 65, 40, Blocks.WHITE_CONCRETE);
        fill(lvl, host, 44, 65, 33, 44, 65, 40, Blocks.WHITE_CONCRETE);
        stairs(lvl, host, 36, 65, 33, 2, Blocks.PRISMARINE_STAIRS, Direction.NORTH); // pool steps

        // 8. Yard decoration: lamps, hedge, trees.
        for (int x = 6; x <= 42; x += 12) {
            fill(lvl, host, x, 65, 30, x, 67, 30, Blocks.OAK_FENCE);
            set(lvl, host, x, 68, 30, Blocks.LANTERN);
        }
        fill(lvl, host, 16, 65, 16, 32, 65, 16, Blocks.OAK_LEAVES);
        buildTree(lvl, host, 40, 65, 6);
        buildTree(lvl, host, 8, 65, 46);

        // 9. Spawn pads.
        fill(lvl, host, PLAYER_SPAWN[0] - 1, 64, PLAYER_SPAWN[2] - 1, PLAYER_SPAWN[0] + 1, 64, PLAYER_SPAWN[2] + 1, Blocks.QUARTZ_BLOCK);
        fill(lvl, host, BOSS_SPAWN[0] - 1, 64, BOSS_SPAWN[2] - 1, BOSS_SPAWN[0] + 1, 64, BOSS_SPAWN[2] + 1, Blocks.OBSIDIAN);
    }

    private static void buildTree(ServerLevel lvl, UUID host, int x, int y, int z) {
        fill(lvl, host, x, y, z, x, y + 4, z, Blocks.OAK_LOG);
        fill(lvl, host, x - 2, y + 3, z - 2, x + 2, y + 5, z + 2, Blocks.OAK_LEAVES);
        fill(lvl, host, x - 1, y + 6, z - 1, x + 1, y + 6, z + 1, Blocks.OAK_LEAVES);
        set(lvl, host, x, y + 7, z, Blocks.OAK_LEAVES);
    }
}
