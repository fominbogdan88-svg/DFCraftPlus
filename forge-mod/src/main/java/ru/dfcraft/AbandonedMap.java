package ru.dfcraft;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Карта «Заброшенного мира» (dfcraft:abandoned_world): загрузчик данных и строитель.
 *
 * <p>Сама карта лежит в {@code resources/dfcraft_maps/abandoned_world_v1.json} (см.
 * {@code maps/abandoned_world/README.md}): палитра блоков + список заливок
 * {@code [индекс, x1,y1,z1, x2,y2,z2]} в локальных координатах делянки {@link PlotAllocator}
 * (x/z = 0..55, земля — y = 64). Файл генерируется скриптом {@code tools/abandoned_world/gen_map.mjs}
 * и не содержит кода: чтобы поменять мир, правят JSON, а не Java.</p>
 *
 * <p>Строится при входе игрока, если версия постройки устарела или кафедры пропали
 * ({@link AbandonedWorld}); все блоки ставятся без обновления соседей (флаг 16),
 * чтобы не «осыпались» ковры, лозы и факелы.</p>
 */
final class AbandonedMap {
    static final String RESOURCE = "/dfcraft_maps/abandoned_world_v1.json";
    /** Число кафедр (заданий) в мире. */
    static final int LECTERNS = 3;
    /** UPDATE_CLIENTS (2) | UPDATE_KNOWN_SHAPE (16): показать клиенту, но не трогать соседей. */
    private static final int FLAGS = 2 | 16;
    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();

    record Point(int x, int y, int z) { }

    private static AbandonedMap cached;
    private static boolean failed;

    private final BlockState[] palette;
    private final int[][] fills;
    private final int[] clear;
    private final Point spawn;
    private final float spawnYaw;
    private final Point[] lecterns;

    private AbandonedMap(BlockState[] palette, int[][] fills, int[] clear, Point spawn, float spawnYaw, Point[] lecterns) {
        this.palette = palette;
        this.fills = fills;
        this.clear = clear;
        this.spawn = spawn;
        this.spawnYaw = spawnYaw;
        this.lecterns = lecterns;
    }

    /** Загружает карту один раз; при ошибке пишет её в лог и возвращает {@code null}. */
    static synchronized AbandonedMap tryGet() {
        if (cached != null) return cached;
        if (failed) return null;
        try (InputStream in = AbandonedMap.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IllegalStateException("ресурс не найден: " + RESOURCE);
            JsonObject root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            cached = parse(root);
            LOGGER.info("Заброшенный мир: карта загружена ({} заливок, {} блоков в палитре)", cached.fills.length, cached.palette.length);
            return cached;
        } catch (Exception e) {
            failed = true;
            LOGGER.error("Заброшенный мир: не удалось загрузить карту " + RESOURCE, e);
            return null;
        }
    }

    private static AbandonedMap parse(JsonObject root) {
        JsonArray pal = root.getAsJsonArray("palette");
        BlockState[] palette = new BlockState[pal.size()];
        for (int i = 0; i < palette.length; i++) palette[i] = parseState(pal.get(i).getAsString());

        JsonArray fl = root.getAsJsonArray("fills");
        int[][] fills = new int[fl.size()][];
        for (int i = 0; i < fills.length; i++) {
            JsonArray a = fl.get(i).getAsJsonArray();
            int[] f = new int[7];
            for (int k = 0; k < 7; k++) f[k] = a.get(k).getAsInt();
            if (f[0] < 0 || f[0] >= palette.length) throw new IllegalStateException("заливка " + i + ": нет блока " + f[0]);
            fills[i] = f;
        }

        JsonArray cl = root.getAsJsonArray("clear");
        int[] clear = new int[6];
        for (int k = 0; k < 6; k++) clear[k] = cl.get(k).getAsInt();

        JsonObject meta = root.getAsJsonObject("meta");
        JsonObject sp = meta.getAsJsonObject("spawn");
        Point spawn = new Point(sp.get("x").getAsInt(), sp.get("y").getAsInt(), sp.get("z").getAsInt());
        float yaw = sp.get("yaw").getAsFloat();

        JsonArray ls = meta.getAsJsonArray("lecterns");
        if (ls.size() != LECTERNS) throw new IllegalStateException("в карте должно быть " + LECTERNS + " кафедры");
        Point[] lecterns = new Point[LECTERNS];
        for (int i = 0; i < LECTERNS; i++) {
            JsonObject l = ls.get(i).getAsJsonObject();
            lecterns[i] = new Point(l.get("x").getAsInt(), l.get("y").getAsInt(), l.get("z").getAsInt());
        }
        return new AbandonedMap(palette, fills, clear, spawn, yaw, lecterns);
    }

    private static BlockState parseState(String text) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), text, false).blockState();
        } catch (CommandSyntaxException e) {
            LOGGER.warn("Заброшенный мир: неизвестный блок '{}' в палитре карты — заменён воздухом", text);
            return Blocks.AIR.defaultBlockState();
        }
    }

    Point spawn() { return spawn; }

    float spawnYaw() { return spawnYaw; }

    Point lectern(int index) { return lecterns[index]; }

    /** Строит мир на делянке игрока: сперва расчищает объём, затем применяет заливки по порядку. */
    void build(ServerLevel level, int originX, int originZ) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = clear[1]; y <= clear[4]; y++) {
            for (int z = clear[2]; z <= clear[5]; z++) {
                for (int x = clear[0]; x <= clear[3]; x++) {
                    level.setBlock(pos.set(originX + x, y, originZ + z), air, FLAGS);
                }
            }
        }
        for (int[] f : fills) {
            BlockState state = palette[f[0]];
            for (int y = f[2]; y <= f[5]; y++) {
                for (int z = f[3]; z <= f[6]; z++) {
                    for (int x = f[1]; x <= f[4]; x++) {
                        level.setBlock(pos.set(originX + x, y, originZ + z), state, FLAGS);
                    }
                }
            }
        }
    }
}
