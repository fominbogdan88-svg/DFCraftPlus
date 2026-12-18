package ru.dfcraft;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Phone/Telegram entry point and server-side dispatch for Momo Taxi. */
public final class MomoTaxiService {
    private static final Pattern TELEGRAM_ROUTE = Pattern.compile(
        "^(?:момо\\s+такси|momo\\s+taxi|такси|taxi)(?:\\s+(-?\\d{1,8})\\s+(-?\\d{1,8}))?$");
    private static final Pattern TELEGRAM_CANCEL = Pattern.compile("^(?:отмена(?:\\s+такси)?|cancel(?:\\s+taxi)?)$");
    private static final Map<UUID, MomoTaxiEntity> ACTIVE = new HashMap<>();

    public record TaxiView(boolean active, int x, int z) { }

    /** Recognize direct requests sent in the built-in Telegram conversation. */
    static boolean handleTelegram(ServerPlayer player, String submitted) {
        String text = submitted.strip().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        if (TELEGRAM_CANCEL.matcher(text).matches()) {
            cancel(player);
            return true;
        }
        Matcher request = TELEGRAM_ROUTE.matcher(text);
        if (!request.matches()) return false;
        if (request.group(1) == null) {
            ChatService.taxiReply(player, "Откройте кнопку «Момо такси» в этой группе и заполните поля X и Z.");
            return true;
        }
        try {
            request(player, Integer.parseInt(request.group(1)), Integer.parseInt(request.group(2)));
        } catch (NumberFormatException ignored) {
            ChatService.taxiReply(player, "Координаты X и Z должны быть целыми числами.");
        }
        return true;
    }

    static TaxiView view(ServerPlayer player) {
        MomoTaxiEntity taxi = ACTIVE.get(player.getUUID());
        if (taxi == null || taxi.isRemoved() || !taxi.isDriving()) return new TaxiView(false, 0, 0);
        BlockPos destination = taxi.destination();
        return new TaxiView(true, destination.getX(), destination.getZ());
    }

    static int request(ServerPlayer player, String coordinates) {
        String[] parts = coordinates == null ? new String[0] : coordinates.strip().split("[,\\s]+", 3);
        if (parts.length != 2) {
            ChatService.taxiReply(player, "Укажите ровно две целые координаты: X и Z.");
            return 0;
        }
        try {
            return request(player, Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
        } catch (NumberFormatException ex) {
            ChatService.taxiReply(player, "Координаты X и Z должны быть целыми числами.");
            return 0;
        }
    }

    static int request(ServerPlayer player, int x, int z) {
        if (AbandonedWorld.inside(player) || NazarArena.inside(player)) {
            ChatService.taxiReply(player, "Момо такси недоступно в Заброшенном мире и на арене Батёка.");
            return 0;
        }
        if (!DFcraft.hasPhone(player)) {
            ChatService.taxiReply(player, "Для вызова Момо такси нужен телефон в инвентаре.");
            return 0;
        }
        if (!player.isAlive() || player.isSpectator()) {
            ChatService.taxiReply(player, "Нельзя вызвать такси сейчас.");
            return 0;
        }
        // Патч P3: сидишь в лодке/на лошади/в чужом такси — просто слезаем, а не отказываем.
        if (player.getVehicle() != null) player.stopRiding();
        MomoTaxiEntity existing = ACTIVE.get(player.getUUID());
        if (existing != null && !existing.isRemoved() && existing.isDriving()) {
            ChatService.taxiReply(player, "Такси уже в пути. Откройте «Момо такси» и отмените текущую поездку.");
            return 0;
        }
        ACTIVE.remove(player.getUUID());
        if (!(player.level() instanceof ServerLevel level)) return 0;

        if (Math.abs(x) > 29_999_984 || Math.abs(z) > 29_999_984) {
            ChatService.taxiReply(player, "Координаты выходят за безопасные границы мира.");
            return 0;
        }
        BlockPos borderCheck = new BlockPos(x, level.getMinBuildHeight(), z);
        if (!level.getWorldBorder().isWithinBounds(borderCheck)) {
            ChatService.taxiReply(player, "Пункт назначения находится за границей мира.");
            return 0;
        }

        BlockPos destination = findNonLavaLanding(level, x, z, 4);
        if (destination == null) {
            ChatService.taxiReply(player, "Не удалось найти точку высадки без лавы у X=" + x + ", Z=" + z +
                " и в радиусе 4 блоков. В лаву такси не высаживает.");
            return 0;
        }
        Vec3 look = player.getLookAngle();
        double horizontalLength = Math.hypot(look.x, look.z);
        double forwardX = horizontalLength < 1.0e-4 ? 0.0 : look.x / horizontalLength;
        double forwardZ = horizontalLength < 1.0e-4 ? 1.0 : look.z / horizontalLength;
        MomoTaxiEntity taxi = ModEntities.MOMO_TAXI.get().create(level);
        if (taxi == null) {
            ChatService.taxiReply(player, "Не удалось вызвать Момо такси.");
            return 0;
        }
        float yaw = (float)(Math.atan2(-forwardX, forwardZ) * 180.0 / Math.PI);
        // Патч P3: поверхность не важна. Такси летит (noGravity) и может появиться в воздухе, над водой, в пещере.
        // Ищем свободную точку вокруг игрока; если свободной нет — ставим в позицию игрока (оно «призрачное»: не получает урон).
        if (!placeTaxiAnywhere(level, taxi, player, forwardX, forwardZ, yaw) || !level.addFreshEntity(taxi)) {
            taxi.discard();
            ChatService.taxiReply(player, "Не удалось вызвать Момо такси. Попробуйте ещё раз.");
            return 0;
        }
        if (!player.startRiding(taxi, true)) {
            taxi.discard();
            ChatService.taxiReply(player, "Не удалось посадить вас в такси.");
            return 0;
        }
        taxi.beginTrip(player, destination);
        DFcraft.grantAdvancement(player, "car_driver");
        ACTIVE.put(player.getUUID(), taxi);
        ChatService.taxiReply(player, "Момо такси подъехало где угодно (поверхность не важна), везёт бесплатно к X=" + destination.getX() + ", Z=" + destination.getZ() + ". Высота выбрана автоматически; лимита расстояния нет.");
        PhoneNetwork.sync(player);
        return 1;
    }

    /**
     * Патч P3. Ставит такси рядом с игроком БЕЗ требования «безопасной поверхности»:
     * сначала пробуем точки спереди на разной высоте, затем рядом, и в крайнем случае — прямо на игрока.
     */
    private static boolean placeTaxiAnywhere(ServerLevel level, MomoTaxiEntity taxi, ServerPlayer player,
                                             double fx, double fz, float yaw) {
        double rx = -fz, rz = fx;
        double[] forward = {4.0, 3.0, 5.0, 0.0, -3.0};
        double[] side = {0.0, 3.0, -3.0};
        double[] up = {0.0, 1.0, 2.0, 3.0, 5.0};
        for (double dy : up) {
            for (double f : forward) {
                for (double s : side) {
                    double x = player.getX() + fx * f + rx * s;
                    double z = player.getZ() + fz * f + rz * s;
                    double y = player.getY() + dy;
                    if (!level.getWorldBorder().isWithinBounds(BlockPos.containing(x, y, z))) continue;
                    if (y < level.getMinBuildHeight() + 1 || y + 2.0 >= level.getMaxBuildHeight()) continue;
                    taxi.moveTo(x, y, z, yaw, 0.0f);
                    if (level.noCollision(taxi)) return true;
                }
            }
        }
        taxi.moveTo(player.getX(), player.getY() + 0.5, player.getZ(), yaw, 0.0f);
        return true;
    }

    static int cancel(ServerPlayer player) {
        MomoTaxiEntity taxi = ACTIVE.get(player.getUUID());
        if (taxi == null || taxi.isRemoved() || !taxi.isDriving() || !taxi.belongsTo(player)) {
            ChatService.taxiReply(player, "Активной поездки Момо такси нет.");
            return 0;
        }
        taxi.cancelRide(player);
        PhoneNetwork.sync(player);
        return 1;
    }

    /** Pick the requested height (or nearest non-lava column) without requiring a safe/solid floor. */
    static BlockPos findNonLavaLanding(ServerLevel level, int centerX, int centerZ, int radius) {
        for (int ring = 0; ring <= radius; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    int x = centerX + dx;
                    int z = centerZ + dz;
                    BlockPos borderProbe = new BlockPos(x, level.getMinBuildHeight(), z);
                    if (!level.getWorldBorder().isWithinBounds(borderProbe)) continue;
                    level.getChunk(x >> 4, z >> 4);
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                    if (y <= level.getMinBuildHeight()) y = level.getMinBuildHeight() + 1;
                    if (y + 1 >= level.getMaxBuildHeight()) continue;
                    BlockPos feet = new BlockPos(x, y, z);
                    if (isLava(level, feet.below()) || isLava(level, feet) || isLava(level, feet.above())) continue;
                    return feet;
                }
            }
        }
        return null;
    }

    private static boolean isLava(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(Blocks.LAVA) || level.getBlockState(pos).is(Blocks.LAVA_CAULDRON);
    }

    static BlockPos findSafeSurface(ServerLevel level, int centerX, int centerZ, int radius) {
        for (int ring = 0; ring <= radius; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    int x = centerX + dx;
                    int z = centerZ + dz;
                    BlockPos probe = new BlockPos(x, level.getMinBuildHeight(), z);
                    if (!level.getWorldBorder().isWithinBounds(probe)) continue;
                    // The taxi loads only its start, destination, and next waypoint neighborhoods;
                    // this avoids getting stuck because an endpoint chunk was not already loaded.
                    level.getChunk(x >> 4, z >> 4);
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                    if (y <= level.getMinBuildHeight() || y + 2 >= level.getMaxBuildHeight()) continue;
                    BlockPos feet = new BlockPos(x, y, z);
                    if (!level.getBlockState(feet.below()).blocksMotion() ||
                        !level.getFluidState(feet.below()).isEmpty() ||
                        !level.isEmptyBlock(feet) || !level.isEmptyBlock(feet.above()) ||
                        !level.isEmptyBlock(feet.above(2)) || !level.getFluidState(feet).isEmpty() ||
                        !level.getFluidState(feet.above()).isEmpty()) continue;
                    return feet;
                }
            }
        }
        return null;
    }

    static void forget(MomoTaxiEntity taxi) {
        if (taxi == null) return;
        UUID owner = taxi.ownerUUID();
        if (owner != null) ACTIVE.remove(owner, taxi);
    }

    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            MomoTaxiEntity taxi = ACTIVE.get(player.getUUID());
            if (taxi != null && !taxi.isRemoved()) taxi.abandon();
        }
    }

    @SubscribeEvent public void stopping(ServerStoppingEvent event) {
        for (MomoTaxiEntity taxi : ACTIVE.values()) {
            if (!taxi.isRemoved()) taxi.discard();
        }
        ACTIVE.clear();
    }
}
