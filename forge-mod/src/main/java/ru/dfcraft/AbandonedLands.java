package ru.dfcraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** Три заброшенные деревни Мира Ди. Постройка — детерминированная, закреплена за координатами. */
@Mod.EventBusSubscriber(modid = DFcraft.ID)
public final class AbandonedLands {
    public record Village(String id, int cx, int cz, int houses, int crosses, int signs, long seed, boolean church, boolean school) { }

    public static final Village VYSELKI = new Village("vyselki", 0, 0, 9, 14, 4, 1101L, false, false);
    public static final Village POGOST = new Village("pogost", 420, -180, 17, 31, 7, 2202L, true, false);
    public static final Village KAMENKA = new Village("kamenka", -380, 520, 30, 58, 12, 3303L, false, true);
    public static final Village[] ALL = {VYSELKI, POGOST, KAMENKA};
    static final int VERSION = 1;
    /** Верхний блок площадки, на которой стоят деревни и карта Ди (см. {@code AbandonedMap}). */
    public static final int GROUND_Y = 64;

    /** ЗАМЕНИТЬ: тексты табличек «Кафедры 3» из AbandonedWorld.java (4 строки на табличку). Кафедру 3 не менять! */
    static final String[][] HINTS = {
            {"[подсказка 1]", "", "", ""}, {"[подсказка 2]", "", "", ""}, {"[подсказка 3]", "", "", ""},
            {"[подсказка 4]", "", "", ""}, {"[подсказка 5]", "", "", ""}, {"[подсказка 6]", "", "", ""},
            {"[подсказка 7]", "", "", ""}, {"[подсказка 8]", "", "", ""}, {"[подсказка 9]", "", "", ""},
            {"[подсказка 10]", "", "", ""}, {"[подсказка 11]", "", "", ""}, {"[подсказка 12]", "", "", ""}};

    private AbandonedLands() { }

    // ------------------------------------------------------------------ данные мира
    static final class Data extends SavedData {
        final Set<String> built = new HashSet<>();
        final Set<Long> lamps = new HashSet<>();
        long crypt = Long.MIN_VALUE;          // позиция алтаря церкви Погоста

        static Data load(CompoundTag tag, HolderLookup.Provider reg) {
            Data d = new Data();
            for (Tag t : tag.getList("built", Tag.TAG_STRING)) d.built.add(t.getAsString());
            for (Tag t : tag.getList("lamps", Tag.TAG_LONG)) d.lamps.add(((LongTag) t).getAsLong());
            if (tag.contains("crypt")) d.crypt = tag.getLong("crypt");
            return d;
        }

        @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
            ListTag b = new ListTag(); for (String s : built) b.add(StringTag.valueOf(s)); tag.put("built", b);
            ListTag l = new ListTag(); for (long p : lamps) l.add(LongTag.valueOf(p)); tag.put("lamps", l);
            if (crypt != Long.MIN_VALUE) tag.putLong("crypt", crypt);
            return tag;
        }
    }

    static Data data(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load, null), "dfcraft_lands");
    }

    /**
     * Мир, в котором стоят заброшенные деревни: Заброшенный мир Ди ({@code dfcraft:abandoned_world}).
     *
     * <p>Раньше деревни строились в обычном мире рядом со спавном — из-за этого на спавне был туман земель
     * и постоянная гроза. Теперь «город» живёт там же, где и остальной Мир Ди, а обычный спавн остаётся
     * ванильным. Если измерение почему-то недоступно, возвращаем обычный мир, чтобы мод не падал.
     */
    static ServerLevel levels(net.minecraft.server.MinecraftServer server) {
        ServerLevel lands = server.getLevel(AbandonedWorld.DIMENSION);
        return lands != null ? lands : server.overworld();
    }

    private static String key(Village v) { return v.id() + ":" + VERSION; }

    // ------------------------------------------------------------------ запуск
    private static final Deque<Runnable> QUEUE = new ArrayDeque<>();

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        ServerLevel lands = levels(e.getServer());
        Data d = data(lands);
        QUEUE.clear();
        // Все три деревни идут через очередь (одна постройка за тик), иначе старт сервера подтормаживал.
        for (Village v : ALL) if (!d.built.contains(key(v))) QUEUE.addAll(new Gen(lands, v).jobs());
        // В старых сохранёнках деревни уже стоят в обычном мире: уводим спавн из них. В новых мирах
        // деревни строятся в сером измерении, и спавн остаётся обычным, ванильным.
        ServerLevel ow = e.getServer().overworld();
        if (ow != null && !data(ow).built.isEmpty()) LandsSpawn.ensureNormalSpawn(ow);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent.Post e) {
        ServerLevel lands = levels(e.getServer());
        if (lands == null) return;
        Runnable job = QUEUE.poll();                                                                // одна постройка за тик
        if (job != null) job.run();
        if (e.getServer().getTickCount() % 40 == 0) flicker(lands);
        if (e.getServer().getTickCount() % 400 == 0) atmosphere(lands);
    }

    /** Фонари мерцают. */
    private static void flicker(ServerLevel ow) {
        Data d = data(ow);
        if (d.lamps.isEmpty() || ow.players().isEmpty()) return;
        for (long l : d.lamps) {
            BlockPos p = BlockPos.of(l);
            if (!ow.isLoaded(p) || ow.random.nextInt(6) != 0) continue;
            BlockState s = ow.getBlockState(p);
            if (s.is(Blocks.REDSTONE_LAMP)) ow.setBlock(p, s.setValue(RedstoneLampBlock.LIT, !s.getValue(RedstoneLampBlock.LIT)), 2);
        }
    }

    /** Постоянная гроза возле деревень (тёмное небо) и редкие вороны. Туман — на клиенте (LandsFog). */
    private static void atmosphere(ServerLevel ow) {
        for (ServerPlayer p : ow.players()) {
            if (nearest(p.getX(), p.getZ()) > 110) continue;
            if (!ow.isThundering()) ow.setWeatherParameters(0, 12000, true, true);
            if (ow.random.nextInt(4) == 0) {
                BlockPos at = BlockPos.containing(p.getX() + ow.random.nextInt(25) - 12, p.getY() + 8, p.getZ() + ow.random.nextInt(25) - 12);
                var bat = EntityType.BAT.spawn(ow, at, MobSpawnType.EVENT);
                if (bat != null) {
                    bat.setCustomName(Component.literal("Ворона"));
                    ow.playSound(null, at, SoundEvents.PARROT_AMBIENT, SoundSource.AMBIENT, 0.5f, 0.5f);
                }
            }
        }
    }

    public static double nearest(double x, double z) {
        double best = Double.MAX_VALUE;
        for (Village v : ALL) best = Math.min(best, Math.hypot(x - v.cx(), z - v.cz()));
        return best;
    }

    public static Village nearestVillage(double x, double z) {
        Village best = VYSELKI; double bd = Double.MAX_VALUE;
        for (Village v : ALL) { double d = Math.hypot(x - v.cx(), z - v.cz()); if (d < bd) { bd = d; best = v; } }
        return best;
    }

    // ====================================================================== генератор одной деревни
    private static final class Gen {
        /** Бетонная площадка заброшенного мира: под ней пустота, поэтому деревня строится строго на ней. */
        private static final int GREY_FLOOR = GROUND_Y;

        final ServerLevel lv; final Village v; final Random r; final boolean grey;
        final List<int[]> houses = new ArrayList<>();
        final List<int[]> reserved = new ArrayList<>();
        int budget;
        int signNo;

        Gen(ServerLevel lv, Village v) {
            this.lv = lv; this.v = v; this.r = new Random(v.seed()); this.budget = v.crosses();
            this.grey = lv.dimension().equals(AbandonedWorld.DIMENSION);
            int cx = v.cx(), cz = v.cz();
            reserved.add(new int[]{cx - 10, cz - 10, cx + 10, cz + 10});                              // площадь/колодец
            reserved.add(new int[]{cx - 4, cz - 30, cx + 4, cz - 10});                                // въездная дорога
            if (v.church()) { reserved.add(new int[]{cx - 6, cz + 21, cx + 22, cz + 41}); reserved.add(new int[]{cx + 24, cz + 20, cx + 56, cz + 54}); }
            if (v.school()) reserved.add(new int[]{cx + 12, cz - 8, cx + 32, cz + 10});
            int i = 0, guard = 0;
            while (houses.size() < v.houses() && guard++ < 4000) {
                double ang = i * 2.39996 + r.nextDouble() * 0.4, rad = 20 + 8.5 * Math.sqrt(i);
                i++;
                int x = cx + (int) Math.round(Math.cos(ang) * rad), z = cz + (int) Math.round(Math.sin(ang) * rad);
                int w = 5 + 2 * r.nextInt(3), d = 5 + 2 * r.nextInt(2);                              // d нечётное — нужно для конька
                int[] rect = {x - 3, z - 3, x + w + 3, z + d + 3};
                if (hits(rect)) continue;
                houses.add(new int[]{x, z, w, d});
                reserved.add(rect);
            }
        }

        boolean hits(int[] a) {
            for (int[] b : reserved) if (a[0] <= b[2] && a[2] >= b[0] && a[1] <= b[3] && a[3] >= b[1]) return true;
            return false;
        }

        List<Runnable> jobs() {
            List<Runnable> j = new ArrayList<>();
            j.addAll(base());
            j.add(this::square);
            if (v.church()) j.add(this::church);
            if (v.school()) j.add(this::school);
            int idx = 0;
            for (int[] h : houses) {
                final int n = idx++;
                j.add(() -> house(h[0], h[1], h[2], h[3], n % 3 == 0, n % 3 == 1));
            }
            j.add(this::cemeteryAndRoadside);
            j.add(this::paths);
            j.add(this::signs);
            j.add(this::deadTrees);
            j.add(() -> { Data d = data(lv); d.built.add(key(v)); d.setDirty(); });
            return j;
        }

        /**
         * Бетонная площадка посёлка: в заброшенном мире под деревней нет рельефа, только пустота.
         *
         * <p>Старый серый мир генерировал пол целиком; теперь мир — плоская пустота с островом карты Ди,
         * поэтому под каждой деревней нужно насыпать свою площадку. Чтобы не подвешивать сервер, работа
         * режется на полосы по {@value #STRIP} блоков: одна полоса — одна порция очереди (один тик).
         */
        private static final int STRIP = 8;

        private List<Runnable> base() {
            List<Runnable> jobs = new ArrayList<>();
            if (!grey) return jobs;                                       // старые сохранёнки: деревни в обычном мире
            int radius = v.houses() >= 20 ? 130 : 95;
            int cx = v.cx(), cz = v.cz();
            int[] wobble = new int[360];                                  // рваный край, чтобы не читался квадрат
            for (int a = 0; a < 360; a++)
                wobble[a] = (int) Math.round(Math.sin(Math.toRadians(a * 3)) * 5 + Math.sin(Math.toRadians(a * 7 + 31)) * 4);
            for (int x0 = cx - radius; x0 <= cx + radius; x0 += STRIP) {
                final int from = x0, to = Math.min(x0 + STRIP - 1, cx + radius);
                jobs.add(() -> {
                    for (int x = from; x <= to; x++) {
                        for (int z = cz - radius; z <= cz + radius; z++) {
                            double d = Math.hypot(x - cx, z - cz);
                            int deg = (int) Math.toDegrees(Math.atan2(z - cz, x - cx));
                            if (deg < 0) deg += 360;
                            if (d > radius + wobble[deg]) continue;
                            plate(x, z);
                        }
                    }
                });
            }
            return jobs;
        }

        /** Столбик площадки: бетон сверху, камень под ним, бедрок в основании — падать некуда. */
        private void plate(int x, int z) {
            int h = Math.abs((x * 31 + z * 17) % 97);
            BlockState top = h < 6 ? Blocks.GRAY_CONCRETE.defaultBlockState()
                    : h < 14 ? Blocks.STONE_BRICKS.defaultBlockState()
                    : h < 22 ? Blocks.COBBLESTONE.defaultBlockState()
                    : Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
            if (lv.getBlockState(bp(x, GREY_FLOOR, z)).is(top.getBlock())) return;   // уже на месте
            set(x, GREY_FLOOR, z, top);
            set(x, GREY_FLOOR - 1, z, h < 30 ? Blocks.STONE_BRICKS : Blocks.STONE);
            set(x, GREY_FLOOR - 2, z, Blocks.STONE);
            set(x, GREY_FLOOR - 3, z, Blocks.STONE);
            set(x, GREY_FLOOR - 4, z, Blocks.COBBLESTONE);
            set(x, GREY_FLOOR - 5, z, Blocks.BEDROCK);
        }

        // ------------------------------------------------------------ примитивы
        BlockPos bp(int x, int y, int z) { return new BlockPos(x, y, z); }
        void set(int x, int y, int z, BlockState s) { lv.setBlock(bp(x, y, z), s, 2); }
        void set(int x, int y, int z, net.minecraft.world.level.block.Block b) { set(x, y, z, b.defaultBlockState()); }
        void setU(int x, int y, int z, net.minecraft.world.level.block.Block b) { lv.setBlock(bp(x, y, z), b.defaultBlockState(), 3); }

        int ground(int x, int z) {
            if (grey) return GREY_FLOOR;                          // в сером измерении земля — бетонная плита
            int y = lv.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
            for (; y > lv.getMinBuildHeight(); y--) {
                BlockState s = lv.getBlockState(bp(x, y, z));
                if (s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(Blocks.GRAVEL)
                        || s.is(BlockTags.TERRACOTTA) || s.is(Blocks.SNOW_BLOCK)) return y;
            }
            return lv.getSeaLevel();
        }

        BlockState soil() {
            int p = r.nextInt(10);
            if (grey) {                                           // мёртвая земля Мира Ди: пепел, бетон, гравий
                if (p < 4) return ModBlocks.ASH_GRAVEL.get().defaultBlockState();
                if (p < 7) return ModBlocks.CRACKED_CONCRETE.get().defaultBlockState();
                return (p < 9 ? Blocks.GRAVEL : Blocks.COARSE_DIRT).defaultBlockState();
            }
            return (p < 4 ? Blocks.COARSE_DIRT : p < 8 ? Blocks.GRASS_BLOCK : p < 9 ? Blocks.PODZOL : Blocks.GRAVEL).defaultBlockState();
        }

        /** Выровнять площадку и вернуть уровень верхнего блока земли (стройка начинается с y+1). */
        int flatten(int x1, int z1, int x2, int z2) {
            int sum = ground(x1, z1) + ground(x2, z1) + ground(x1, z2) + ground(x2, z2) + ground((x1 + x2) / 2, (z1 + z2) / 2);
            int y = grey ? GREY_FLOOR : Math.max(Math.round(sum / 5f), lv.getSeaLevel());
            for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
                int g = ground(x, z);
                for (int yy = Math.min(g, y) - 2; yy < y; yy++)
                    set(x, yy, z, grey ? ModBlocks.CRACKED_CONCRETE.get() : Blocks.DIRT);
                set(x, y, z, soil());
                for (int yy = y + 1; yy <= y + 14; yy++) set(x, yy, z, Blocks.AIR);
            }
            return y;
        }

        /** Перевёрнутый крест: вертикаль h блоков, перекладина на 2-м блоке СНИЗУ (ниже центра). */
        boolean cross(int x, int groundY, int z, int h, boolean alongX) {
            if (budget <= 0) return false;
            budget--;
            for (int i = 1; i <= h; i++) setU(x, groundY + i, z, Blocks.DARK_OAK_FENCE);
            int bx = alongX ? 1 : 0, bz = alongX ? 0 : 1;
            setU(x + bx, groundY + 2, z + bz, Blocks.DARK_OAK_FENCE);
            setU(x - bx, groundY + 2, z - bz, Blocks.DARK_OAK_FENCE);
            return true;
        }

        void lamp(int x, int z) {
            int g = ground(x, z);
            for (int i = 1; i <= 3; i++) setU(x, g + i, z, Blocks.DARK_OAK_FENCE);
            set(x, g + 4, z, Blocks.REDSTONE_LAMP);                                    // выключен; часть мерцает
            if (r.nextInt(3) == 0) { Data d = data(lv); d.lamps.add(bp(x, g + 4, z).asLong()); d.setDirty(); }
        }

        void sign(int x, int z, Direction face) {
            int g = ground(x, z);
            int rot = switch (face) { case SOUTH -> 0; case WEST -> 4; case NORTH -> 8; default -> 12; };
            BlockPos p = bp(x, g + 1, z);
            BlockState st = Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, rot);
            lv.setBlock(p, st, 3);
            if (lv.getBlockEntity(p) instanceof SignBlockEntity be) {
                String[] lines = HINTS[signNo++ % HINTS.length];
                SignText t = be.getFrontText();
                for (int i = 0; i < 4; i++) t = t.setMessage(i, Component.literal(lines[i]));
                be.setText(t, true);
                be.setChanged();
                lv.sendBlockUpdated(p, st, st, 3);
            }
        }

        // ------------------------------------------------------------ площадь и колодец
        void square() {
            int cx = v.cx(), cz = v.cz();
            int y = flatten(cx - 9, cz - 9, cx + 9, cz + 9);
            for (int x = cx - 8; x <= cx + 8; x++) for (int z = cz - 8; z <= cz + 8; z++) {
                if (Math.hypot(x - cx, z - cz) <= (v.school() ? 8 : 5)) set(x, y, z, r.nextInt(4) == 0 ? Blocks.MOSSY_COBBLESTONE : r.nextInt(3) == 0 ? Blocks.GRAVEL : Blocks.COBBLESTONE);
            }
            // колодец
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (dx != 0 || dz != 0) setU(cx + dx, y + 1, cz + dz, Blocks.MOSSY_COBBLESTONE_WALL);
            set(cx, y, cz, Blocks.WATER); set(cx, y - 1, cz, Blocks.WATER); set(cx, y - 2, cz, Blocks.COBBLESTONE);
            for (int[] c : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) { setU(cx + c[0], y + 2, cz + c[1], Blocks.DARK_OAK_FENCE); setU(cx + c[0], y + 3, cz + c[1], Blocks.DARK_OAK_FENCE); }
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (r.nextInt(5) != 0) set(cx + dx, y + 4, cz + dz, Blocks.DARK_OAK_SLAB);
            cross(cx + 3, y, cz + 3, 4, true);                                         // у колодца
            if (v.school()) {                                                          // Каменка: большой перевёрнутый крест на площади
                for (int i = 1; i <= 11; i++) setU(cx - 5, y + i, cz, Blocks.DARK_OAK_LOG);
                for (int k = -3; k <= 3; k++) setU(cx - 5, y + 4, cz + k, Blocks.DARK_OAK_LOG);       // перекладина на 4-м блоке — ниже центра (5.5)
                budget = Math.max(0, budget - 1);
            }
            // въезд: фонари и табличка
            lamp(cx - 3, cz - 24); lamp(cx + 3, cz - 24);
            lamp(cx - 8, cz - 8); lamp(cx + 8, cz + 8);
        }

        // ------------------------------------------------------------ дома
        void house(int x, int z, int w, int d, boolean roofCross, boolean doorCross) {
            int y = flatten(x - 1, z - 1, x + w, z + d);
            int top = y + 4;
            for (int xx = x; xx < x + w; xx++) for (int zz = z; zz < z + d; zz++) set(xx, y, zz, r.nextInt(5) == 0 ? Blocks.COBBLESTONE : Blocks.DARK_OAK_PLANKS);
            int doorX = x + w / 2;
            for (int yy = y + 1; yy <= top; yy++) {
                for (int xx = x; xx < x + w; xx++) for (int zz = z; zz < z + d; zz++) {
                    boolean edge = xx == x || xx == x + w - 1 || zz == z || zz == z + d - 1;
                    if (!edge) { set(xx, yy, zz, Blocks.AIR); continue; }
                    boolean corner = (xx == x || xx == x + w - 1) && (zz == z || zz == z + d - 1);
                    double p = r.nextDouble();
                    if (yy >= y + 3 && p < 0.25) set(xx, yy, zz, Blocks.AIR);               // обвалилась кладка
                    else if (p < 0.10) set(xx, yy, zz, Blocks.MOSSY_COBBLESTONE);
                    else set(xx, yy, zz, corner ? Blocks.DARK_OAK_LOG : Blocks.DARK_OAK_PLANKS);
                }
            }
            // дверь (сломана) и забитые окна
            set(doorX, y + 1, z + d - 1, Blocks.AIR); set(doorX, y + 2, z + d - 1, Blocks.AIR);
            if (r.nextBoolean()) set(doorX, y + 1, z + d - 1, Blocks.DARK_OAK_DOOR);
            BlockState board = Blocks.DARK_OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP);
            for (int xx = x + 2; xx < x + w - 2; xx += 2) { set(xx, y + 2, z, board); if (xx != doorX) set(xx, y + 2, z + d - 1, board); }
            for (int zz = z + 2; zz < z + d - 2; zz += 2) { set(x, y + 2, zz, board); set(x + w - 1, y + 2, zz, board); }
            // крыша (двускатная, часть обвалилась)
            int ridgeY = top;
            for (int k = 0; ; k++) {
                int zn = z - 1 + k, zs = z + d - 1 + 1 - k, yy = top + k;
                if (zn > zs) break;
                for (int xx = x - 1; xx <= x + w; xx++) {
                    if (zn == zs) { if (r.nextInt(5) != 0) set(xx, yy, zn, Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM)); ridgeY = yy; }
                    else {
                        if (r.nextInt(100) >= 22) set(xx, yy, zn, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
                        if (r.nextInt(100) >= 22) set(xx, yy, zs, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
                    }
                }
                if (zn == zs) break;
            }
            // внутри: паутина и пустой сундук (кроватей нет: половинчатая кровать в доме смотрелась как баг)
            for (int[] c : new int[][]{{x + 1, z + 1}, {x + w - 2, z + 1}, {x + 1, z + d - 2}}) if (r.nextInt(3) != 0) set(c[0], top, c[1], Blocks.COBWEB);
            set(x + w - 2, y + 1, z + 1, Blocks.CHEST.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
            if (roofCross) cross(x + w / 2, ridgeY, z + d / 2, 3, true);               // на крыше (над коньком)
            if (doorCross) cross(doorX + 2, y, z + d + 1, 4, true);                   // у двери
            if (r.nextInt(3) == 0) for (int xx = x - 2; xx <= x + w + 1; xx++) if (r.nextInt(3) != 0) setU(xx, y + 1, z + d + 2, Blocks.DARK_OAK_FENCE);     // обломки забора
            if (r.nextInt(4) == 0) cross(x - 2, y, z + d / 2, 4, false);              // на заборе
        }

        // ------------------------------------------------------------ церковь Погоста со скрытым входом в Крипту
        void church() {
            int cx = v.cx(), cz = v.cz();
            int x1 = cx - 4, x2 = cx + 20, z1 = cz + 24, z2 = cz + 32;                 // длинная ось вдоль X, 25 x 9
            int y = flatten(x1 - 1, z1 - 1, x2 + 1, z2 + 1);
            for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) set(x, y, z, r.nextInt(6) == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS);
            for (int yy = y + 1; yy <= y + 7; yy++) for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
                boolean edge = x == x1 || x == x2 || z == z1 || z == z2;
                if (!edge) { set(x, yy, z, Blocks.AIR); continue; }
                double p = r.nextDouble();
                if (yy >= y + 5 && p < 0.22) set(x, yy, z, Blocks.AIR);
                else set(x, yy, z, p < 0.15 ? Blocks.MOSSY_STONE_BRICKS : p < 0.25 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS);
            }
            set(x1, y + 1, (z1 + z2) / 2, Blocks.AIR); set(x1, y + 2, (z1 + z2) / 2, Blocks.AIR);           // вход с запада
            for (int z = z1 + 2; z < z2 - 1; z += 3) { set(x1, y + 3, z, Blocks.AIR); set(x2, y + 3, z, Blocks.AIR); }   // выбитые окна
            for (int k = 0; ; k++) {                                                    // крыша, часть провалена
                int zn = z1 - 1 + k, zs = z2 + 1 - k, yy = y + 7 + k;
                if (zn > zs) break;
                for (int x = x1 - 1; x <= x2 + 1; x++) {
                    if (zn == zs) { if (r.nextInt(4) != 0) set(x, yy, zn, Blocks.DEEPSLATE_BRICK_SLAB); }
                    else {
                        if (r.nextInt(100) >= 30) set(x, yy, zn, Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
                        if (r.nextInt(100) >= 30) set(x, yy, zs, Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
                    }
                }
                if (zn == zs) break;
            }
            int zm = (z1 + z2) / 2;
            for (int x = x1 + 3; x <= x2 - 6; x += 2) for (int dz : new int[]{-3, -2, 2, 3}) set(x, y + 1, zm + dz, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));   // скамьи
            // алтарь у восточной стены; ПОД ним скрытая шахта в Крипту
            int ax = x2 - 2;
            for (int dz = -1; dz <= 1; dz++) set(ax, y + 1, zm + dz, Blocks.POLISHED_BLACKSTONE_BRICKS);
            set(ax, y + 2, zm, Blocks.CHISELED_STONE_BRICKS);                           // верхний блок алтаря (ПКМ присев — открывает вход)
            Data d = data(lv); d.crypt = bp(ax, y + 2, zm).asLong(); d.setDirty();
            // крипта: шахта вниз и комната 9x5x4
            int cy = y - 9;                                                              // пол комнаты; потолок на cy+4 = y-5
            for (int x = ax - 4; x <= ax + 4; x++) for (int z = zm - 2; z <= zm + 2; z++) {
                for (int yy = cy - 1; yy <= cy + 4; yy++) set(x, yy, z, (yy == cy - 1 || yy == cy + 4 || x == ax - 4 || x == ax + 4 || z == zm - 2 || z == zm + 2) ? Blocks.DEEPSLATE_BRICKS : Blocks.AIR);
            }
            for (int yy = cy + 4; yy <= y - 1; yy++) {                                   // шахта от потолка комнаты до пола церкви
                set(ax, yy, zm, Blocks.AIR);
                set(ax + 1, yy, zm, Blocks.STONE_BRICKS);                                // опора для лестницы
                set(ax, yy, zm, Blocks.LADDER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.WEST));
            }
            set(ax, cy + 3, zm, Blocks.LADDER.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.WEST));
            set(ax + 1, cy + 3, zm, Blocks.DEEPSLATE_BRICKS);
            set(ax, y, zm, Blocks.STONE_BRICKS);                                         // скрытая крышка шахты (убирается в CryptEntrance)
            for (int dz = -1; dz <= 1; dz += 2) { set(ax - 2, cy, zm + dz, Blocks.STONE_SLAB); set(ax + 2, cy, zm + dz, Blocks.STONE_SLAB); }      // саркофаги
            set(ax, cy + 3, zm + 1, Blocks.SOUL_LANTERN);
            set(ax - 3, cy, zm, Blocks.CHEST.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));   // ПЛЕЙСХОЛДЕР: подключить механику Крипты (см. B11)
            cross(x1 - 2, y, zm, 5, false);
            cross(x2 + 2, y, zm, 5, false);
        }

        // ------------------------------------------------------------ школа Каменки
        void school() {
            int cx = v.cx(), cz = v.cz();
            int x1 = cx + 14, x2 = cx + 30, z1 = cz - 4, z2 = cz + 4;                  // 17 x 9, ось вдоль X
            int y = flatten(x1 - 1, z1 - 1, x2 + 1, z2 + 1);
            for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) set(x, y, z, Blocks.STONE_BRICKS);
            for (int yy = y + 1; yy <= y + 6; yy++) for (int x = x1; x <= x2; x++) for (int z = z1; z <= z2; z++) {
                boolean edge = x == x1 || x == x2 || z == z1 || z == z2;
                if (!edge) { set(x, yy, z, Blocks.AIR); continue; }
                double p = r.nextDouble();
                if (yy >= y + 5 && p < 0.2) set(x, yy, z, Blocks.AIR);
                else set(x, yy, z, p < 0.12 ? Blocks.MOSSY_COBBLESTONE : Blocks.BRICKS);
            }
            for (int x = x1 + 2; x < x2 - 1; x += 3) { for (int yy = y + 2; yy <= y + 3; yy++) { set(x, yy, z1, Blocks.AIR); set(x, yy, z2, Blocks.AIR); } }   // выбитые окна
            set(x1 + 8, y + 1, z1, Blocks.AIR); set(x1 + 8, y + 2, z1, Blocks.AIR);       // вход с севера (к площади)
            for (int x = x1 + 2; x <= x2 - 2; x += 2) for (int z = z1 + 2; z <= z2 - 2; z += 2) {                                          // парты
                set(x, y + 1, z, Blocks.OAK_PRESSURE_PLATE);
            }
            for (int x = x1 + 2; x <= x1 + 8; x++) set(x, y + 3, z2 - 1, Blocks.BLACK_CONCRETE);                                         // доска
            set(x1 + 4, y + 1, z2 - 1, Blocks.COBWEB);
            for (int k = 0; ; k++) {
                int zn = z1 - 1 + k, zs = z2 + 1 - k, yy = y + 6 + k;
                if (zn > zs) break;
                for (int x = x1 - 1; x <= x2 + 1; x++) {
                    if (zn == zs) { if (r.nextInt(4) != 0) set(x, yy, zn, Blocks.BRICK_SLAB); }
                    else {
                        if (r.nextInt(100) >= 28) set(x, yy, zn, Blocks.BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
                        if (r.nextInt(100) >= 28) set(x, yy, zs, Blocks.BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
                    }
                }
                if (zn == zs) break;
            }
            cross(x1 + 8, y + 6 + (z2 - z1 + 3) / 2, (z1 + z2) / 2, 3, true);
        }

        // ------------------------------------------------------------ кладбище / обочины / заборы
        void cemeteryAndRoadside() {
            int cx = v.cx(), cz = v.cz();
            if (v.church()) {                                                           // кладбище справа от церкви
                for (int x = cx + 26; x <= cx + 54 && budget > 0; x += 4) for (int z = cz + 22; z <= cz + 52 && budget > 0; z += 3) {
                    int y = flatten(x - 1, z - 1, x + 1, z + 1);
                    set(x, y + 1, z + 1, Blocks.COARSE_DIRT);                           // холмик
                    cross(x, y, z, 4, true);
                }
            }
            int guard = 0;
            while (budget > 0 && guard++ < 400) {                                       // у дорог и на заборах
                double ang = r.nextDouble() * Math.PI * 2, rad = 14 + r.nextDouble() * 52;
                int x = cx + (int) Math.round(Math.cos(ang) * rad), z = cz + (int) Math.round(Math.sin(ang) * rad);
                if (hits(new int[]{x - 1, z - 1, x + 1, z + 1})) continue;
                cross(x, ground(x, z), z, r.nextBoolean() ? 4 : 5, r.nextBoolean());
            }
        }

        // ------------------------------------------------------------ дорога-«тропа»
        void paths() {
            int cx = v.cx(), cz = v.cz();
            line(cx, cz - 24, cx, cz);                                                  // въезд
            for (int[] h : houses) line(cx, cz, h[0] + h[2] / 2, h[1] + h[3] + 1);
            if (v.church()) line(cx, cz, cx + 8, cz + 22);
            if (v.school()) line(cx, cz, cx + 22, cz - 5);
        }

        void line(int x1, int z1, int x2, int z2) {
            int dx = Math.abs(x2 - x1), dz = Math.abs(z2 - z1), sx = x1 < x2 ? 1 : -1, sz = z1 < z2 ? 1 : -1, err = dx - dz;
            int x = x1, z = z1;
            while (true) {
                int g = ground(x, z);
                BlockState s = lv.getBlockState(bp(x, g, z));
                if (!s.is(Blocks.COBBLESTONE) && !s.is(Blocks.MOSSY_COBBLESTONE) && !s.is(Blocks.DARK_OAK_PLANKS))
                    set(x, g, z, r.nextInt(3) == 0 ? Blocks.GRAVEL : Blocks.DIRT_PATH);
                if (x == x2 && z == z2) break;
                int e2 = 2 * err;
                if (e2 > -dz) { err -= dz; x += sx; }
                if (e2 < dx) { err += dx; z += sz; }
            }
        }

        // ------------------------------------------------------------ таблички с подсказками
        void signs() {
            sign(v.cx() + 2, v.cz() - 22, Direction.SOUTH);                              // у въезда
            int placed = 1;
            for (int i = 0; placed < v.signs() && !houses.isEmpty(); i++, placed++) {
                int[] h = houses.get(i % houses.size());
                sign(h[0] + h[2] / 2 - 2, h[1] + h[3] + 1, Direction.SOUTH);             // возле входа
            }
        }

        void deadTrees() {
            int n = 6 + v.houses() / 2;
            for (int i = 0; i < n; i++) {
                double ang = r.nextDouble() * Math.PI * 2, rad = 25 + r.nextDouble() * 55;
                int x = v.cx() + (int) Math.round(Math.cos(ang) * rad), z = v.cz() + (int) Math.round(Math.sin(ang) * rad);
                if (hits(new int[]{x - 1, z - 1, x + 1, z + 1})) continue;
                int g = ground(x, z), h = 5 + r.nextInt(3);
                for (int y = 1; y <= h; y++) set(x, g + y, z, Blocks.DARK_OAK_LOG);
                for (Direction dir : Direction.Plane.HORIZONTAL) if (r.nextBoolean()) { set(x + dir.getStepX(), g + h - 1, z + dir.getStepZ(), Blocks.DARK_OAK_FENCE); }
            }
        }
    }
}
