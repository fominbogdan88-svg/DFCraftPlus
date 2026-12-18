package ru.dfcraft;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Owner-only diagnostics. Normal game events remain server authoritative. */
public final class TestCommands {
    static final String DEBUG_SPAWN_KEY = "dfcraftTestSpawn";

    static int value(CommandSourceStack source, ServerPlayer player, String key, int amount, boolean add) {
        var state = DFcraft.state(player);
        int result = Math.clamp((add ? state.getInt(key) : 0) + amount, 0, 100);
        state.putInt(key, result);
        if (key.equals("dopamine") && result == 0) state.putInt(DfKeys.DI_PROTECTION, 0);
        PhoneNetwork.sync(player);
        source.sendSuccess(() -> Component.literal(player.getGameProfile().getName() + ": " + key + " = " + result), false);
        return 1;
    }
    private static int status(CommandSourceStack source, ServerPlayer player) {
        var s = DFcraft.state(player);
        MomoTaxiService.TaxiView taxi = MomoTaxiService.view(player);
        String taxiStatus = taxi.active() ? ", Момо такси: X=" + taxi.x() + ", Z=" + taxi.z() : "";
        int happinessSeconds = Math.clamp(s.getInt(DfKeys.SUGAR_VISION_SECONDS), 0, 300);
        String happinessStatus = happinessSeconds > 0
            ? ", счастье " + Math.round(happinessSeconds / 3.0f) + "% (" + happinessSeconds + " с)"
            : ", счастье неактивно";
        String mamoStatus = s.getBoolean(DfKeys.MAMO_TASK_ACTIVE)
            ? ", задание Мамо " + s.getInt(DfKeys.MAMO_TASK_SECONDS) + " с"
            : s.getBoolean(DfKeys.MAMO_PUNISHED) ? ", Мамо ждёт извинений" : "";
        source.sendSuccess(() -> Component.translatable("dfcraft.auto.s_dofamin_ss_golod_s_20_zavisimo", player.getGameProfile().getName(), s.getInt(DfKeys.DOPAMINE), happinessStatus, player.getFoodData().getFoodLevel(), s.getInt(DfKeys.ADDICTION), NutritionSystem.proteinGrams(s), NutritionSystem.potassiumMg(s), s.getInt(DfKeys.VIEWS), s.getInt(DfKeys.COOLDOWN), mamoStatus, taxiStatus), false);
        return 1;
    }
    static int resetTimers(CommandSourceStack source, ServerPlayer player) {
        var s = DFcraft.state(player);
        for (String key : new String[]{"cooldown", "restCooldown", "foodCooldown", "craftCooldown", "walkCooldown",
                "sugarCooldown", "sugarRecovery", "sugarConfirmTimer", "doubleWhopperCooldown", "octopusChatCooldown", "surgeCooldown"})
            s.putInt(key, 0);
        s.remove(DfKeys.DOUBLE_WHOPPER_MUTE_UNTIL_MS);
        s.remove(DfKeys.DOUBLE_WHOPPER_SPAM_WINDOW_START_MS);
        s.remove(DfKeys.DOUBLE_WHOPPER_SPAM_ATTEMPTS);
        s.remove(DfKeys.DOUBLE_WHOPPER_SPAM_TIMES_MS);
        s.remove(DfKeys.SESSIONS);
        s.putString(DfKeys.SESSION, ""); s.putInt(DfKeys.SESSION_TIMER, 0);
        s.putBoolean(DfKeys.SPOTIFY_ACTIVE, false); s.putBoolean(DfKeys.SPOTIFY_PAUSED, false);
        s.putInt(DfKeys.SPOTIFY_LEASE, 0); s.putInt(DfKeys.LIPSTICK_LEASE, 0);
        PhoneNetwork.sync(player);
        source.sendSuccess(() -> Component.translatable("dfcraft.auto.taymery_sbrosheny_s", player.getGameProfile().getName()), false);
        return 1;
    }
    private static int recoverPhone(CommandSourceStack source, ServerPlayer player) {
        var s = DFcraft.state(player);
        if (s.getBoolean(DfKeys.FREEDOM)) {
            source.sendFailure(Component.translatable("dfcraft.phone.after_freedom"));
            return 0;
        }
        if (s.contains(DfKeys.LOCKED_PHONE_RECOVERY)) {
            source.sendFailure(Component.translatable("dfcraft.phone.pending_return"));
            return 0;
        }
        boolean hasPhone = player.getInventory().items.stream().anyMatch(stack -> stack.is(DFcraft.PHONE.get())) ||
            player.getOffhandItem().is(DFcraft.PHONE.get()) || player.containerMenu.getCarried().is(DFcraft.PHONE.get());
        if (hasPhone) {
            source.sendFailure(Component.translatable("dfcraft.phone.already_have"));
            return 0;
        }
        if (!player.getInventory().add(new net.minecraft.world.item.ItemStack(DFcraft.PHONE.get()))) {
            source.sendFailure(Component.translatable("dfcraft.phone.free_slot"));
            return 0;
        }
        s.putBoolean(DfKeys.RECEIVED_PHONE, true);
        source.sendSuccess(() -> Component.translatable("dfcraft.phone.restored"), false);
        return 1;
    }

    private static int testHelp(CommandSourceStack source) {
        source.sendSuccess(() -> Component.translatable("dfcraft.admin.test_all"), false);
        source.sendSuccess(() -> Component.literal("test kit; test needs; test crafting; test family; test happiness; test aftermath."), false);
        source.sendSuccess(() -> Component.literal("test spawn <karina|momo|mamo|son>; test arena; test clear; test reset."), false);
        source.sendSuccess(() -> Component.translatable("dfcraft.admin.test_help_extra"), false);
        source.sendSuccess(() -> Component.translatable("dfcraft.admin.survival_hint"), false);
        return 1;
    }

    private static void give(ServerPlayer player, Item item, int count) {
        ItemStack stack = new ItemStack(item, count);
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    static int testKit(CommandSourceStack source, ServerPlayer player) {
        var items = DFcraft.userFacingCustomItems();
        for (Item item : items) give(player, item, 1);
        give(player, Items.WHEAT, 12);
        give(player, Items.BREAD, 12);
        give(player, Items.CHICKEN, 8);
        give(player, Items.COOKED_CHICKEN, 6);
        give(player, Items.STICK, 1);
        player.inventoryMenu.broadcastChanges();
        source.sendSuccess(() -> Component.translatable("dfcraft.auto.vydan_komplekt_s_predmeta_dfcraf", items.size()), false);
        return 1;
    }

    private static int testNeeds(CommandSourceStack source, ServerPlayer player) {
        var state = DFcraft.state(player);
        state.putInt(DfKeys.NUTRITION_PROTEIN_GRAMS, 0);
        state.putInt(DfKeys.NUTRITION_POTASSIUM_MG, 0);
        player.getFoodData().setFoodLevel(0);
        player.getFoodData().setSaturation(0.0f);
        give(player, DFcraft.BANANA.get(), 2);
        give(player, DFcraft.SHAWARMA.get(), 2);
        give(player, Items.STONE, 1);
        player.inventoryMenu.broadcastChanges();
        PhoneNetwork.sync(player);
        source.sendSuccess(() -> Component.translatable("dfcraft.admin.needs_setup"), false);
        return 1;
    }

    private static int testCrafting(CommandSourceStack source, ServerPlayer player) {
        var state = DFcraft.state(player);
        state.putInt(DfKeys.NUTRITION_PROTEIN_GRAMS, 20);
        give(player, Items.CHICKEN, 1);
        give(player, Items.BREAD, 1);
        player.inventoryMenu.broadcastChanges();
        PhoneNetwork.sync(player);
        source.sendSuccess(() -> Component.translatable("dfcraft.admin.shawarma_setup"), false);
        return 1;
    }

    private static KarinaEntity prepareFamilyTest(ServerPlayer player) {
        KarinaEntity karina = spawnTestKarina(player);
        if (karina == null) return null;
        give(player, DFcraft.SHAWARMA.get(), 2);
        player.inventoryMenu.broadcastChanges();
        return karina;
    }

    private static int testFamily(CommandSourceStack source, ServerPlayer player) {
        if (prepareFamilyTest(player) == null) {
            source.sendFailure(Component.translatable("dfcraft.karina.spawn_failed"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("dfcraft.admin.family_setup"), false);
        return 1;
    }

    private static int testHappiness(CommandSourceStack source, ServerPlayer player) {
        var state = DFcraft.state(player);
        state.putInt(DfKeys.SUGAR_VISION_SECONDS, 300);
        state.putBoolean(DfKeys.HAPPINESS_BAR_CONVERTED, false);
        DFcraft.state(player);
        PhoneNetwork.sync(player);
        source.sendSuccess(() -> Component.translatable("dfcraft.admin.happiness"), false);
        return 1;
    }

    private static int testAftermath(CommandSourceStack source, ServerPlayer player) {
        PhoneNetwork.startDiAftermath(player, 200);
        source.sendSuccess(() -> Component.translatable("dfcraft.admin.aftermath"), false);
        return 1;
    }

    private static BlockPos findTestSpawn(ServerLevel level, ServerPlayer player, Mob mob) {
        BlockPos origin = player.blockPosition();
        int[] verticalOffsets = {0, 1, -1, 2, -2};
        for (int radius = 1; radius <= 8; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    for (int dy : verticalOffsets) {
                        BlockPos pos = origin.offset(dx, dy, dz);
                        if (pos.getY() <= level.getMinBuildHeight() || pos.getY() + 1 >= level.getMaxBuildHeight() ||
                            !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos) ||
                            !level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above()) ||
                            !level.getFluidState(pos).isEmpty() || !level.getFluidState(pos.above()).isEmpty() ||
                            !level.getBlockState(pos.below()).blocksMotion()) continue;
                        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), 0.0f);
                        if (level.noCollision(mob)) return pos.immutable();
                    }
                }
            }
        }
        return null;
    }

    private static boolean addTestMob(ServerPlayer player, Mob mob) {
        if (AbandonedWorld.inside(player) || NazarArena.inside(player) || !(player.level() instanceof ServerLevel level)) {
            mob.discard();
            return false;
        }
        BlockPos pos = findTestSpawn(level, player, mob);
        if (pos == null) {
            mob.discard();
            return false;
        }
        mob.getPersistentData().putBoolean(DEBUG_SPAWN_KEY, true);
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), 0.0f);
        if (!level.noCollision(mob) || !level.addFreshEntity(mob)) {
            mob.discard();
            return false;
        }
        return true;
    }

    /** Патч P1: уже существующий тестовый спутник этого вида (в любом измерении), чтобы не плодить копии на каждого игрока. */
    private static KarinaEntity findExistingTestCompanion(ServerPlayer player, boolean momo) {
        var server = player.getServer();
        if (server == null) return null;
        for (ServerLevel lvl : server.getAllLevels()) {
            for (net.minecraft.world.entity.Entity e : lvl.getAllEntities()) {
                if (e instanceof KarinaEntity k && k.isAlive() && (k instanceof MomoEntity) == momo
                    && k.getPersistentData().getBoolean(DEBUG_SPAWN_KEY)) return k;
            }
        }
        return null;
    }

    private static KarinaEntity spawnTestCompanion(ServerPlayer tester, boolean momo) {
        var server = tester.getServer();
        // Один тестовый Момо и одна тестовая Карина на весь сервер; цель — игрок, за которым не идёт компаньон другого вида.
        ServerPlayer owner = server == null ? tester
            : java.util.Objects.requireNonNullElse(KarinaService.pickTargetAvoidingOther(server.getPlayerList().getPlayers(), momo, tester), tester);
        KarinaEntity existing = findExistingTestCompanion(tester, momo);
        if (existing != null) {
            existing.setFollowTarget(owner.getUUID());
            if (existing.level() == owner.level()) existing.moveTo(owner.getX() + 1.5, owner.getY(), owner.getZ(), owner.getYRot(), 0.0f);
            else if (owner.level() instanceof ServerLevel target) existing.teleportTo(target, owner.getX() + 1.5, owner.getY(), owner.getZ(), java.util.Set.of(), owner.getYRot(), 0.0f);
            return existing;
        }
        if (!(owner.level() instanceof ServerLevel level)) return null;
        KarinaEntity entity = momo ? ModEntities.MOMO.get().create(level) : ModEntities.KARINA.get().create(level);
        if (entity == null) return null;
        entity.setFollowTarget(owner.getUUID());
        return addTestMob(owner, entity) ? entity : null;
    }

    private static KarinaEntity spawnTestKarina(ServerPlayer player) {
        return spawnTestCompanion(player, false);
    }

    private static MomoEntity spawnTestMomo(ServerPlayer player) {
        return (MomoEntity) spawnTestCompanion(player, true);
    }

    private static MamoEntity spawnTestMamo(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return null;
        MamoEntity entity = ModEntities.MAMO.get().create(level);
        if (entity == null) return null;
        entity.setTargetPlayer(player.getUUID());
        return addTestMob(player, entity) ? entity : null;
    }

    private static boolean spawnTestSon(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return false;
        KarinaEntity parent = null;
        double nearest = Double.MAX_VALUE;
        for (KarinaEntity candidate : level.getEntitiesOfClass(KarinaEntity.class,
                player.getBoundingBox().inflate(48.0), entity -> !(entity instanceof MomoEntity) &&
                    entity.getPersistentData().getBoolean(DEBUG_SPAWN_KEY))) {
            double distance = player.distanceToSqr(candidate);
            if (distance < nearest) {
                nearest = distance;
                parent = candidate;
            }
        }
        if (parent == null) parent = spawnTestKarina(player);
        if (parent == null) return false;
        SonEntity son = ModEntities.SON.get().create(level);
        if (son == null) return false;
        son.setParent(parent);
        return addTestMob(player, son);
    }

    private static boolean spawnTestSquirrel(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return false;
        SquirrelManEntity boss = ModEntities.SQUIRREL_MAN.get().create(level);
        if (boss == null) return false;
        boss.setHallucinationTarget(player.getUUID());
        return addTestMob(player, boss);
    }

    private static int testSpawn(CommandSourceStack source, ServerPlayer player, String type) {
        boolean spawned = switch (type) {
            case "karina" -> spawnTestKarina(player) != null;
            case "momo" -> spawnTestMomo(player) != null;
            case "mamo" -> spawnTestMamo(player) != null;
            case "son" -> spawnTestSon(player);
            case "squirrel" -> spawnTestSquirrel(player);
            default -> false;
        };
        if (!spawned) {
            source.sendFailure(Component.translatable("dfcraft.auto.ne_udalos_sozdat_s_proverte_chto", type));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("dfcraft.auto.testovaya_suschnost_sozdana_s_ee", type), false);
        return 1;
    }

    private static int clearTestSpawns(CommandSourceStack source, ServerPlayer player) {
        int[] removed = {0};
        player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(64.0),
            mob -> mob.getPersistentData().getBoolean(DEBUG_SPAWN_KEY))
            .forEach(mob -> { mob.discard(); removed[0]++; });
        source.sendSuccess(() -> Component.translatable("dfcraft.auto.udaleno_testovyh_suschnostey_pob", removed[0]), false);
        return 1;
    }

    private static int resetTestState(CommandSourceStack source, ServerPlayer player) {
        var state = DFcraft.state(player);
        state.putInt(DfKeys.SUGAR_VISION_SECONDS, 0);
        state.putBoolean(DfKeys.HAPPINESS_BAR_CONVERTED, false);
        state.putInt(DfKeys.DOPAMINE, 60);
        state.putInt(DfKeys.DOPAMINE_DRAIN_SECONDS, 0);
        state.putInt(DfKeys.NUTRITION_PROTEIN_GRAMS, NutritionSystem.INITIAL_PROTEIN_GRAMS);
        state.putInt(DfKeys.NUTRITION_POTASSIUM_MG, NutritionSystem.INITIAL_POTASSIUM_MG);
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(5.0f);
        resetTimers(source, player);
        PhoneNetwork.stopDiAftermath(player);
        int[] removed = {0};
        player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(64.0),
            mob -> mob.getPersistentData().getBoolean(DEBUG_SPAWN_KEY))
            .forEach(mob -> { mob.discard(); removed[0]++; });
        source.sendSuccess(() -> Component.translatable("dfcraft.auto.testovyy_sbros_vypolnen_golod_po", removed[0]), false);
        return 1;
    }

    private static int testArena(CommandSourceStack source, ServerPlayer player) {
        int result = NazarArena.startForTesting(player);
        if (result != 1) {
            source.sendFailure(Component.translatable("dfcraft.nazar.open_failed"));
            return 0;
        }
        DFcraft.state(player).putBoolean(DfKeys.NAZAR_FROM_MAMO, false);
        source.sendSuccess(() -> Component.translatable("dfcraft.admin.arena_started"), false);
        return 1;
    }

    private static int testAll(CommandSourceStack source, ServerPlayer player) {
        testKit(source, player);
        testNeeds(source, player);
        int spawned = 0;
        KarinaEntity karina = prepareFamilyTest(player);
        if (karina != null) spawned++;
        if (spawnTestMomo(player) != null) spawned++;
        if (spawnTestMamo(player) != null) spawned++;
        var state = DFcraft.state(player);
        state.putInt(DfKeys.SUGAR_VISION_SECONDS, 300);
        state.putBoolean(DfKeys.HAPPINESS_BAR_CONVERTED, false);
        DFcraft.state(player);
        PhoneNetwork.sync(player);
        PhoneNetwork.startDiAftermath(player, 200);
        final int spawnedCount = spawned;
        source.sendSuccess(() -> Component.translatable("dfcraft.auto.smoke_test_gotov_s_testovyh_susc", spawnedCount), false);
        return 1;
    }

    @SubscribeEvent public void register(RegisterCommandsEvent event) {
        var root = Commands.literal("dfcraft_admin").requires(OwnerAccess::allowed);
        // The whole subtree is always registered: what used to be a config switch is now the owner
        // unlock flag, checked by OwnerAccess on the root literal.
        var test = Commands.literal("test").executes(c -> testHelp(c.getSource()));
        test.then(Commands.literal("help").executes(c -> testHelp(c.getSource())));
        test.then(Commands.literal("all").executes(c -> testAll(c.getSource(), c.getSource().getPlayerOrException())));
        test.then(Commands.literal("kit").executes(c -> testKit(c.getSource(), c.getSource().getPlayerOrException())));
        test.then(Commands.literal("needs").executes(c -> testNeeds(c.getSource(), c.getSource().getPlayerOrException())));
        test.then(Commands.literal("crafting").executes(c -> testCrafting(c.getSource(), c.getSource().getPlayerOrException())));
        test.then(Commands.literal("family").executes(c -> testFamily(c.getSource(), c.getSource().getPlayerOrException())));
        test.then(Commands.literal("happiness").executes(c -> testHappiness(c.getSource(), c.getSource().getPlayerOrException())));
        test.then(Commands.literal("aftermath").executes(c -> testAftermath(c.getSource(), c.getSource().getPlayerOrException())));
        var spawn = Commands.literal("spawn");
        for (String type : new String[]{"karina", "momo", "mamo", "son", "squirrel"})
            spawn.then(Commands.literal(type).executes(c -> testSpawn(c.getSource(),
                c.getSource().getPlayerOrException(), type)));
        test.then(spawn);
        test.then(Commands.literal("mathcall").executes(c -> {
            ServerPlayer sp = c.getSource().getPlayerOrException();
            MathTutorService.startCall(sp, sp.getRandom().nextInt(MathTutorCatalog.tutorCount()));
            return 1;
        }));
        test.then(Commands.literal("mathstatus").executes(c -> {
            ServerPlayer sp = c.getSource().getPlayerOrException();
            String report = MathTutorService.diagnostics(sp);
            c.getSource().sendSuccess(() -> Component.literal(report), false);
            return 1;
        }));
        test.then(Commands.literal("danila").executes(c -> {
            int started = DanilaService.call(c.getSource().getPlayerOrException());
            c.getSource().sendSuccess(() -> Component.literal("call=" + started), false);
            return 1;
        }));
        test.then(Commands.literal("sandevistan").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(DFcraft.SANDEVISTAN.get()));
            c.getSource().sendSuccess(() -> Component.literal("sandevistan -> chest slot"), false);
            return 1;
        }));
        test.then(Commands.literal("arena").executes(c -> testArena(c.getSource(), c.getSource().getPlayerOrException())));
        test.then(Commands.literal("clear").executes(c -> clearTestSpawns(c.getSource(), c.getSource().getPlayerOrException())));
        test.then(Commands.literal("reset").executes(c -> resetTestState(c.getSource(), c.getSource().getPlayerOrException())));
        root.then(test);
        for (String key : new String[]{"dopamine", "addiction", "views"}) {
            var property = Commands.literal(key);
            for (String mode : new String[]{"set", "add"}) {
                boolean add = mode.equals("add");
                var number = Commands.argument("amount", IntegerArgumentType.integer(add ? -100 : 0, 100))
                    .executes(c -> value(c.getSource(), c.getSource().getPlayerOrException(), key, IntegerArgumentType.getInteger(c, "amount"), add))
                    .then(Commands.argument("player", EntityArgument.player()).executes(c ->
                        value(c.getSource(), EntityArgument.getPlayer(c, "player"), key, IntegerArgumentType.getInteger(c, "amount"), add)));
                property.then(Commands.literal(mode).then(number));
            }
            root.then(property);
        }
        root.then(Commands.literal("phone").executes(c -> recoverPhone(c.getSource(), c.getSource().getPlayerOrException())));
        root.then(Commands.literal("status")
            .executes(c -> status(c.getSource(), c.getSource().getPlayerOrException()))
            .then(Commands.argument("player", EntityArgument.player()).executes(c -> status(c.getSource(), EntityArgument.getPlayer(c, "player")))));
        root.then(Commands.literal("reset_timers")
            .executes(c -> resetTimers(c.getSource(), c.getSource().getPlayerOrException()))
            .then(Commands.argument("player", EntityArgument.player()).executes(c -> resetTimers(c.getSource(), EntityArgument.getPlayer(c, "player")))));
        root.then(Commands.literal("escape")
            .then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                ServerPlayer target = EntityArgument.getPlayer(c, "player");
                int result = AbandonedWorld.emergencyEscape(target);
                if (result == 0) result = NazarArena.emergencyEscape(target);
                if (result == 0 && DimRescue.sendHome(target)) result = 1;
                return result;
            })));
        root.then(Commands.literal("lipstick_alert").executes(c -> {
            ServerPlayer player = c.getSource().getPlayerOrException();
            PhoneNetwork.lipstickAlert(player, 60);
            c.getSource().sendSuccess(() -> Component.translatable("dfcraft.admin.lipstick_alert"), false);
            return 1;
        }));
        root.then(Commands.literal("taxi")
            .then(Commands.argument("x", IntegerArgumentType.integer(-29_999_984, 29_999_984))
                .then(Commands.argument("z", IntegerArgumentType.integer(-29_999_984, 29_999_984)).executes(c ->
                    MomoTaxiService.request(c.getSource().getPlayerOrException(),
                        IntegerArgumentType.getInteger(c, "x"), IntegerArgumentType.getInteger(c, "z"))))));
        root.then(Commands.literal("taxi_cancel").executes(c ->
            MomoTaxiService.cancel(c.getSource().getPlayerOrException())));
        event.getDispatcher().register(root);
    }
}
