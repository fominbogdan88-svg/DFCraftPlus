package ru.dfcraft;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Set;
import java.util.UUID;

/**
 * Server-authoritative испытание в изолированном «Заброшенном мире» Ди ({@code dfcraft:abandoned_world}).
 * Карта берётся из {@link AbandonedMap} (JSON), здесь — только игровая логика: перенос, кафедры, возврат.
 */
public final class AbandonedWorld {
    static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION,
        ResourceLocation.fromNamespaceAndPath("dfcraft", "abandoned_world"));

    static boolean inside(Player player) { return player.level().dimension().equals(DIMENSION); }
    private static void say(ServerPlayer p, String text) { p.sendSystemMessage(Component.literal(text)); }
    private static int originX(UUID id) { return PlotAllocator.originX(id); }
    private static int originZ(UUID id) { return PlotAllocator.originZ(id); }
    private static BlockPos pos(ServerPlayer p, int x, int y, int z) {
        return new BlockPos(originX(p.getUUID()) + x, y, originZ(p.getUUID()) + z);
    }
    private static boolean near(ServerPlayer p, BlockPos b) { return p.distanceToSqr(b.getX() + .5, b.getY() + .5, b.getZ() + .5) < 16; }

    /** Версия постройки: при увеличении мир перестраивается при следующем входе игрока. */
    static final int BUILD_VERSION = 5;

    /** Кафедра {@code i} (0..2) на делянке игрока. */
    private static BlockPos lectern(ServerPlayer p, int i) {
        AbandonedMap.Point l = AbandonedMap.tryGet().lectern(i);
        return pos(p, l.x(), l.y(), l.z());
    }

    private static BlockPos spawnPos(ServerPlayer p, AbandonedMap map) {
        AbandonedMap.Point s = map.spawn();
        return pos(p, s.x(), s.y(), s.z());
    }

    private static boolean teleportToSpawn(ServerPlayer p, ServerLevel level) {
        AbandonedMap map = AbandonedMap.tryGet();
        if (map == null) return false;
        BlockPos spawn = spawnPos(p, map);
        return p.teleportTo(level, spawn.getX() + .5, spawn.getY(), spawn.getZ() + .5, Set.of(), map.spawnYaw(), 0.0F);
    }

    /** Строит карту на делянке игрока и выбирает ему три задания. {@code false} — карта не загрузилась. */
    private static boolean prepare(ServerLevel level, ServerPlayer player, CompoundTag s) {
        AbandonedMap map = AbandonedMap.tryGet();
        if (map == null) return false;
        map.build(level, originX(player.getUUID()), originZ(player.getUUID()));
        int[] pool = new int[RussianTrial.count()];
        for (int i = 0; i < pool.length; i++) pool[i] = i;
        for (int i = 0; i < 3; i++) {
            int j = i + player.getRandom().nextInt(pool.length - i);
            int tmp = pool[i]; pool[i] = pool[j]; pool[j] = tmp;
            s.putInt(DfKeys.GREY_QUESTION + i, pool[i]);
        }
        s.putInt(DfKeys.GREY_SOLVED, 0);
        s.putInt(DfKeys.GREY_SELECTED, -1);
        s.putInt(DfKeys.GREY_STAGE, 0);
        s.putInt(DfKeys.GREY_BUILD_VERSION, BUILD_VERSION);
        s.putInt(DfKeys.GREY_DI_TIMER, 0);
        return true;
    }

    /** Земля под спавном и все три кафедры на месте? Мир могли пересоздать, чанк — потерять. */
    private static boolean trialIntact(ServerLevel world, ServerPlayer p) {
        AbandonedMap map = AbandonedMap.tryGet();
        if (map == null) return false;
        if (!world.getBlockState(spawnPos(p, map).below()).blocksMotion()) return false;
        for (int i = 0; i < AbandonedMap.LECTERNS; i++) if (!world.getBlockState(lectern(p, i)).is(Blocks.LECTERN)) return false;
        return true;
    }

    private static void title(ServerPlayer player) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 20));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("dfcraft.grey.task_hint")));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("dfcraft.grey.title")));
    }
    private static boolean apparition(ServerPlayer p, int stage) {
        // Prefer a visible location at the intended distance; if the terrain blocks it,
        // search progressively closer safe ground, including behind the player.
        double[] distances = stage == 0 ? new double[]{24, 18, 12} :
            stage == 1 ? new double[]{14, 10, 8} : new double[]{6, 5};
        ServerLevel level = (ServerLevel)p.level();
        var look = p.getLookAngle();
        double forward = Math.atan2(look.z, look.x);
        for (int pass = 0; pass < distances.length; pass++) {
            for (int attempt = 0; attempt < 32; attempt++) {
                double arc = pass == 0 ? Math.PI / 2 : Math.PI * 2;
                double angle = forward + (p.getRandom().nextDouble() - 0.5) * arc;
                double radius = distances[pass] + p.getRandom().nextDouble() * (pass == 0 ? 6 : 3);
                int x = (int)Math.floor(p.getX() + Math.cos(angle) * radius);
                int z = (int)Math.floor(p.getZ() + Math.sin(angle) * radius);
                for (int dy = -8; dy <= 8; dy++) {
                    BlockPos spawn = new BlockPos(x, (int)Math.floor(p.getY()) + dy, z);
                    if (!level.hasChunkAt(spawn) || !level.getWorldBorder().isWithinBounds(spawn) ||
                        !level.isEmptyBlock(spawn) || !level.isEmptyBlock(spawn.above()) ||
                        !level.getBlockState(spawn.below()).blocksMotion()) continue;
                    DiEntity di = ModEntities.DI.get().create(level);
                    if (di == null) return false;
                    di.configure(p, stage);
                    float yaw = (float)(Math.atan2(p.getZ() - (z + .5), p.getX() - (x + .5)) * 180.0 / Math.PI) - 90;
                    di.moveTo(x + .5, spawn.getY(), z + .5, yaw, 0);
                    if (!level.noCollision(di) || (pass < distances.length - 1 && !p.hasLineOfSight(di))) continue;
                    di.setYHeadRot(yaw);
                    if (!level.addFreshEntity(di)) continue;
                    DiThunder.strike(level, p, x + .5, spawn.getY(), z + .5, stage >= 2);
                    p.playNotifySound(SoundEvents.ENDERMAN_STARE, SoundSource.AMBIENT,
                        stage == 0 ? 0.22f : stage == 1 ? 0.30f : 0.38f, stage == 0 ? 0.65f : 0.80f);
                    return true;
                }
            }
        }
        return false;
    }

    static void enter(ServerPlayer p, CompoundTag state) {
        PlotAllocator.note(p.getUUID());
        ServerLevel grey = p.getServer().getLevel(DIMENSION);
        if (grey == null) return;
        state.putString(DfKeys.RETURN_DIMENSION, p.level().dimension().location().toString());
        state.putDouble(DfKeys.RETURN_X, p.getX());
        state.putDouble(DfKeys.RETURN_Y, p.getY());
        state.putDouble(DfKeys.RETURN_Z, p.getZ());
        state.putFloat(DfKeys.RETURN_YAW, p.getYRot());
        state.putFloat(DfKeys.RETURN_PITCH, p.getXRot());
        state.putBoolean(DfKeys.GREY_ACTIVE, true);
        state.putInt(DfKeys.DI_COUNTDOWN, 0);
        state.putInt(DfKeys.DI_PROTECTION, 0);
        if (!prepare(grey, p, state)) {
            state.putBoolean(DfKeys.GREY_ACTIVE, false);
            say(p, "Заброшенный мир сейчас недоступен: не загрузилась карта (см. лог сервера).");
            return;
        }
        state.putString(DfKeys.SESSION, "");
        state.putInt(DfKeys.SESSION_TIMER, 0);
        state.remove(DfKeys.SESSIONS);
        state.putBoolean(DfKeys.SPOTIFY_ACTIVE, false);
        state.putBoolean(DfKeys.SPOTIFY_PAUSED, false);
        state.putInt(DfKeys.SPOTIFY_LEASE, 0);
        state.putInt(DfKeys.LIPSTICK_LEASE, 0);
        boolean moved = teleportToSpawn(p, grey);
        if (!moved) state.putBoolean(DfKeys.GREY_ACTIVE, false);
        else {
            state.putBoolean(DfKeys.ADDICTION_BAR_UNLOCKED, true);
            title(p);
            say(p, "Решите задания — или ударьте Ди, чтобы немедленно вернуться. Удар навсегда лишит мир красок и музыки; привычные приложения больше не принесут дофамин.");
        }
    }
    private static boolean relocate(ServerPlayer p, CompoundTag s) {
        ResourceLocation id = ResourceLocation.tryParse(s.getString(DfKeys.RETURN_DIMENSION));
        ServerLevel target = id == null ? null : p.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, id));
        BlockPos safe = target == null ? null : SafeReturn.find(target,
            s.getDouble(DfKeys.RETURN_X), s.getDouble(DfKeys.RETURN_Y), s.getDouble(DfKeys.RETURN_Z), 6);
        if (safe == null) {
            target = p.getServer().overworld();
            BlockPos spawn = target.getSharedSpawnPos();
            safe = SafeReturn.find(target, spawn.getX() + .5, spawn.getY() + 1, spawn.getZ() + .5, 16);
        }
        if (target == null || safe == null || !p.teleportTo(target,
                safe.getX() + .5, safe.getY(), safe.getZ() + .5, Set.of(),
                s.getFloat(DfKeys.RETURN_YAW), s.getFloat(DfKeys.RETURN_PITCH))) {
            say(p, "Не удалось найти безопасное место для возвращения. Попробуйте ещё раз.");
            return false;
        }
        return true;
    }
    /**
     * Аварийный выход из Заброшенного мира.
     *
     * <p>Вызывается страховкой {@link DimRescue}, когда игрок падает в пустоту ниже площадки — и во время
     * испытания, и в городе заброшенных земель. Возвращает игрока в сохранённую точку возврата (или на
     * мировой спавн) и снимает флаги испытания, чтобы тик снова не затянул его в пустоту.
     */
    static boolean rescue(ServerPlayer p) {
        CompoundTag s = DFcraft.state(p);
        if (!inside(p)) return false;
        if (!relocate(p, s)) return false;
        if (s.getBoolean(DfKeys.GREY_ACTIVE)) DopaminePit.markUnfinishedExit(s);
        s.putBoolean(DfKeys.GREY_ACTIVE, false);
        s.putInt(DfKeys.GREY_SIT, 0);
        s.putInt(DfKeys.GREY_SELECTED, -1);
        PhoneNetwork.closeTrial(p);
        if (s.getInt(DfKeys.GREY_SOLVED) != 7) PhoneNetwork.startDiAftermath(p, 200);
        say(p, "Заброшенный мир отпустил вас: вы вернулись в обычный мир.");
        return true;
    }

    /**
     * Неудачная попытка выйти из мира Ди (задания не решены).
     *
     * <p>Звучит тот же замедленный затухающий трек, что и при ударе Ди: любой выход без решения
     * заданий теперь заканчивается одинаково — музыка тянется и гаснет.
     */
    private static void refuseExit(ServerPlayer p) {
        say(p, "Ди не отпускает: решите все три задания на кафедрах — или ударьте Ди и останьтесь без красок навсегда.");
        p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.AMBIENT, .5f, .6f);
        PhoneNetwork.startDiAftermath(p, 200);
    }

    private static void exit(ServerPlayer p, CompoundTag s) {
        if (!p.level().dimension().equals(DIMENSION) || !s.getBoolean(DfKeys.GREY_ACTIVE) || s.getInt(DfKeys.GREY_SOLVED) != 7) return;
        if (!relocate(p, s)) return;
        s.putInt(DfKeys.PHONE_GROW_STAGE, 0);
        s.putInt(DfKeys.PHONE_GROW_TIMER, 0);
        s.putInt(DfKeys.DOPAMINE, 60);
        s.putInt(DfKeys.SUGAR_RECOVERY, 0);
        s.putInt(DfKeys.DI_PROTECTION, 300);
        s.putBoolean(DfKeys.GREY_ACTIVE, false);
        DFcraft.grantFreedom(p);
        p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.AMBIENT, .4f, 1.0f);
        say(p, "Вы вернулись. Ди больше не удерживает вас.");
        ChatService.storyOctopus(p, "Мы заметили, что ты больше не нуждаешься в наших услугах. Будем скучать.");
    }

    static boolean strikeDi(ServerPlayer p) {
        CompoundTag s = DFcraft.state(p);
        if (!inside(p) || !s.getBoolean(DfKeys.GREY_ACTIVE) || !relocate(p, s)) return false;
        s.putBoolean(DfKeys.GREY_ACTIVE, false);
        s.putBoolean(DfKeys.DI_BARGAIN, true);
        p.playNotifySound(SoundEvents.ENDERMAN_TELEPORT, SoundSource.AMBIENT, .5f, .7f);
        s.putInt(DfKeys.OCTOPUS_MESSAGE_TIMER, 10);
        s.putInt(DfKeys.DOPAMINE, 60);
        s.putInt(DfKeys.DOPAMINE_DRAIN_SECONDS, 0);
        s.putInt(DfKeys.DI_COUNTDOWN, 0);
        s.putString(DfKeys.SESSION, "");
        s.remove(DfKeys.SESSIONS);
        s.putBoolean(DfKeys.SPOTIFY_ACTIVE, false);
        s.putBoolean(DfKeys.SPOTIFY_PAUSED, false);
        s.putInt(DfKeys.SPOTIFY_LEASE, 0);
        s.putInt(DfKeys.LIPSTICK_LEASE, 0);
        DFcraft.stopTikTokFeed(s);
        DFcraft.stopYouTubePlayback(s);
        closeTrialForBargain(p);
        PhoneNetwork.sync(p);
        PhoneNetwork.startDiAftermath(p, 200);
        p.sendSystemMessage(Component.translatable("dfcraft.pit.entered"));
        say(p, "Вы ударили Ди и вернулись. Мир навсегда серый и без музыки; дофамин дают товары и заряд OCTOPUS, а также сообщения в группе «Дабл Воперр».");
        ChatService.storyOctopus(p, "Мы видели, что произошло. Теперь вокруг всё кажется пустым? Не переживай. У нас есть то, что тебе нужно.");
        return true;
    }

    private static void closeTrialForBargain(ServerPlayer p) { PhoneNetwork.closeTrial(p); }

    static int emergencyEscape(ServerPlayer p) {
        CompoundTag s = DFcraft.state(p);
        if (!s.getBoolean(DfKeys.GREY_ACTIVE)) return 0;
        if (!relocate(p, s)) return 0;
        int solved = s.getInt(DfKeys.GREY_SOLVED);
        s.putBoolean(DfKeys.GREY_ACTIVE, false);
        s.putInt(DfKeys.GREY_SIT, 0);
        s.putInt(DfKeys.DI_PROTECTION, 300);
        if (solved != 7) PhoneNetwork.startDiAftermath(p, 200);
        say(p, "Администратор вернул вас из Заброшенного мира. Зависимость не изменена.");
        return 1;
    }

    static int answer(ServerPlayer p, String choice) {
        CompoundTag s = DFcraft.state(p);
        int selected = s.getInt(DfKeys.GREY_SELECTED);
        if (!p.level().dimension().equals(DIMENSION) || !s.getBoolean(DfKeys.GREY_ACTIVE) ||
            selected < 0 || selected >= 3 || (s.getInt(DfKeys.GREY_SOLVED) & (1 << selected)) != 0 ||
            !near(p, lectern(p, selected))) {
            PhoneNetwork.closeTrial(p); return 0;
        }
        int question = s.getInt(DfKeys.GREY_QUESTION + selected);
        if (!RussianTrial.correct(question, choice)) {
            PhoneNetwork.openTrial(p, RussianTrial.options(question), "Ответ неверный. Попробуйте ещё раз.");
            return 0;
        }
        int solved = s.getInt(DfKeys.GREY_SOLVED) | (1 << selected);
        s.putInt(DfKeys.GREY_SOLVED, solved);
        s.putInt(DfKeys.GREY_SELECTED, -1);
        PhoneNetwork.closeTrial(p);
        say(p, "Решено заданий: " + Integer.bitCount(solved) + "/3.");
        if (solved == 7) {
            say(p, "Ди отпускает вас.");
            exit(p, s);
        }
        return 1;
    }

    @SubscribeEvent public void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("di_return")
            .then(Commands.argument("confirm", StringArgumentType.word()).executes(c -> {
                ServerPlayer p = c.getSource().getPlayerOrException();
                if (!StringArgumentType.getString(c, "confirm").equals("yes")) return 0;
                CompoundTag s = DFcraft.state(p);
                if (inside(p) && s.getBoolean(DfKeys.GREY_ACTIVE) && s.getInt(DfKeys.GREY_SOLVED) != 7) {
                    refuseExit(p);
                    return 1;
                }
                exit(p, s);
                return 1;
            })));
        event.getDispatcher().register(Commands.literal("di_invite")
            .then(Commands.argument("choice", StringArgumentType.word()).executes(c -> {
                ServerPlayer p = c.getSource().getPlayerOrException();
                String choice = StringArgumentType.getString(c, "choice");
                if (choice.equals("accept")) return DiInvite.respond(p, true);
                if (choice.equals("decline")) return DiInvite.respond(p, false);
                return 0;
            })));
        event.getDispatcher().register(Commands.literal("di_answer")
            .then(Commands.argument("choice", StringArgumentType.word()).executes(c ->
                answer(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "choice")))));
    }

    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent.Post event) {
        if (!(event.player instanceof ServerPlayer p)) return;
        CompoundTag s = DFcraft.state(p);
        if (NazarArena.inside(p)) return;
        if (s.getBoolean(DfKeys.GREY_ACTIVE) && !p.level().dimension().equals(DIMENSION)) {
            ServerLevel grey = p.getServer().getLevel(DIMENSION);
            if (grey != null) {
                // Мёртвого игрока не переносим: иначе сразу после смерти он «оживает» в Заброшенном мире.
                if (!p.isAlive()) return;
                // Вернувшегося игрока не бросаем на голый пятачок: если площадка или кафедры пропали
                // (пересозданный мир, потерянный чанк), испытание строится заново.
                if (s.getInt(DfKeys.GREY_BUILD_VERSION) < BUILD_VERSION || !trialIntact(grey, p)) {
                    if (!prepare(grey, p, s)) { s.putBoolean(DfKeys.GREY_ACTIVE, false); return; }
                }
                if (teleportToSpawn(p, grey)) title(p);
            }
            return;
        }
        if (!inside(p)) {
            if (p.tickCount % 20 != 0) return;
            int protection = s.getInt(DfKeys.DI_PROTECTION);
            if (protection > 0) s.putInt(DfKeys.DI_PROTECTION, protection - 1);
            // Лечение (зависимость 0) снимает серый фильтр; телефон возвращает зависимость.
            DiRelapse.tick(p, s);
            // Повторное падение дофамина: Ди зовёт с собой кнопками в чате; отказ — навсегда.
            if (DiInvite.tick(p, s)) return;
            // Hitting Di is an irreversible ending; never start another transfer for this player.
            if (s.getBoolean(DfKeys.FREEDOM) || s.getBoolean(DfKeys.DI_BARGAIN)) {
                s.putInt(DfKeys.DI_GLIMPSE, 0); s.putInt(DfKeys.DI_COUNTDOWN, 0); return;
            }
            int dopamine = s.getInt(DfKeys.DOPAMINE);
            if (dopamine <= 15) {
                int glimpse = s.getInt(DfKeys.DI_GLIMPSE);
                if (glimpse <= 0) {
                    int stage = Math.clamp(s.getInt(DfKeys.DI_APPROACH_STAGE), 0, 2);
                    boolean seen = apparition(p, stage);
                    if (seen) {
                        s.putInt(DfKeys.DI_APPROACH_STAGE, Math.min(2, stage + 1));
                        if (!s.getBoolean(DfKeys.STORY_DI_SEEN)) {
                            s.putBoolean(DfKeys.STORY_DI_SEEN, true);
                            say(p, "Кажется, кто-то наблюдает за вами издалека...");
                        }
                    }
                    // Retry promptly if terrain or unloaded chunks prevented a sighting.
                    s.putInt(DfKeys.DI_GLIMPSE, seen ? 4 : 1);
                } else {
                    if (glimpse == 1) p.playNotifySound(SoundEvents.WARDEN_STEP, SoundSource.AMBIENT, .18f, 1.3f);
                    s.putInt(DfKeys.DI_GLIMPSE, glimpse - 1);
                }
            } else {
                s.putInt(DfKeys.DI_GLIMPSE, 0);
                s.putInt(DfKeys.DI_APPROACH_STAGE, 0);
            }
            if (dopamine > 0 || protection > 0 || s.getBoolean(DfKeys.GREY_ACTIVE)) {
                s.putInt(DfKeys.DI_COUNTDOWN, 0);
                return;
            }
            int countdown = s.getInt(DfKeys.DI_COUNTDOWN);
            if (countdown <= 0) {
                // Allow time for the distant and closer sightings when zero is reached suddenly;
                // do not wait forever if the surroundings cannot fit an entity.
                s.putInt(DfKeys.DI_COUNTDOWN, s.getInt(DfKeys.DI_APPROACH_STAGE) < 2 ? 12 : 3);
                return;
            }
            if (countdown > 1) s.putInt(DfKeys.DI_COUNTDOWN, countdown - 1);
            else { s.putInt(DfKeys.DI_COUNTDOWN, 0); enter(p, s); }
            return;
        }
        if (!s.getBoolean(DfKeys.GREY_ACTIVE)) return;
        DFcraft.applyGreySlowness(p);
        if (p.getY() < 60) {
            teleportToSpawn(p, (ServerLevel) p.level());
        }
        if (p.tickCount % 20 == 0) {
            int timer = s.getInt(DfKeys.GREY_DI_TIMER);
            if (timer <= 0) {
                boolean seen = apparition(p, 1);
                s.putInt(DfKeys.GREY_DI_TIMER, seen ? 10 : 2);
            } else s.putInt(DfKeys.GREY_DI_TIMER, timer - 1);
        }
        greyAtmosphere((ServerLevel) p.level(), p, s);
    }

    /**
     * Атмосфера измерения Ди (G11): пепел вокруг игрока и раз в 40–90 секунд — далёкая вспышка молнии.
     * Вспышка без грома: сам {@code LightningBolt} играет гром даже с {@code setVisualOnly}, поэтому
     * вместо сущности шлём частицы FLASH/ELECTRIC_SPARK в 20–40 блоках от игрока.
     */
    private static void greyAtmosphere(ServerLevel level, ServerPlayer p, CompoundTag s) {
        if (p.tickCount % 4 == 0) {
            double dx = (level.random.nextDouble() - 0.5) * 10.0;
            double dz = (level.random.nextDouble() - 0.5) * 10.0;
            level.sendParticles(ParticleTypes.ASH, p.getX() + dx, p.getY() + 2.5, p.getZ() + dz,
                6, 1.4, 0.5, 1.4, 0.0);
        }
        int flash = s.getInt(DfKeys.GREY_FLASH_TIMER);
        if (flash <= 0) {
            // 800–1800 тиков = 40–90 секунд.
            s.putInt(DfKeys.GREY_FLASH_TIMER, 800 + level.random.nextInt(1001));
            return;
        }
        if (flash > 1) {
            s.putInt(DfKeys.GREY_FLASH_TIMER, flash - 1);
            return;
        }
        s.putInt(DfKeys.GREY_FLASH_TIMER, 0);
        distantFlash(level, p);
    }

    private static void distantFlash(ServerLevel level, ServerPlayer p) {
        double angle = level.random.nextDouble() * Math.PI * 2.0;
        double distance = 20.0 + level.random.nextDouble() * 20.0;
        int x = (int) Math.round(p.getX() + Math.cos(angle) * distance);
        int z = (int) Math.round(p.getZ() + Math.sin(angle) * distance);
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        double cx = x + 0.5, cz = z + 0.5;
        level.sendParticles(ParticleTypes.FLASH, cx, y + 2.0, cz, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, cx, y + 1.0, cz, 12, 0.4, 1.2, 0.4, 0.1);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, cx, y + 0.5, cz, 8, 0.5, 0.3, 0.5, 0.02);
    }

    @SubscribeEvent public void use(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getHand() != InteractionHand.MAIN_HAND) return;
        CompoundTag s = DFcraft.state(p);
        // Правила «блоки не трогаем» действуют только внутри испытания: в заброшенном мире теперь ещё и
        // город заброшенных земель, где сундуки, таблички и алтарь должны работать как в обычном мире.
        if (!inside(p) || !s.getBoolean(DfKeys.GREY_ACTIVE)) return;
        // Deny only the block. Cancelling the whole event also blocked the held item, so the phone
        // could not be opened while looking at a block, and the client predicted the vanilla click.
        event.setUseBlock(Event.Result.DENY);
        event.setUseItem(Event.Result.ALLOW);
        if (!p.level().dimension().equals(DIMENSION)) return;
        for (int i = 0; i < AbandonedMap.LECTERNS; i++) {
            BlockPos lectern = lectern(p, i);
            if (!event.getPos().equals(lectern) || !near(p, lectern)) continue;
            if (s.getInt(DfKeys.GREY_SOLVED) == 7) { exit(p, s); return; }
            if ((s.getInt(DfKeys.GREY_SOLVED) & (1 << i)) != 0) {
                say(p, "Это задание уже решено. Найдите оставшиеся кафедры.");
                return;
            }
            s.putInt(DfKeys.GREY_SELECTED, i);
            PhoneNetwork.openTrial(p, RussianTrial.options(s.getInt(DfKeys.GREY_QUESTION + i)), "");
            return;
        }
    }

    @SubscribeEvent public void preventBreak(BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p && inside(p) && DFcraft.state(p).getBoolean(DfKeys.GREY_ACTIVE))
            e.setCanceled(true);
    }
    @SubscribeEvent public void preventPlace(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && inside(p) && DFcraft.state(p).getBoolean(DfKeys.GREY_ACTIVE))
            e.setCanceled(true);
    }
    /**
     * Респавн после смерти не должен оживлять игрока в Заброшенном мире по устаревшему флагу.
     *
     * <p>Смерть внутри Заброшенного мира отменяется в {@link #preventDeath}, поэтому флаг, который остался
     * после смерти в обычном мире, — это «висящее» испытание. Снимаем его, а не переносим игрока.
     */
    @SubscribeEvent public void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        CompoundTag s = DFcraft.state(p);
        if (!s.getBoolean(DfKeys.GREY_ACTIVE) || inside(p)) return;
        s.putBoolean(DfKeys.GREY_ACTIVE, false);
        s.putInt(DfKeys.GREY_SIT, 0);
        s.putInt(DfKeys.GREY_SELECTED, -1);
        PhoneNetwork.closeTrial(p);
        PhoneNetwork.startDiAftermath(p, 200);
        say(p, "Заброшенный мир отпустил вас после смерти. Испытание можно начать заново.");
    }

    @SubscribeEvent public void preventDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !inside(p) || !DFcraft.state(p).getBoolean(DfKeys.GREY_ACTIVE)) return;
        e.setCanceled(true);
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        teleportToSpawn(p, (ServerLevel) p.level());
    }
}
