package ru.dfcraft;

import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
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

/** Separate opt-in arena. Trial rooms and player data never share global counters. */
public final class NazarArena {
    static final int REQUIRED_ADDICTION = 90;
    private static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION,
        ResourceLocation.fromNamespaceAndPath("dfcraft", "nazar_arena"));
    static boolean inside(Player p) { return p.level().dimension().equals(DIMENSION); }
    private static int ox(UUID id) { return PlotAllocator.originX(id); }
    private static int oz(UUID id) { return PlotAllocator.originZ(id); }
    private static BlockPos pos(UUID host, int x, int y, int z) { return NazarDachaBuilder.pos(host, x, y, z); }
    private static void say(ServerPlayer p, String s) { p.sendSystemMessage(Component.literal(s)); }
    private static boolean near(ServerPlayer p, BlockPos b) {
        return p.distanceToSqr(b.getX()+.5, b.getY()+.5, b.getZ()+.5) < 25;
    }
    private static NazarEntity boss(ServerLevel level, CompoundTag s) {
        if (!s.hasUUID(DfKeys.NAZAR_BOSS)) return null;
        Entity e = level.getEntity(s.getUUID(DfKeys.NAZAR_BOSS));
        return e instanceof NazarEntity n && n.isAlive() ? n : null;
    }
    static void offer(ServerPlayer p) {
        CompoundTag s = DFcraft.state(p);
        if (AbandonedWorld.inside(p) || inside(p) || s.getBoolean(DfKeys.NAZAR_ACTIVE)) { say(p, "Встреча сейчас недоступна."); return; }
        if (s.getInt(DfKeys.ADDICTION) < REQUIRED_ADDICTION) { say(p, "◼ OCTOPUS: пока у нас нет для вас особого предложения."); return; }
        if (!s.getBoolean(DfKeys.NAZAR_AUTO_ENCOUNTERED)) {
            say(p, "◼ OCTOPUS: первая встреча состоится автоматически после минуты в обычном мире.");
            return;
        }
        p.sendSystemMessage(Component.translatable("dfcraft.octopus.meeting_offer").append(Component.translatable("dfcraft.nazar.start")
            .withStyle(style -> style.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/batyok start")))));
    }
    private static void build(ServerLevel level, UUID host) {
        PlotAllocator.note(host);
        NazarDachaBuilder.build(level, host);
    }
    private static boolean rememberAndMove(ServerPlayer p, ServerLevel arena, UUID host, UUID bossId) {
        return rememberAndMove(p, arena, host, bossId, false);
    }
    private static boolean rememberAndMove(ServerPlayer p, ServerLevel arena, UUID host, UUID bossId, boolean quiet) {
        CompoundTag s = DFcraft.state(p);
        s.putString(DfKeys.NAZAR_RETURN_DIM, p.level().dimension().location().toString());
        s.putDouble(DfKeys.NAZAR_RETURN_X, p.getX()); s.putDouble(DfKeys.NAZAR_RETURN_Y, p.getY()); s.putDouble(DfKeys.NAZAR_RETURN_Z, p.getZ());
        s.putFloat(DfKeys.NAZAR_RETURN_YAW, p.getYRot()); s.putFloat(DfKeys.NAZAR_RETURN_PITCH, p.getXRot());
        s.putUUID(DfKeys.NAZAR_HOST, host); s.putUUID(DfKeys.NAZAR_BOSS, bossId); s.putBoolean(DfKeys.NAZAR_ACTIVE, true);
        s.putBoolean(DfKeys.NAZAR_WON, false); s.putBoolean(DfKeys.NAZAR_BADGE_GRANTED, false);
        BlockPos entrance = pos(host, NazarDachaBuilder.PLAYER_SPAWN[0], NazarDachaBuilder.PLAYER_SPAWN[1], NazarDachaBuilder.PLAYER_SPAWN[2]);
        if (!p.teleportTo(arena, entrance.getX()+.5, entrance.getY(), entrance.getZ()+.5, Set.of(), 180f, 0f)) {
            s.putBoolean(DfKeys.NAZAR_ACTIVE, false);
            return false;
        }
        if (!quiet) {
            p.playNotifySound(SoundEvents.ENDERMAN_STARE, SoundSource.AMBIENT, .45f, .7f);
            say(p, "Вы на Даче Батёка! На участке: жёлтый дом, синяя баня, оранжевый сарай, красная мангальная с верандой и зелёный бассейн.");
            say(p, "Батёк: Накосячил с заданиями Момо? Теперь поговорим по-мужски на даче!");
            say(p, "Во 2-й фазе отключите 3 реле (жёлтый дом, синяя баня, оранжевый сарай), в 3-й — ядро на белой площади в центре двора.");
        }
        return true;
    }
    /** True while a real player is still inside a fight hosted by {@code host}. */
    static boolean hostBusy(MinecraftServer server, UUID host) {
        // Snapshot: the list is a live view of the player list.
        for (ServerPlayer other : new java.util.ArrayList<>(server.getPlayerList().getPlayers())) {
            CompoundTag s = DFcraft.state(other);
            if (s.getBoolean(DfKeys.NAZAR_ACTIVE) && s.hasUUID(DfKeys.NAZAR_HOST) && s.getUUID(DfKeys.NAZAR_HOST).equals(host)) {
                return true;
            }
        }
        return false;
    }

    /** «Зависшие» боссы: сущности остались, а боя за этим участком нет — убираем их. */
    private static void clearStaleBosses(ServerLevel arena, UUID host, AABB bounds) {
        java.util.List<NazarEntity> leftovers = arena.getEntitiesOfClass(NazarEntity.class, bounds);
        if (leftovers.isEmpty() || hostBusy(arena.getServer(), host)) return;
        for (NazarEntity leftover : leftovers) leftover.discard();
    }

    static int start(ServerPlayer p) { return start(p, false, false, false); }
    static int startFromMamo(ServerPlayer p) { return start(p, true, true, false); }
    static int startForTesting(ServerPlayer p) { return start(p, false, false, true); }

    private static int start(ServerPlayer p, boolean automatic, boolean forcedByMamo) {
        return start(p, automatic, forcedByMamo, false);
    }

    private static int start(ServerPlayer p, boolean automatic, boolean forcedByMamo, boolean testing) {
        CompoundTag s = DFcraft.state(p);
        if (!testing && !forcedByMamo && s.getInt(DfKeys.ADDICTION) < REQUIRED_ADDICTION) {
            if (!automatic) say(p, "Для встречи нужна зависимость не ниже " + REQUIRED_ADDICTION + "%.");
            return 0;
        }
        if (!testing && !forcedByMamo && !automatic && !s.getBoolean(DfKeys.NAZAR_AUTO_ENCOUNTERED)) {
            say(p, "Первая встреча начнётся автоматически после минуты в обычном мире.");
            return 0;
        }
        // Креатив не пускает в бой, но принудительный вызов от Мамо и тестовая арена обязаны работать
        // и в креативе — иначе босс «не приходит» именно у того, кто строит и проверяет.
        boolean creativeBlocks = p.isCreative() && !testing && !forcedByMamo;
        if (!p.isAlive() || creativeBlocks || p.isSpectator() || AbandonedWorld.inside(p) || inside(p) || s.getBoolean(DfKeys.NAZAR_ACTIVE)) {
            if (!automatic) say(p, "Встреча сейчас недоступна.");
            return 0;
        }
        ServerLevel arena = p.getServer().getLevel(DIMENSION);
        if (arena == null) { if (!automatic) say(p, "Офис сейчас недоступен."); return 0; }
        UUID host = p.getUUID();
        BlockPos middle = pos(host, 24, 65, 24);
        AABB bounds = new AABB(middle).inflate(48);
        // Зависшие боссы прошлых попыток не должны блокировать встречу навсегда.
        clearStaleBosses(arena, host, bounds);
        // Do not overwrite an ongoing fight belonging to this host.
        if (!arena.getEntitiesOfClass(NazarEntity.class,bounds).isEmpty()) {
            if (!automatic) say(p, "Встреча уже идёт.");
            return 0;
        }
        build(arena,host);
        NazarEntity n = ModEntities.NAZAR.get().create(arena);
        if (n == null) { if (!automatic) say(p, "Не удалось подготовить встречу."); return 0; }
        BlockPos bossSpawn = pos(host, NazarDachaBuilder.BOSS_SPAWN[0], NazarDachaBuilder.BOSS_SPAWN[1], NazarDachaBuilder.BOSS_SPAWN[2]);
        n.getPersistentData().putInt(DfKeys.NAZAR_ORIGIN_X, ox(host));
        n.getPersistentData().putInt(DfKeys.NAZAR_ORIGIN_Z, oz(host));
        n.moveTo(bossSpawn.getX()+.5, bossSpawn.getY(), bossSpawn.getZ()+.5, 0, 0);
        if (!arena.addFreshEntity(n)) { n.discard(); return 0; }
        if (!rememberAndMove(p,arena,host,n.getUUID(),automatic)) { n.discard(); if (!automatic) say(p, "Не удалось телепортироваться в офис."); return 0; }
        s.putBoolean(DfKeys.NAZAR_AUTO_ENCOUNTERED, true);
        s.putInt(DfKeys.NAZAR_AUTO_SECONDS, 0);
        if (forcedByMamo) s.putBoolean(DfKeys.NAZAR_FROM_MAMO, true);
        PhoneNetwork.sync(p);
        if (!automatic) {
            for (ServerPlayer other : p.getServer().getPlayerList().getPlayers()) {
                if (other == p) continue;
                other.sendSystemMessage(Component.translatable("dfcraft.auto.s_uchastvuet_v_boyu_s_batekom_pr", p.getGameProfile().getName(), p.getGameProfile().getName()));
                PhoneNetwork.sync(other);
            }
        }
        return 1;
    }
    static int join(ServerPlayer p, ServerPlayer host) {
        if (p == host || !p.isAlive() || p.isCreative() || p.isSpectator() || AbandonedWorld.inside(p) ||
            inside(p) || DFcraft.state(p).getBoolean(DfKeys.NAZAR_ACTIVE)) {
            say(p, "Нельзя присоединиться к этой встрече сейчас."); return 0;
        }
        CompoundTag h = DFcraft.state(host);
        ServerLevel arena = p.getServer().getLevel(DIMENSION);
        if (arena == null || !h.getBoolean(DfKeys.NAZAR_ACTIVE) || !inside(host) || !h.hasUUID(DfKeys.NAZAR_HOST)) {
            say(p, "У этого игрока нет активной встречи с Батёком."); return 0;
        }
        NazarEntity n = boss(arena,h);
        if (n == null) { say(p, "Встреча уже завершилась."); return 0; }
        if (!rememberAndMove(p,arena,h.getUUID(DfKeys.NAZAR_HOST),n.getUUID())) return 0;
        CompoundTag state = DFcraft.state(p);
        state.putBoolean(DfKeys.NAZAR_AUTO_ENCOUNTERED, true);
        state.putInt(DfKeys.NAZAR_AUTO_SECONDS, 0);
        PhoneNetwork.sync(p);
        return 1;
    }
    /** Перенос игрока назад из арены: сохранённая точка возврата, иначе мировой спавн обычного мира. */
    private static boolean relocateOut(ServerPlayer p, CompoundTag s) {
        ResourceLocation dim = ResourceLocation.tryParse(s.getString(DfKeys.NAZAR_RETURN_DIM));
        ServerLevel target = dim == null ? null : p.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,dim));
        BlockPos safe = target == null ? null : SafeReturn.find(target,
            s.getDouble(DfKeys.NAZAR_RETURN_X), s.getDouble(DfKeys.NAZAR_RETURN_Y), s.getDouble(DfKeys.NAZAR_RETURN_Z), 6);
        if (safe == null) {
            target = p.getServer().overworld();
            BlockPos spawn = target.getSharedSpawnPos();
            safe = SafeReturn.find(target, spawn.getX() + .5, spawn.getY() + 1, spawn.getZ() + .5, 16);
        }
        return target != null && safe != null && p.teleportTo(target, safe.getX() + .5, safe.getY(), safe.getZ() + .5,
            Set.of(), s.getFloat(DfKeys.NAZAR_RETURN_YAW), s.getFloat(DfKeys.NAZAR_RETURN_PITCH));
    }

    private static boolean goBack(ServerPlayer p, boolean victory) {
        CompoundTag s = DFcraft.state(p);
        if (!s.getBoolean(DfKeys.NAZAR_ACTIVE)) return false;
        if (!relocateOut(p, s)) return false;
        s.putBoolean(DfKeys.NAZAR_ACTIVE,false);
        cleanupEncounter(p, s);
        if (victory && s.hasUUID(DfKeys.NAZAR_BOSS) &&
            (!s.hasUUID(DfKeys.NAZAR_XP_REWARDED_BOSS) || !s.getUUID(DfKeys.NAZAR_XP_REWARDED_BOSS).equals(s.getUUID(DfKeys.NAZAR_BOSS)))) {
            s.putUUID(DfKeys.NAZAR_XP_REWARDED_BOSS, s.getUUID(DfKeys.NAZAR_BOSS));
            if (p.level() instanceof ServerLevel returnLevel)
                net.minecraft.world.entity.ExperienceOrb.award(returnLevel, p.position(), 500);
            var diamonds = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 8);
            var gapples = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE, 2);
            var drink = new net.minecraft.world.item.ItemStack(DFcraft.ENERGY_DRINK.get(), 1);
            var crate = new net.minecraft.world.item.ItemStack(DFcraft.HYPE_CRATE.get(), 1);
            var vodka = new net.minecraft.world.item.ItemStack(DFcraft.VODKA_HUSKY.get(), 1);
            var powerbank = new net.minecraft.world.item.ItemStack(DFcraft.POWERBANK.get(), 1);
            for (var drop : new net.minecraft.world.item.ItemStack[]{diamonds, gapples, drink, crate, vodka, powerbank}) {
                if (!p.getInventory().add(drop)) p.drop(drop, false);
            }
            YouthSystems.addHypeCoins(p, 300);
            DFcraft.grantAdvancement(p, "batyok_defeated");
            say(p, "Награда за победу на Даче Батёка: Водка «Хаски», Пауэрбанк, 8 алмазов, 2 ЗЯ, 500 опыта и +300 HC!");
        }
        if (victory && s.getBoolean(DfKeys.NAZAR_FROM_MAMO)) {
            s.putBoolean(DfKeys.NAZAR_FROM_MAMO, false);
            s.putBoolean(DfKeys.MAMO_ARC_COMPLETE, true);
            say(p, "История Мамо завершена. Больше она не будет лишать вас вещей.");
        } else if (!victory && s.getBoolean(DfKeys.NAZAR_FROM_MAMO)) {
            // After a defeat the boss is NOT re-summoned on a timer. Mamo just gloats and the whole cycle
            // (3 unfulfilled requests -> Batyok) starts again from zero.
            s.putBoolean(DfKeys.NAZAR_FROM_MAMO, false);
            s.putBoolean(DfKeys.MAMO_BOSS_TRIGGERED, false);
            s.putInt(DfKeys.MAMO_BOSS_RETRY_SECONDS, 0);
            s.putInt(DfKeys.MAMO_VIOLATIONS, 0);
            s.putBoolean(DfKeys.MAMO_PUNISHED, false);
            s.putInt(DfKeys.MAMO_APOLOGIES_SINCE_VIOLATION, 0);
            s.putInt(DfKeys.MAMO_APOLOGIES_REQUIRED_CURRENT, 0);
            s.putBoolean(DfKeys.MAMO_TASK_ACTIVE, false);
            s.putInt(DfKeys.MAMO_TASK_SECONDS, 0);
            s.putInt(DfKeys.MAMO_NEXT_VISIT_SECONDS, 90);
            say(p, "Мамо: Ха-ха! Что, проиграл папе? Ну-ну. Начнём всё сначала — и снова три моих просьбы, не забудь.");
        }
        if (victory && !s.getBoolean(DfKeys.NAZAR_BADGE_GRANTED)) {
            s.putBoolean(DfKeys.NAZAR_BADGE_GRANTED,true);
            var badge = DFcraft.NAZAR_BADGE.get().getDefaultInstance();
            if (!p.getInventory().add(badge)) p.drop(badge,false);
            say(p,"Батёк побеждён. Значок OCTOPUS — ваш.");
            if (!s.getBoolean(DfKeys.STORY_NAZAR_VICTORY)) {
                s.putBoolean(DfKeys.STORY_NAZAR_VICTORY, true);
                ChatService.storyOctopus(p, "Батёк ошибался. Мы не хотим тебя удерживать. Мы просто знаем, что тебе ещё понадобится помощь.");
            }
        } else if (!victory) say(p,"Встреча закончена. Вы вернулись обратно.");
        if (victory) MomoService.unlockAfterVictory(p);
        PhoneNetwork.sync(p);
        return true;
    }

    /** Remove the boss, bots and leftover copies of this host's fight once nobody else is still fighting there. */
    private static void cleanupEncounter(ServerPlayer p, CompoundTag s) {
        if (!s.hasUUID(DfKeys.NAZAR_HOST)) return;
        UUID host = s.getUUID(DfKeys.NAZAR_HOST);
        ServerLevel arena = p.getServer().getLevel(DIMENSION);
        if (arena == null) return;
        for (ServerPlayer other : arena.players()) {
            if (other == p || !inside(other)) continue;
            CompoundTag os = DFcraft.state(other);
            if (os.getBoolean(DfKeys.NAZAR_ACTIVE) && os.hasUUID(DfKeys.NAZAR_HOST) && os.getUUID(DfKeys.NAZAR_HOST).equals(host)) return;
        }
        AABB bounds = new AABB(pos(host, 24, 65, 24)).inflate(60);
        for (NazarEntity e : arena.getEntitiesOfClass(NazarEntity.class, bounds)) e.discard();
    }

    /** Safety net: nobody leaves the dacha through the void, a missing wall, or a stuck teleport. */
    private static void keepInsideArena(ServerPlayer p, CompoundTag s) {
        if (!s.hasUUID(DfKeys.NAZAR_HOST) || !(p.level() instanceof ServerLevel arena)) return;
        UUID host = s.getUUID(DfKeys.NAZAR_HOST);
        BlockPos mid = pos(host, 24, 65, 24);
        boolean outside = Math.abs(p.getX() - (mid.getX() + .5)) > 27 || Math.abs(p.getZ() - (mid.getZ() + .5)) > 27
            || p.getY() < mid.getY() - 8 || p.getY() > mid.getY() + 30;
        if (!outside) return;
        BlockPos entrance = pos(host, NazarDachaBuilder.PLAYER_SPAWN[0], NazarDachaBuilder.PLAYER_SPAWN[1], NazarDachaBuilder.PLAYER_SPAWN[2]);
        p.teleportTo(arena, entrance.getX() + .5, entrance.getY(), entrance.getZ() + .5, Set.of(), p.getYRot(), 0f);
        p.fallDistance = 0f;
        p.setDeltaMovement(0, 0, 0);
        say(p, "С дачи не сбежишь — Батёк вернул вас на участок.");
    }

    /** Relays and the core can be switched off by left- or right-clicking them. */
    private static boolean tryDisableShield(ServerPlayer p, BlockPos clicked) {
        CompoundTag s = DFcraft.state(p);
        if (!s.getBoolean(DfKeys.NAZAR_ACTIVE) || !s.hasUUID(DfKeys.NAZAR_HOST)) return false;
        NazarEntity n = boss((ServerLevel) p.level(), s);
        if (n == null) return false;
        UUID host = s.getUUID(DfKeys.NAZAR_HOST);
        if (n.getHealth() <= n.getMaxHealth() * 2f / 3f && n.screenMask() != 7) {
            int[][] screens = NazarDachaBuilder.RELAYS;
            for (int i = 0; i < screens.length; i++) {
                BlockPos screen = pos(host, screens[i][0], screens[i][1], screens[i][2]);
                int bit = 1 << i;
                if (clicked.equals(screen) && near(p, screen) && (n.screenMask() & bit) == 0) {
                    n.setScreenMask(n.screenMask() | bit);
                    ((ServerLevel) p.level()).setBlockAndUpdate(screen, Blocks.GRAY_CONCRETE.defaultBlockState());
                    say(p, "Реле дачи отключено (" + Integer.bitCount(n.screenMask()) + "/3).");
                    if (n.screenMask() == 7) say(p, "Щит временно снят — атакуйте Батёка!");
                    return true;
                }
            }
        }
        BlockPos last = pos(host, NazarDachaBuilder.FINAL_CORE[0], NazarDachaBuilder.FINAL_CORE[1], NazarDachaBuilder.FINAL_CORE[2]);
        if (clicked.equals(last) && near(p, last) && n.screenMask() == 7 &&
            n.getHealth() <= n.getMaxHealth() / 3f && !n.finalScreen()) {
            n.setFinalScreen();
            ((ServerLevel) p.level()).setBlockAndUpdate(last, Blocks.GRAY_CONCRETE.defaultBlockState());
            say(p, "Щит Батёка снят.");
            return true;
        }
        return false;
    }

    static int emergencyEscape(ServerPlayer p) {
        if (!DFcraft.state(p).getBoolean(DfKeys.NAZAR_ACTIVE) && !inside(p)) return 0;
        return rescue(p) ? 1 : 0;
    }
    /** «Вечный» бой, из которого игрока не удалось вернуть: флаги чистятся, босс убирается. */
    private static void abortEncounter(ServerPlayer p, CompoundTag s) {
        s.putBoolean(DfKeys.NAZAR_ACTIVE, false);
        s.putBoolean(DfKeys.NAZAR_WON, false);
        cleanupEncounter(p, s);
        PhoneNetwork.sync(p);
        say(p, "Бой прерван. Вы вернулись в обычный мир.");
    }

    /**
     * Аварийный выход с Дачи Батёка.
     *
     * <p>Арена — измерение без рельефа: если активного боя нет (или игрок падает мимо участка),
     * оставаться там нельзя, иначе это и есть «серая пустота» после смерти. Возвращает игрока
     * в сохранённую точку возврата, иначе на мировой спавн обычного мира.
     */
    static boolean rescue(ServerPlayer p) {
        CompoundTag s = DFcraft.state(p);
        if (!inside(p)) return false;
        if (s.getBoolean(DfKeys.NAZAR_ACTIVE) && goBack(p, false)) return true;
        if (s.getBoolean(DfKeys.NAZAR_ACTIVE)) abortEncounter(p, s);
        if (!relocateOut(p, s)) return false;
        cleanupEncounter(p, s);
        PhoneNetwork.sync(p);
        say(p, "Дача Батёка отпустила вас: вы вернулись в обычный мир.");
        return true;
    }

    private static void registerEncounterCommand(RegisterCommandsEvent event, String literal) {
        event.getDispatcher().register(Commands.literal(literal)
            .executes(c -> {
                ServerPlayer p = c.getSource().getPlayerOrException();
                if (DFcraft.state(p).getBoolean(DfKeys.NAZAR_AUTO_ENCOUNTERED))
                    say(p, "Используйте /batyok start для повторной встречи или /batyok join <ник> для входа в существующую.");
                else
                    say(p, "Первая встреча с Батёком начнётся автоматически после минуты в обычном мире; используйте /batyok join <ник>, чтобы присоединиться к активной.");
                return 1;
            })
            .then(Commands.literal("start").executes(c -> start(c.getSource().getPlayerOrException())))
            .then(Commands.literal("join").then(Commands.argument("host",EntityArgument.player())
                .executes(c -> join(c.getSource().getPlayerOrException(),EntityArgument.getPlayer(c,"host"))))));
    }

    @SubscribeEvent public void commands(RegisterCommandsEvent event) {
        registerEncounterCommand(event, "batyok");
        // Keep the old root command so existing players and scripts continue to work.
        registerEncounterCommand(event, "nazar");
    }
    @SubscribeEvent public void use(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (!inside(player) || event.getHand() != InteractionHand.MAIN_HAND) return;
        // Двери, люки и калитки дачи должны открываться руками: реле лежат внутри дома, бани и сарая,
        // а раньше любое использование блока запрещалось и до реле было не добраться.
        var clickedBlock = player.level().getBlockState(event.getPos()).getBlock();
        if (clickedBlock instanceof net.minecraft.world.level.block.DoorBlock
            || clickedBlock instanceof net.minecraft.world.level.block.TrapDoorBlock
            || clickedBlock instanceof net.minecraft.world.level.block.FenceGateBlock) {
            return;
        }
        // Same as the abandoned world: block the block, not the whole interaction, and act on both sides
        // so the client does not predict a door/lectern click the server refuses.
        event.setUseBlock(Event.Result.DENY);
        event.setUseItem(Event.Result.ALLOW);
        if (!(player instanceof ServerPlayer p)) return;
        CompoundTag s=DFcraft.state(p);
        if (!s.getBoolean(DfKeys.NAZAR_ACTIVE) || !s.hasUUID(DfKeys.NAZAR_HOST)) return;
        UUID host=s.getUUID(DfKeys.NAZAR_HOST);
        int[][] notePositions = NazarDachaBuilder.LECTERNS;
        String[] notes = {
            "Запись Батёка 1: OCTOPUS начинался как проект помощи. Мы хотели, чтобы никто больше не чувствовал пустоты.",
            "Запись Батёка 2: Чем дольше человек пользуется телефоном, тем больше ему нужно. Некоторые называют это зависимостью. Нам сказали называть это заботой.",
            "Запись Батёка 3: Ди не работает на нас. Он приходит, когда всё заканчивается. Руководство боится, что он однажды отпустит их всех."
        };
        for (int i = 0; i < notePositions.length; i++) {
            BlockPos note = pos(host, notePositions[i][0], notePositions[i][1], notePositions[i][2]);
            if (event.getPos().equals(note) && near(p, note)) {
                say(p, notes[i]);
                s.putInt(DfKeys.NAZAR_NOTES_READ, s.getInt(DfKeys.NAZAR_NOTES_READ) | (1 << i));
                p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, .3f, .8f);
                return;
            }
        }
        NazarEntity n=boss((ServerLevel)p.level(),s);
        if (n==null) return;
        if (n.getHealth()<=n.getMaxHealth()*2f/3f && n.screenMask()!=7) {
            int[][] screens=NazarDachaBuilder.RELAYS;
            for (int i=0;i<screens.length;i++) {
                BlockPos screen=pos(host,screens[i][0],screens[i][1],screens[i][2]);
                int bit=1<<i;
                if (event.getPos().equals(screen) && near(p,screen) && (n.screenMask()&bit)==0) {
                    n.setScreenMask(n.screenMask()|bit);
                    ((ServerLevel)p.level()).setBlockAndUpdate(screen,Blocks.GRAY_CONCRETE.defaultBlockState());
                    say(p,"Реле дачи отключено (" + Integer.bitCount(n.screenMask()) + "/3).");
                    if (n.screenMask() == 7) say(p,"Щит временно снят — атакуйте Батёка!");
                    return;
                }
            }
        }
        BlockPos last=pos(host,NazarDachaBuilder.FINAL_CORE[0],NazarDachaBuilder.FINAL_CORE[1],NazarDachaBuilder.FINAL_CORE[2]);
        if (event.getPos().equals(last) && near(p,last) && n.screenMask()==7 &&
            n.getHealth()<=n.getMaxHealth()/3f && !n.finalScreen()) {
            n.setFinalScreen();
            ((ServerLevel)p.level()).setBlockAndUpdate(last,Blocks.GRAY_CONCRETE.defaultBlockState());
            say(p,"Щит Батёка снят.");
        }
    }
    @SubscribeEvent public void breakBlock(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !inside(p)) return;
        e.setCanceled(true);
        tryDisableShield(p, e.getPos());
    }
    @SubscribeEvent public void leftClickRelay(PlayerInteractEvent.LeftClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !inside(p)) return;
        e.setCanceled(true);
        tryDisableShield(p, e.getPos());
    }
    @SubscribeEvent public void placeBlock(BlockEvent.EntityPlaceEvent e) { if(e.getEntity() instanceof ServerPlayer p && inside(p)) e.setCanceled(true); }
    @SubscribeEvent public void death(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof NazarEntity n) || n.getPersistentData().getBoolean(DfKeys.NAZAR_DECOY) ||
            !(n.level() instanceof ServerLevel level) || !level.dimension().equals(DIMENSION)) return;
        NazarResults.of(level).record(n.getUUID());
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            CompoundTag s=DFcraft.state(p);
            if (s.getBoolean(DfKeys.NAZAR_ACTIVE) && s.hasUUID(DfKeys.NAZAR_BOSS) && s.getUUID(DfKeys.NAZAR_BOSS).equals(n.getUUID())) {
                s.putBoolean(DfKeys.NAZAR_WON,true);
                if (inside(p)) goBack(p,true);
            }
        }
    }
    @SubscribeEvent public void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        CompoundTag s = DFcraft.state(p);
        if (!s.getBoolean(DfKeys.NAZAR_ACTIVE)) return;
        // Смерть в бою раньше могла оставить игрока в пустоте арены или с «вечным» флагом боя:
        // если вернуть его не удалось, бой закрываем, а из пустоты его вытащит DimRescue.
        if (!goBack(p,false)) abortEncounter(p, s);
    }
    @SubscribeEvent public void tick(TickEvent.PlayerTickEvent.Post event) {
        if (!(event.player instanceof ServerPlayer p)) return;
        CompoundTag s=DFcraft.state(p);
        // Dad ("Батёк") boss spawns ONLY after failing Momo/Mamo's quest 3 times (handled in MamoService) or via replay/testing.
        if (p.tickCount % 10 == 0 && inside(p) && s.getBoolean(DfKeys.NAZAR_ACTIVE)) keepInsideArena(p, s);
        if (p.tickCount % 100 != 0 || !s.getBoolean(DfKeys.NAZAR_ACTIVE)) return;
        ServerLevel arena = p.getServer().getLevel(DIMENSION);
        boolean savedVictory = arena != null && s.hasUUID(DfKeys.NAZAR_BOSS) && NazarResults.of(arena).won(s.getUUID(DfKeys.NAZAR_BOSS));
        if (s.getBoolean(DfKeys.NAZAR_WON) || savedVictory) { goBack(p,true); return; }
        if (!inside(p) || boss((ServerLevel) p.level(), s) != null) return;
        // A missing entity is not a defeat: it can be lost to a chunk reload or an entity wipe.
        // Only a recorded player kill wins; anything else re-creates the boss and the fight goes on.
        if (s.hasUUID(DfKeys.NAZAR_BOSS) && NazarResults.of((ServerLevel) p.level()).won(s.getUUID(DfKeys.NAZAR_BOSS))) {
            goBack(p, true);
            return;
        }
        restoreBoss(p, s);
    }

    /** Re-creates the boss after its entity was lost; full health, the encounter continues. */
    private static void restoreBoss(ServerPlayer p, CompoundTag s) {
        ServerLevel arena = p.getServer().getLevel(DIMENSION);
        if (arena == null || !s.hasUUID(DfKeys.NAZAR_HOST)) return;
        UUID host = s.getUUID(DfKeys.NAZAR_HOST);
        AABB bounds = new AABB(pos(host, 24, 65, 24)).inflate(48);
        if (!arena.getEntitiesOfClass(NazarEntity.class, bounds).isEmpty()) return;
        NazarEntity n = ModEntities.NAZAR.get().create(arena);
        if (n == null) return;
        BlockPos spawn = pos(host, NazarDachaBuilder.BOSS_SPAWN[0], NazarDachaBuilder.BOSS_SPAWN[1],
            NazarDachaBuilder.BOSS_SPAWN[2]);
        n.getPersistentData().putInt(DfKeys.NAZAR_ORIGIN_X, ox(host));
        n.getPersistentData().putInt(DfKeys.NAZAR_ORIGIN_Z, oz(host));
        n.moveTo(spawn.getX() + .5, spawn.getY(), spawn.getZ() + .5, 0, 0);
        if (!arena.addFreshEntity(n)) { n.discard(); return; }
        s.putUUID(DfKeys.NAZAR_BOSS, n.getUUID());
        // Остальные участники этой же встречи тоже должны ссылаться на нового босса, иначе они не смогут его бить.
        for (ServerPlayer other : p.getServer().getPlayerList().getPlayers()) {
            CompoundTag os = DFcraft.state(other);
            if (other != p && os.getBoolean(DfKeys.NAZAR_ACTIVE) && os.hasUUID(DfKeys.NAZAR_HOST) && os.getUUID(DfKeys.NAZAR_HOST).equals(host))
                os.putUUID(DfKeys.NAZAR_BOSS, n.getUUID());
        }
        p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("dfcraft.nazar.boss_back"));
    }
}
