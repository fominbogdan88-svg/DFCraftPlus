package ru.dfcraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.UUID;

/**
 * Дача Батька, участок 49x49, построен заново.
 *
 *   жёлтый дом, синяя баня, оранжевый сарай, красная мангальная с верандой,
 *   зелёный бассейн, белые дорожки, кварцевая площадь, грядки и клумбы.
 *
 * Координаты локальные (0..48), мировые = origin игрока (PlotAllocator) + локальные.
 * Пол двора — слой y=64. Всё, что стоит на полу, начинается с y=65.
 */
public final class NazarDachaBuilder {
    // ---------------------------------------------------------------- игровые константы (НЕ МЕНЯТЬ без NazarArena)
    public static final int[][] RELAYS = {{30, 65, 4}, {4, 65, 21}, {44, 65, 26}};
    public static final int[] FINAL_CORE = {24, 65, 30};
    public static final int[][] LECTERNS = {{18, 65, 4}, {10, 65, 20}, {44, 65, 20}};
    public static final int[] PLAYER_SPAWN = {24, 65, 45};
    public static final int[] BOSS_SPAWN = {24, 65, 21};

    // ---------------------------------------------------------------- таблица раскладки {x1, z1, x2, z2}
    static final int[] YELLOW_HOUSE = {16, 2, 32, 14};
    static final int[] BLUE_BATH = {3, 18, 11, 28};
    static final int[] ORANGE_SHED = {37, 18, 45, 28};
    static final int[] RED_MANGAL = {3, 33, 13, 43};
    static final int[] GREEN_POOL = {34, 32, 44, 41};       // кольцо бортика; вода внутри на 1 меньше
    static final int[] POOL_DECK = {32, 30, 46, 43};
    static final int[] PLAZA = {20, 26, 28, 34};
    static final int[] PAD = {22, 43, 26, 47};
    static final int[] GARDEN = {35, 3, 44, 12};

    private NazarDachaBuilder() { }

    public static BlockPos pos(UUID host, int x, int y, int z) {
        return new BlockPos(PlotAllocator.originX(host) + x, y, PlotAllocator.originZ(host) + z);
    }

    public static void build(ServerLevel lvl, UUID host) {
        W w = new W(lvl, host);
        w.base();
        w.paths();
        w.plaza();
        w.pad();
        w.yellowHouse();
        w.bathhouse();
        w.shed();
        w.mangal();
        w.pool();
        w.garden();
        w.decor();
        w.gameplay();
    }

    // ================================================================= писатель блоков
    private static final class W {
        final ServerLevel lvl;
        final int ox, oz;

        W(ServerLevel lvl, UUID host) {
            this.lvl = lvl;
            this.ox = PlotAllocator.originX(host);
            this.oz = PlotAllocator.originZ(host);
        }

        BlockPos p(int x, int y, int z) { return new BlockPos(ox + x, y, oz + z); }

        /** С обновлением соседей (заборы, панели, стенки соединяются). */
        void set(int x, int y, int z, BlockState s) { lvl.setBlock(p(x, y, z), s, 3); }
        void set(int x, int y, int z, Block b) { set(x, y, z, b.defaultBlockState()); }

        /** Тихо, без пересчёта форм (лестницы, крыши, двери, кровати, массовая заливка). */
        void q(int x, int y, int z, BlockState s) { lvl.setBlock(p(x, y, z), s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE); }
        void q(int x, int y, int z, Block b) { q(x, y, z, b.defaultBlockState()); }

        void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
            BlockState s = b.defaultBlockState();
            for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) set(x, y, z, s);
        }

        void fillQ(int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
            BlockState s = b.defaultBlockState();
            for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) q(x, y, z, s);
        }

        void fillS(int x1, int y1, int z1, int x2, int y2, int z2, BlockState s) {
            for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++) for (int z = z1; z <= z2; z++) q(x, y, z, s);
        }

        void ring(int x1, int z1, int x2, int z2, int y1, int y2, Block b) {
            fill(x1, y1, z1, x2, y2, z1, b);
            fill(x1, y1, z2, x2, y2, z2, b);
            fill(x1, y1, z1 + 1, x1, y2, z2 - 1, b);
            fill(x2, y1, z1 + 1, x2, y2, z2 - 1, b);
        }

        // ---------------------------------------------------------- состояния
        BlockState stair(Block b, Direction f, boolean top) {
            return b.defaultBlockState().setValue(StairBlock.FACING, f).setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM);
        }
        BlockState slab(Block b, SlabType t) { return b.defaultBlockState().setValue(SlabBlock.TYPE, t); }
        BlockState axis(Block b, Direction.Axis a) { return b.defaultBlockState().setValue(RotatedPillarBlock.AXIS, a); }
        BlockState facing(Block b, Direction d) { return b.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, d); }

        void door(int x, int y, int z, Block d, Direction f, boolean rightHinge) {
            BlockState lo = d.defaultBlockState().setValue(DoorBlock.FACING, f)
                    .setValue(DoorBlock.HINGE, rightHinge ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT)
                    .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
            q(x, y, z, lo);
            q(x, y + 1, z, lo.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }

        void bed(int x, int y, int z, Direction head, Block bed) {
            BlockState foot = bed.defaultBlockState().setValue(BedBlock.FACING, head).setValue(BedBlock.PART, BedPart.FOOT);
            q(x, y, z, foot);
            q(x + head.getStepX(), y, z + head.getStepZ(), foot.setValue(BedBlock.PART, BedPart.HEAD));
        }

        void tall(int x, int y, int z, Block b) {
            BlockState lo = b.defaultBlockState();
            q(x, y, z, lo.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
            q(x, y + 1, z, lo.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
        }

        void lantern(int x, int y, int z) { q(x, y, z, Blocks.LANTERN); }

        /** Подвесной фонарь: цепь от yTop вниз до yL+1 и фонарь в yL. */
        void hang(int x, int yL, int z, int yTop) {
            for (int y = yL + 1; y <= yTop; y++) q(x, y, z, Blocks.CHAIN);
            q(x, yL, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }

        void post(int x, int z) {                       // уличный фонарь
            fill(x, 65, z, x, 67, z, Blocks.STONE_BRICK_WALL);
            lantern(x, 68, z);
        }

        /** Стол из забора и нажимной плиты + четыре стула (спинка смотрит от стола). */
        void table(int x, int z, Block fence, Block plate, Block stairs, boolean[] chairs) {
            set(x, 65, z, fence);
            set(x, 66, z, plate);
            if (chairs[0]) q(x - 1, 65, z, stair(stairs, Direction.WEST, false));
            if (chairs[1]) q(x + 1, 65, z, stair(stairs, Direction.EAST, false));
            if (chairs[2]) q(x, 65, z - 1, stair(stairs, Direction.NORTH, false));
            if (chairs[3]) q(x, 65, z + 1, stair(stairs, Direction.SOUTH, false));
        }

        // ---------------------------------------------------------- общий каркас здания
        /** Пол y64, стены с каркасом, потолок на top+1. Крыша — gable(). Возвращает top (верхний ряд стен). */
        int cabin(int[] a, int h, Block wall, Block frame, Block planks) {
            int x1 = a[0], z1 = a[1], x2 = a[2], z2 = a[3], top = 64 + h;
            fill(x1, 64, z1, x2, 64, z2, planks);
            ring(x1, z1, x2, z2, 64, 64, Blocks.STONE_BRICKS);                  // цоколь
            ring(x1, z1, x2, z2, 65, top, wall);
            fill(x1 + 1, 65, z1 + 1, x2 - 1, top, z2 - 1, Blocks.AIR);
            fill(x1 + 1, top + 1, z1 + 1, x2 - 1, top + 1, z2 - 1, planks);      // потолок
            // балки по верху стен
            fillS(x1 + 1, top, z1, x2 - 1, top, z1, axis(frame, Direction.Axis.X));
            fillS(x1 + 1, top, z2, x2 - 1, top, z2, axis(frame, Direction.Axis.X));
            fillS(x1, top, z1 + 1, x1, top, z2 - 1, axis(frame, Direction.Axis.Z));
            fillS(x2, top, z1 + 1, x2, top, z2 - 1, axis(frame, Direction.Axis.Z));
            // стойки: углы и через каждые 4
            int[][] corners = {{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}};
            for (int[] c : corners) fill(c[0], 65, c[1], c[0], top, c[1], frame);
            for (int x = x1 + 4; x <= x2 - 3; x += 4) { fill(x, 65, z1, x, top - 1, z1, frame); fill(x, 65, z2, x, top - 1, z2, frame); }
            for (int z = z1 + 4; z <= z2 - 3; z += 4) { fill(x1, 65, z, x1, top - 1, z, frame); fill(x2, 65, z, x2, top - 1, z, frame); }
            return top;
        }

        /** Двускатная крыша со свесом; конёк вдоль X. Ширина по Z обязана быть нечётной (с учётом свеса). */
        void gable(int x1, int z1, int x2, int z2, int baseY, Block stairB, Block slabB, Block gableFill) {
            for (int k = 0; ; k++) {
                int zn = z1 - 1 + k, zs = z2 + 1 - k, y = baseY + k;
                if (zn > zs) break;
                if (zn == zs) {
                    for (int x = x1 - 1; x <= x2 + 1; x++) q(x, y, zn, slab(slabB, SlabType.BOTTOM));
                    break;
                }
                for (int x = x1 - 1; x <= x2 + 1; x++) {
                    q(x, y, zn, stair(stairB, Direction.SOUTH, false));
                    q(x, y, zs, stair(stairB, Direction.NORTH, false));
                }
                if (k >= 1) for (int z = zn + 1; z <= zs - 1; z++) { q(x1, y, z, gableFill); q(x2, y, z, gableFill); }
            }
        }

        void window(int x, int z) { set(x, 66, z, Blocks.GLASS_PANE); set(x, 67, z, Blocks.GLASS_PANE); }

        // ============================================================ 1. ОСНОВА
        void base() {
            fillQ(-1, 60, -1, 49, 60, 49, Blocks.BARRIER);                        // невидимое дно
            fillQ(0, 61, 0, 48, 63, 48, Blocks.STONE);
            fillQ(0, 64, 0, 48, 64, 48, Blocks.GRASS_BLOCK);
            fillQ(0, 65, 0, 48, 90, 48, Blocks.AIR);
            fillQ(-1, 61, -1, -1, 90, 49, Blocks.BARRIER);                        // невидимые стены периметра
            fillQ(49, 61, -1, 49, 90, 49, Blocks.BARRIER);
            fillQ(0, 61, -1, 48, 90, -1, Blocks.BARRIER);
            fillQ(0, 61, 49, 48, 90, 49, Blocks.BARRIER);
        }

        // ============================================================ 2. ДОРОЖКИ
        void paths() {
            fillQ(23, 64, 15, 25, 64, 47, Blocks.WHITE_CONCRETE);       // север-юг от крыльца дома до входа
            fillQ(12, 64, 22, 36, 64, 24, Blocks.WHITE_CONCRETE);       // запад-восток: баня <-> сарай
            fillQ(14, 64, 38, 22, 64, 39, Blocks.WHITE_CONCRETE);       // к мангальной
            fillQ(26, 64, 36, 33, 64, 37, Blocks.WHITE_CONCRETE);       // к бассейну
            fillQ(39, 64, 13, 39, 64, 17, Blocks.DIRT_PATH);            // к грядкам
        }

        void plaza() {
            int x1 = PLAZA[0], z1 = PLAZA[1], x2 = PLAZA[2], z2 = PLAZA[3];
            fillQ(x1, 64, z1, x2, 64, z2, Blocks.SMOOTH_QUARTZ);
            for (int x = x1; x <= x2; x++) { q(x, 64, z1, Blocks.QUARTZ_BRICKS); q(x, 64, z2, Blocks.QUARTZ_BRICKS); }
            for (int z = z1; z <= z2; z++) { q(x1, 64, z, Blocks.QUARTZ_BRICKS); q(x2, 64, z, Blocks.QUARTZ_BRICKS); }
            fillQ(23, 64, 29, 25, 64, 31, Blocks.CHISELED_QUARTZ_BLOCK);
            for (int[] c : new int[][]{{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}}) {
                fill(c[0], 65, c[1], c[0], 67, c[1], Blocks.QUARTZ_PILLAR);
                lantern(c[0], 68, c[1]);
            }
            q(21, 65, 30, stair(Blocks.SMOOTH_QUARTZ_STAIRS, Direction.WEST, false));    // скамьи
            q(27, 65, 30, stair(Blocks.SMOOTH_QUARTZ_STAIRS, Direction.EAST, false));
        }

        void pad() {
            fillQ(PAD[0], 64, PAD[1], PAD[2], 64, PAD[3], Blocks.SMOOTH_QUARTZ);
            for (int x = PAD[0]; x <= PAD[2]; x++) { q(x, 64, PAD[1], Blocks.QUARTZ_BRICKS); }
            post(22, 44);
            post(26, 44);
        }

        // ============================================================ 3. ЖЁЛТЫЙ ДОМ
        void yellowHouse() {
            int[] a = YELLOW_HOUSE;
            int top = cabin(a, 5, Blocks.YELLOW_CONCRETE, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.OAK_PLANKS);
            gable(a[0], a[1], a[2], a[3], top, Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILE_SLAB, Blocks.YELLOW_CONCRETE);
            for (int x : new int[]{19, 20, 28, 29}) { window(x, 2); window(x, 14); }
            for (int z : new int[]{5, 6, 10, 11}) { window(16, z); window(32, z); }
            door(24, 65, 14, Blocks.DARK_OAK_DOOR, Direction.SOUTH, false);
            // крыльцо с навесом
            fill(22, 65, 16, 22, 67, 16, Blocks.STRIPPED_DARK_OAK_LOG);
            fill(26, 65, 16, 26, 67, 16, Blocks.STRIPPED_DARK_OAK_LOG);
            for (int x = 22; x <= 26; x++) for (int z = 15; z <= 16; z++) q(x, 68, z, slab(Blocks.DARK_OAK_SLAB, SlabType.BOTTOM));
            hang(24, 67, 16, 67);
            q(24, 64, 15, Blocks.STONE_BRICKS);
            // внутри: ковёр, стол, кровати, камин, книги, кухня
            fillQ(20, 65, 6, 28, 65, 10, Blocks.RED_CARPET);
            boolean[] both = {false, false, true, true};
            for (int x = 23; x <= 25; x++) { set(x, 65, 8, Blocks.SPRUCE_FENCE); set(x, 66, 8, Blocks.SPRUCE_PRESSURE_PLATE); }
            for (int x = 23; x <= 25; x++) { q(x, 65, 7, stair(Blocks.SPRUCE_STAIRS, Direction.NORTH, false)); q(x, 65, 9, stair(Blocks.SPRUCE_STAIRS, Direction.SOUTH, false)); }
            bed(18, 65, 12, Direction.NORTH, Blocks.RED_BED);
            bed(20, 65, 12, Direction.NORTH, Blocks.RED_BED);
            fill(17, 65, 6, 17, 67, 9, Blocks.BOOKSHELF);
            // камин у восточной стены
            fill(31, 65, 8, 31, 67, 10, Blocks.BRICKS);
            q(31, 65, 9, Blocks.AIR); q(31, 66, 9, Blocks.AIR);
            q(31, 65, 9, Blocks.CAMPFIRE);
            fill(31, 68, 9, 31, 80, 9, Blocks.BRICKS);                            // дымоход сквозь крышу
            // кухня в углу, рядом с реле R1
            fill(31, 65, 3, 31, 65, 4, Blocks.BARREL);
            q(31, 65, 5, facing(Blocks.SMOKER, Direction.WEST));
            q(29, 65, 3, Blocks.CRAFTING_TABLE);
            q(28, 65, 3, Blocks.CHEST.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
            hang(20, 68, 8, 69);
            hang(28, 68, 8, 69);
            hang(24, 68, 4, 69);
            hang(24, 68, 12, 69);
        }

        // ============================================================ 4. СИНЯЯ БАНЯ
        void bathhouse() {
            int[] a = BLUE_BATH;                                  // x3–11, z18–28
            int top = cabin(a, 4, Blocks.LIGHT_BLUE_CONCRETE, Blocks.STRIPPED_SPRUCE_LOG, Blocks.SPRUCE_PLANKS);
            gable(a[0], a[1], a[2], a[3], top, Blocks.DARK_PRISMARINE_STAIRS, Blocks.DARK_PRISMARINE_SLAB, Blocks.LIGHT_BLUE_CONCRETE);
            door(11, 65, 23, Blocks.SPRUCE_DOOR, Direction.EAST, false);        // вход со стороны дорожки
            // перегородка: парная (север) / предбанник (юг)
            fill(4, 65, 22, 10, 68, 22, Blocks.SPRUCE_PLANKS);
            door(7, 65, 22, Blocks.SPRUCE_DOOR, Direction.NORTH, false);
            for (int z : new int[]{20, 26}) { window(3, z); window(11, z); }
            // парная: полки, печь, кафедра и реле стоят на своих координатах (см. gameplay())
            fillQ(5, 65, 19, 9, 65, 19, Blocks.SPRUCE_PLANKS);
            for (int x = 5; x <= 9; x++) q(x, 65, 20, slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM));
            q(4, 65, 19, facing(Blocks.BLAST_FURNACE, Direction.EAST));
            fill(4, 66, 19, 4, 67, 19, Blocks.STONE_BRICK_WALL);
            q(4, 65, 20, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            hang(7, 67, 20, 68);
            // предбанник: купель, лавки, бочки
            fillQ(4, 62, 24, 8, 63, 28, Blocks.PRISMARINE_BRICKS);
            fillQ(5, 62, 25, 7, 62, 27, Blocks.PRISMARINE);
            fill(5, 63, 25, 7, 64, 27, Blocks.WATER);
            for (int z = 24; z <= 27; z++) q(10, 65, z, stair(Blocks.SPRUCE_STAIRS, Direction.EAST, false));
            q(4, 65, 25, BarrelUp(Blocks.BARREL));
            q(4, 65, 26, BarrelUp(Blocks.BARREL));
            hang(7, 67, 26, 68);
            hang(9, 67, 24, 68);
        }

        BlockState BarrelUp(Block b) { return b.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP); }

        // ============================================================ 5. ОРАНЖЕВЫЙ САРАЙ
        void shed() {
            int[] a = ORANGE_SHED;                                // x37–45, z18–28
            int top = cabin(a, 4, Blocks.ORANGE_CONCRETE, Blocks.STRIPPED_ACACIA_LOG, Blocks.ACACIA_PLANKS);
            gable(a[0], a[1], a[2], a[3], top, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.ORANGE_CONCRETE);
            door(37, 65, 23, Blocks.ACACIA_DOOR, Direction.WEST, false);        // двойные ворота к дорожке
            door(37, 65, 24, Blocks.ACACIA_DOOR, Direction.WEST, true);
            for (int x : new int[]{40, 41}) { window(x, 18); window(x, 28); }
            for (int z : new int[]{21, 26}) window(45, z);
            // сено, бочки, верстак, сундук
            for (int x = 38; x <= 40; x++) for (int z = 19; z <= 20; z++) q(x, 65, z, axis(Blocks.HAY_BLOCK, Direction.Axis.Z));
            for (int x = 38; x <= 39; x++) q(x, 66, 19, axis(Blocks.HAY_BLOCK, Direction.Axis.Z));
            q(38, 65, 26, BarrelUp(Blocks.BARREL)); q(38, 65, 27, BarrelUp(Blocks.BARREL)); q(39, 65, 27, BarrelUp(Blocks.BARREL));
            q(41, 65, 19, Blocks.CRAFTING_TABLE);
            q(42, 65, 19, Blocks.FLETCHING_TABLE);
            q(43, 65, 19, Blocks.CHEST.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
            q(38, 65, 24, Blocks.COMPOSTER);
            hang(41, 67, 23, 68);
            hang(43, 67, 26, 68);
            // тюк сена и поленница снаружи
            q(46, 65, 26, Blocks.HAY_BLOCK); q(47, 65, 26, Blocks.HAY_BLOCK); q(46, 66, 26, Blocks.HAY_BLOCK);
            fillS(46, 65, 20, 47, 66, 20, axis(Blocks.OAK_LOG, Direction.Axis.X));
        }

        // ============================================================ 6. КРАСНАЯ МАНГАЛЬНАЯ С ВЕРАНДОЙ
        void mangal() {
            int x1 = RED_MANGAL[0], z1 = RED_MANGAL[1], x2 = RED_MANGAL[2], z2 = RED_MANGAL[3];   // x3–13, z33–43
            fillQ(x1, 64, z1, x2, 64, z2, Blocks.SPRUCE_PLANKS);                                  // веранда
            // перила (кроме входа с востока z37–40)
            for (int x = x1 + 1; x < x2; x++) { set(x, 65, z1, Blocks.SPRUCE_FENCE); set(x, 65, z2, Blocks.SPRUCE_FENCE); }
            for (int z = z1 + 1; z < z2; z++) { set(x1, 65, z, Blocks.SPRUCE_FENCE); if (z < 37 || z > 40) set(x2, 65, z, Blocks.SPRUCE_FENCE); }
            // столбы
            int[][] posts = {{3, 33}, {8, 33}, {13, 33}, {3, 38}, {13, 38}, {3, 43}, {8, 43}, {13, 43}};
            for (int[] c : posts) fill(c[0], 65, c[1], c[0], 67, c[1], Blocks.STRIPPED_SPRUCE_LOG);
            // балки
            for (int z : new int[]{33, 38, 43}) fillS(x1, 68, z, x2, 68, z, axis(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.X));
            for (int x : new int[]{3, 13}) fillS(x, 68, 34, x, 68, 42, axis(Blocks.STRIPPED_SPRUCE_LOG, Direction.Axis.Z));
            // красная крыша
            gable(x1, z1, x2, z2, 68, Blocks.RED_NETHER_BRICK_STAIRS, Blocks.RED_NETHER_BRICK_SLAB, Blocks.SPRUCE_PLANKS);
            // мангал: кирпичный очаг с трубой
            fillQ(5, 65, 37, 7, 65, 39, Blocks.BRICKS);
            for (int x = 5; x <= 7; x++) for (int z = 37; z <= 39; z++) if (x != 6 || z != 38) q(x, 66, z, slab(Blocks.BRICK_SLAB, SlabType.BOTTOM));
            q(6, 66, 38, Blocks.CAMPFIRE);
            fill(6, 67, 38, 6, 78, 38, Blocks.BRICKS);
            // столы и стулья
            table(10, 36, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_PRESSURE_PLATE, Blocks.SPRUCE_STAIRS, new boolean[]{true, true, true, true});
            table(10, 40, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_PRESSURE_PLATE, Blocks.SPRUCE_STAIRS, new boolean[]{true, true, true, true});
            // поленница, бочки, фонари
            fillS(4, 65, 34, 6, 66, 34, axis(Blocks.OAK_LOG, Direction.Axis.X));
            q(12, 65, 34, BarrelUp(Blocks.BARREL)); q(12, 65, 35, BarrelUp(Blocks.BARREL));
            hang(8, 66, 38, 67); hang(11, 66, 38, 67); hang(8, 66, 33, 67); hang(8, 66, 43, 67);
        }

        // ============================================================ 7. ЗЕЛЁНЫЙ БАССЕЙН
        void pool() {
            fillQ(POOL_DECK[0], 64, POOL_DECK[1], POOL_DECK[2], 64, POOL_DECK[3], Blocks.SMOOTH_QUARTZ);
            int x1 = GREEN_POOL[0], z1 = GREEN_POOL[1], x2 = GREEN_POOL[2], z2 = GREEN_POOL[3];
            fillQ(x1, 62, z1, x2, 63, z2, Blocks.LIME_CONCRETE);                          // чаша
            fillQ(x1 + 1, 62, z1 + 1, x2 - 1, 62, z2 - 1, Blocks.LIME_CONCRETE);
            fillQ(x1, 64, z1, x2, 64, z2, Blocks.GREEN_CONCRETE);                         // бортик
            fillQ(x1 + 1, 63, z1 + 1, x2 - 1, 64, z2 - 1, Blocks.WATER);
            for (int x = 38; x <= 40; x++) q(x, 63, z1 + 1, Blocks.LIME_CONCRETE);         // ступени с севера
            for (int z : new int[]{35, 38}) { q(x1, 63, z, Blocks.SEA_LANTERN); q(x2, 63, z, Blocks.SEA_LANTERN); }
            // зонтики и шезлонги (белые кровати)
            for (int z : new int[]{34, 39}) {
                fill(47, 65, z, 47, 67, z, Blocks.SPRUCE_FENCE);
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) q(47 + dx, 68, z + dz, slab(Blocks.SMOOTH_QUARTZ_SLAB, SlabType.BOTTOM));
                bed(46, 65, z, Direction.WEST, Blocks.WHITE_BED);
            }
            q(33, 65, 31, stair(Blocks.SMOOTH_QUARTZ_STAIRS, Direction.NORTH, false));
            q(34, 65, 31, stair(Blocks.SMOOTH_QUARTZ_STAIRS, Direction.NORTH, false));
            post(32, 43); post(46, 43);
        }

        // ============================================================ 8. ГРЯДКИ
        void garden() {
            int x1 = GARDEN[0], z1 = GARDEN[1], x2 = GARDEN[2], z2 = GARDEN[3];                 // x35–44, z3–12
            // забор с калиткой на юге
            for (int x = x1; x <= x2; x++) { set(x, 65, z1, Blocks.SPRUCE_FENCE); if (x != 39) set(x, 65, z2, Blocks.SPRUCE_FENCE); }
            for (int z = z1; z <= z2; z++) { set(x1, 65, z, Blocks.SPRUCE_FENCE); set(x2, 65, z, Blocks.SPRUCE_FENCE); }
            q(39, 65, z2, Blocks.SPRUCE_FENCE_GATE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
            // ряды: z4 пшеница, z5 вода, z6 морковь, z7 тропа, z8 картофель, z9 вода, z10 свёкла, z11 тропа
            BlockState farm = Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7);
            int[] rows = {4, 6, 8, 10};
            for (int z : rows) for (int x = 36; x <= 43; x++) q(x, 64, z, farm);
            for (int x = 36; x <= 43; x++) {
                q(x, 64, 5, Blocks.WATER); q(x, 64, 9, Blocks.WATER);
                q(x, 64, 7, Blocks.DIRT_PATH); q(x, 64, 11, Blocks.DIRT_PATH);
                q(x, 65, 4, Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7));
                q(x, 65, 6, Blocks.CARROTS.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7));
                q(x, 65, 8, Blocks.POTATOES.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7));
                q(x, 65, 10, Blocks.BEETROOTS.defaultBlockState().setValue(BlockStateProperties.AGE_3, 3));
            }
            // пугало и компостер
            fill(43, 65, 7, 43, 66, 7, Blocks.SPRUCE_FENCE);
            q(43, 67, 7, Blocks.HAY_BLOCK);
            q(43, 68, 7, facing(Blocks.CARVED_PUMPKIN, Direction.SOUTH));
            set(42, 66, 7, Blocks.SPRUCE_FENCE);
            q(36, 65, 11, Blocks.COMPOSTER);
            q(37, 65, 11, BarrelUp(Blocks.BARREL));
        }

        // ============================================================ 9. ДЕКОР: клумбы, деревья, фонари, забор
        static final Block[] FLOWERS = {
                Blocks.POPPY, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.ALLIUM, Blocks.AZURE_BLUET,
                Blocks.OXEYE_DAISY, Blocks.RED_TULIP, Blocks.ORANGE_TULIP, Blocks.WHITE_TULIP, Blocks.PINK_TULIP};
        static final Block[] TALL = {Blocks.ROSE_BUSH, Blocks.PEONY, Blocks.LILAC};

        static int hash(int x, int z) {
            int h = x * 73856093 ^ z * 19349663;
            return (h ^ (h >>> 13)) & 0x7fffffff;
        }

        void flowerBed(int x1, int z1, int x2, int z2) {
            for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
                q(x, 64, z, Blocks.PODZOL);
                int h = hash(x, z);
                if ((x + z) % 5 == 0) tall(x, 65, z, TALL[h % TALL.length]);
                else if (h % 7 != 0) q(x, 65, z, FLOWERS[h % FLOWERS.length]);
            }
        }

        void tree(int x, int z, int h) {
            BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            int top = 64 + h;
            for (int dy = -1; dy <= 0; dy++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                q(x + dx, top + dy, z + dz, leaves);
            }
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (Math.abs(dx) + Math.abs(dz) < 2) q(x + dx, top + 1, z + dz, leaves);
            q(x, top + 2, z, leaves);
            for (int y = 65; y <= top; y++) q(x, y, z, Blocks.OAK_LOG);
        }

        void decor() {
            flowerBed(17, 16, 21, 17);                // перед домом
            flowerBed(27, 16, 31, 17);
            flowerBed(3, 45, 13, 46);                 // у мангальной
            flowerBed(0, 33, 1, 43);
            flowerBed(47, 30, 48, 43);                // за бассейном
            flowerBed(14, 26, 18, 27);                // возле площади
            flowerBed(30, 26, 34, 27);
            tree(7, 6, 6); tree(11, 11, 5); tree(4, 13, 5);
            tree(46, 14, 5); tree(30, 46, 5); tree(17, 46, 6); tree(46, 46, 5);
            for (int[] c : new int[][]{{22, 18}, {26, 18}, {22, 40}, {26, 40}, {17, 21}, {17, 25}, {31, 21}, {31, 25}}) post(c[0], c[1]);
            // забор по периметру, ворота на юге (x23–25)
            for (int i = 0; i <= 48; i++) {
                set(i, 65, 0, Blocks.SPRUCE_FENCE);
                if (i < 23 || i > 25) set(i, 65, 48, Blocks.SPRUCE_FENCE);
                if (i > 0 && i < 48) { set(0, 65, i, Blocks.SPRUCE_FENCE); set(48, 65, i, Blocks.SPRUCE_FENCE); }
            }
        }

        // ============================================================ 10. ИГРОВЫЕ БЛОКИ (трогать только вместе с NazarArena)
        void gameplay() {
            for (int[] r : RELAYS) q(r[0], r[1], r[2], Blocks.SEA_LANTERN);
            q(FINAL_CORE[0], FINAL_CORE[1], FINAL_CORE[2], Blocks.GLOWSTONE);
            for (int[] l : LECTERNS) q(l[0], l[1], l[2], facing(Blocks.LECTERN, Direction.SOUTH));
        }
    }
}
