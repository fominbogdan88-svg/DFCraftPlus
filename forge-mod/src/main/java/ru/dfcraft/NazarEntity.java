package ru.dfcraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.EnumSet;

/**
 * Multi-phase Batyok encounter with melee combos, telegraphed AoE slam, shadow dash, tracking lasers, and minions.
 * Батёк — кибер-медведь (хитбокс 2.0 x 2.6, не гуманоид); анимации атак на клиенте запускаются entity-событиями
 * {@code EVT_*} (см. {@code BatyokBearModel}), а подготовка спец-атак читается из синхронизированного TELEGRAPH.
 */
public final class NazarEntity extends Monster {
    private static final EntityDataAccessor<Byte> PHASE = SynchedEntityData.defineId(
        NazarEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> TELEGRAPH = SynchedEntityData.defineId(
        NazarEntity.class, EntityDataSerializers.BYTE);
    /** 0 — ничего, 1 — Батёк зеркалит Сандевистан игрока, 2 — собственный киберимплант (почти стоп-время). */
    private static final EntityDataAccessor<Byte> SAND_MODE = SynchedEntityData.defineId(
        NazarEntity.class, EntityDataSerializers.BYTE);

    /** Синхронизируется на клиент: рендер и остановка времени должны отличать приспешников от настоящего босса. */
    private static final EntityDataAccessor<Boolean> DECOY = SynchedEntityData.defineId(
        NazarEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int CYBER_DURATION_TICKS = 20 * 6;
    private static final int CYBER_COOLDOWN_TICKS = 20 * 24;

    /** Тики до реплики Батька в диалоге про Сандевистан; -1 — диалог не идёт. */
    private int sandTalkTicks = -1;
    private String sandTalkPlayer = "";
    private int cyberTicks;
    private int cyberCooldown = 40;

    private static final DustParticleOptions LASER = new DustParticleOptions(new Vector3f(1.0f, 0.08f, 0.08f), 1.4f);
    private static final DustParticleOptions WARNING_RING = new DustParticleOptions(new Vector3f(0.95f, 0.12f, 0.72f), 1.6f);
    private static final DustParticleOptions SHIELD_TETHER = new DustParticleOptions(new Vector3f(0.55f, 0.15f, 1.0f), 1.2f);

    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("dfcraft.boss.stage1"),
        BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);

    private int overclockBurstTicks;

    public NazarEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCustomName(Component.translatable("dfcraft.boss.name"));
    }

    /** Bosses are never dropped by a difficulty change or by distance; only a player kill ends them. */
    @Override
    public boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 220.0)
            .add(Attributes.ARMOR, 6.0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 0.65)
            .add(Attributes.ATTACK_DAMAGE, 9.0)
            .add(Attributes.MOVEMENT_SPEED, 0.30)
            .add(Attributes.FOLLOW_RANGE, 40.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, (byte) 0);
        builder.define(TELEGRAPH, (byte) 0);
        builder.define(SAND_MODE, (byte) 0);
        builder.define(DECOY, false);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new BatyokAbilityGoal(this));
        goalSelector.addGoal(2, new BatyokMeleeComboGoal(this));
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 24.0F));

        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
            entity -> entity instanceof ServerPlayer player && (isDecoy() || participant(player))));
    }

    public int screenMask() { return getPersistentData().getInt(DfKeys.NAZAR_SCREENS); }
    public void setScreenMask(int mask) { getPersistentData().putInt(DfKeys.NAZAR_SCREENS, mask); }
    public boolean finalScreen() { return getPersistentData().getBoolean(DfKeys.NAZAR_FINAL_SCREEN); }
    public void setFinalScreen() { getPersistentData().putBoolean(DfKeys.NAZAR_FINAL_SCREEN, true); }
    public boolean isDecoy() { return entityData.get(DECOY); }
    public void markDecoy() {
        getPersistentData().putBoolean(DfKeys.NAZAR_DECOY, true);
        entityData.set(DECOY, true);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        syncDecoyFlag();
    }

    private void syncDecoyFlag() {
        if (!entityData.get(DECOY) && getPersistentData().getBoolean(DfKeys.NAZAR_DECOY)) {
            entityData.set(DECOY, true);
        }
    }
    public boolean isOverclocked() { return entityData.get(PHASE) >= 2; }
    /** 0 — нет, 1 — зеркальный Сандевистан, 2 — киберимплант (клиент использует для частиц). */
    public int sandMode() { return entityData.get(SAND_MODE); }
    /**
     * Настоящий Батёк не подчиняется чужой остановке времени (иначе игрок с Сандевистаном мог бы просто
     * бить замершего босса и диалог про Сандевистан не запустился бы). Приспешники-боты замораживаются как все.
     */
    public boolean isTimeImmune() { return !isDecoy(); }
    /** Сколько тиков ещё продлится остановка времени, которую включил сам Батёк (0 — не включена). */
    public int timeStopRemaining() { return cyberTicks; }
    public boolean isTelegraphing() { return entityData.get(TELEGRAPH) != 0; }

    // ------------------------------------------------------------------ анимации (клиентская часть)
    /** Правая лапа — быстрый выпад (удар комбо №1). */
    public static final int EVT_JAB = 101;
    /** Левая лапа — боковой хук (удар комбо №2). */
    public static final int EVT_HOOK = 102;
    /** Тяжёлый двойной удар в землю (финишер комбо, урон приходит через ~7 тиков). */
    public static final int EVT_SMASH = 103;
    /** Огненный залп изо рта. */
    public static final int EVT_VOLLEY = 104;
    /** Приземление «ударной волны». */
    public static final int EVT_SLAM_LAND = 105;
    /** Двойной кросс когтями после теневого рывка. */
    public static final int EVT_DASH_STRIKE = 106;
    /** Залп миномётов со спины. */
    public static final int EVT_MORTAR_FIRE = 107;
    /** Выстрел лазером из глаз. */
    public static final int EVT_LASER_FIRE = 108;

    private int animId;
    private int animStartTick;
    private int clientTelegraph;
    private int clientTelegraphStart;

    private static int animDuration(int id) {
        return switch (id) {
            case EVT_JAB -> 10;
            case EVT_HOOK -> 12;
            case EVT_SMASH -> 20;
            case EVT_VOLLEY -> 14;
            case EVT_SLAM_LAND -> 22;
            case EVT_DASH_STRIKE -> 12;
            case EVT_MORTAR_FIRE -> 16;
            case EVT_LASER_FIRE -> 12;
            default -> 10;
        };
    }

    private void playAnim(int id) {
        level().broadcastEntityEvent(this, (byte) id);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id >= EVT_JAB && id <= EVT_LASER_FIRE) {
            animId = id;
            animStartTick = tickCount;
        } else {
            super.handleEntityEvent(id);
        }
    }

    /** Текущая разовая анимация (0 — нет). Только клиент. */
    public int animId() { return animId; }

    /** Прогресс разовой анимации 0..1 (>=1 — закончилась). {@code age} = tickCount + partialTick. */
    public float animProgress(float age) {
        return animId == 0 ? 1F : (age - animStartTick) / animDuration(animId);
    }

    /** Текущая подготовка спец-атаки: 0 нет, 1 лазер, 2 ударная волна, 3 рывок, 4 миномёт. */
    public int telegraphMode() { return entityData.get(TELEGRAPH); }

    /** Сколько тиков идёт подготовка (на клиенте). */
    public float telegraphAge(float age) { return age - clientTelegraphStart; }

    public int phase() { return entityData.get(PHASE); }

    // ------------------------------------------------------------------ звуки: медведь, а не человек
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.POLAR_BEAR_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.POLAR_BEAR_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.POLAR_BEAR_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.POLAR_BEAR_STEP, 0.6F, 0.7F);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isDecoy()) return super.hurt(source, amount);
        // /kill, пустота и т.п. всегда проходят — босс не должен становиться «бессмертным».
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (overclockBurstTicks > 0) return false;
        // Раньше бить мог только «участник» (не креатив, совпадающий UUID босса) — отсюда «невозможно атаковать
        // на 1-й стадии». Теперь бьёт любой живой не-наблюдатель на арене и любой участник.
        if (!(source.getEntity() instanceof ServerPlayer attacker) || !canHit(attacker)) return false;
        float max = getMaxHealth(), health = getHealth();
        float second = max * 2.0f / 3.0f, third = max / 3.0f;
        if (health <= second && screenMask() != 7) return false;
        if (health <= third && !finalScreen()) return false;
        if (health > second && health - amount < second) amount = health - second;
        else if (health > third && health - amount < third) amount = health - third;
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (isDecoy() && level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.8, getZ(), 18, 0.3, 0.4, 0.3, 0.05);
            if (cause.getEntity() instanceof ServerPlayer killer) {
                killer.heal(2.0f);
            }
        }
    }

    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); if (!isDecoy() && participant(p)) bar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }

    private void announce(String text) {
        if (!(level() instanceof ServerLevel server)) return;
        for (ServerPlayer p : server.players())
            if (participant(p) && p.distanceToSqr(this) < 64 * 64) p.sendSystemMessage(Component.literal(text));
    }

    private void sayNear(Component line) {
        if (!(level() instanceof ServerLevel server)) return;
        for (ServerPlayer p : server.players())
            if (participant(p) && p.distanceToSqr(this) < 64 * 64) p.sendSystemMessage(line);
    }

    /**
     * «Сандевистан» Батька (на спине у него тот же позвоночный имплант, что у игрока).
     * Реплика игрока, затем ответ Батька; после этого он зеркалит чип игрока (светится и искрит).
     * Сам Батёк никогда не замирает в чужом остановленном времени. На последней стадии, если ни у кого из участников
     * нет Сандевистана, он включает собственный: время останавливается вокруг него по тем же правилам, что у игрока
     * ({@link TimeStop}), но короче и с откатом, а замороженные игроки получают от него вдвое меньше урона.
     */
    private void tickSandevistan(ServerLevel server, boolean third) {
        ServerPlayer user = null;
        boolean implantOwned = false;
        for (ServerPlayer p : server.players()) {
            if (!participant(p)) continue;
            if (SandevistanService.isInstalled(p)) implantOwned = true;
            if (user == null && SandevistanService.hasSand(p)) user = p;
        }

        if (user != null && !getPersistentData().getBoolean(DfKeys.NAZAR_SAND_TALK)) {
            getPersistentData().putBoolean(DfKeys.NAZAR_SAND_TALK, true);
            sandTalkTicks = 40;
            sandTalkPlayer = user.getGameProfile().getName();
            sayNear(Component.literal("<" + sandTalkPlayer + "> ").append(Component.translatable("dfcraft.boss.sand.question")));
            server.playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.HOSTILE, 1.0f, 1.4f);
        }
        if (sandTalkTicks > 0) {
            sandTalkTicks--;
            if (sandTalkTicks == 20) {
                sayNear(Component.literal("<").append(Component.translatable("dfcraft.boss.name")).append("> ")
                    .append(Component.translatable("dfcraft.boss.sand.answer")));
                server.playSound(null, blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.HOSTILE, 1.0f, 0.7f);
            }
        }

        // Зеркалит чип игрока только после диалога. Эмиттером поля при этом не становится — поле у игрока.
        boolean mirror = user != null && getPersistentData().getBoolean(DfKeys.NAZAR_SAND_TALK) && sandTalkTicks <= 0;

        // Киберимплант на последней стадии — только если у игроков нет Сандевистана.
        if (cyberTicks > 0) {
            cyberTicks--;
            tickCyberTimeStop(server);
            if (cyberTicks == 0) {
                TimeStop.forget(this);
                sayNear(Component.translatable("dfcraft.boss.cyber.end"));
                server.playSound(null, blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 1.0f, 1.5f);
            }
        } else if (third && !implantOwned && user == null) {
            if (cyberCooldown > 0) cyberCooldown--;
            else if (getTarget() instanceof ServerPlayer t && participant(t)) {
                cyberTicks = CYBER_DURATION_TICKS;
                cyberCooldown = CYBER_COOLDOWN_TICKS;
                TimeStop.begin(this, this);
                entityData.set(SAND_MODE, (byte) 2);
                sayNear(Component.translatable("dfcraft.boss.cyber.start"));
                server.playSound(null, blockPosition(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 1.2f, 0.6f);
                server.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.5, getZ(), 60, 1.2, 1.2, 1.2, 0.2);
            }
        }
        entityData.set(SAND_MODE, (byte) (cyberTicks > 0 ? 2 : mirror ? 1 : 0));
    }

    /**
     * Остановка времени Батька. Сам механизм общий с игроком ({@link TimeStop}): всё в радиусе, кроме Батька,
     * стоит на месте и не двигается, но получает урон. Батёк ходит с обычной скоростью. Здесь только заявляем
     * поле на этот тик; весь остальной код (замороженные снаряды, зверьё, игроки) обрабатывает TimeStop.
     */
    private void tickCyberTimeStop(ServerLevel server) {
        TimeStop.noteEmitter(this);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide) {
            syncDecoyFlag();
        } else {
            // Медвежьи анимации: телеграф и разовые события приходят пакетами (см. handleEntityEvent).
            int tg = entityData.get(TELEGRAPH);
            if (tg != clientTelegraph) {
                clientTelegraph = tg;
                clientTelegraphStart = tickCount;
            }
            if (animId != 0 && tickCount - animStartTick > animDuration(animId) + 2) animId = 0;
        }
        if (!level().isClientSide || isDecoy()) return;
        int mode = sandMode();
        if (mode == 2) TimeStop.noteEmitter(this); // клиент должен знать о поле, чтобы остановить у себя замороженных
        if (mode == 0) return;
        if (tickCount % 2 == 0)
            level().addParticle(mode == 2 ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.END_ROD,
                getRandomX(0.7), getY() + random.nextDouble() * 3.2, getRandomZ(0.7), 0, 0.02, 0);
        if (mode == 1 && tickCount % 3 == 0)
            level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(0.9), getY() + random.nextDouble() * 3.0, getRandomZ(0.9), 0, 0, 0);
    }

    private void spawnAlgorithmBots(ServerLevel server, int maxCount) {
        int current = server.getEntitiesOfClass(NazarEntity.class, getBoundingBox().inflate(32), NazarEntity::isDecoy).size();
        int toSpawn = Math.max(0, maxCount - current);
        for (int n = 0; n < toSpawn; n++) {
            for (int attempt = 0; attempt < 10; attempt++) {
                int x = getBlockX() + getRandom().nextInt(9) - 4;
                int z = getBlockZ() + getRandom().nextInt(9) - 4;
                BlockPos pos = new BlockPos(x, getBlockY(), z);
                if (!server.isEmptyBlock(pos) || !server.isEmptyBlock(pos.above()) ||
                    !server.getBlockState(pos.below()).blocksMotion()) continue;
                NazarEntity bot = ModEntities.NAZAR.get().create(server);
                if (bot == null) return;
                bot.markDecoy();
                bot.setCustomName(Component.translatable("dfcraft.bot.name"));
                AttributeInstance hp = bot.getAttribute(Attributes.MAX_HEALTH);
                if (hp != null) hp.setBaseValue(12.0);
                AttributeInstance spd = bot.getAttribute(Attributes.MOVEMENT_SPEED);
                if (spd != null) spd.setBaseValue(0.36);
                AttributeInstance dmg = bot.getAttribute(Attributes.ATTACK_DAMAGE);
                if (dmg != null) dmg.setBaseValue(4.0);
                bot.setHealth(12.0f);
                // приманки — медвежата вдвое меньше; SCALE сам уменьшает и хитбокс, и модель
                AttributeInstance cub = bot.getAttribute(Attributes.SCALE);
                if (cub != null) cub.setBaseValue(0.55);
                bot.setGlowingTag(true);
                bot.moveTo(x + 0.5, pos.getY(), z + 0.5, getYRot(), 0);
                if (!server.noCollision(bot)) continue;
                server.addFreshEntity(bot);
                server.sendParticles(ParticleTypes.WITCH, x + 0.5, pos.getY() + 1.0, z + 0.5, 12, 0.25, 0.4, 0.25, 0.04);
                break;
            }
        }
    }

    private int shieldTicks;
    private static final int SHIELD_FAILSAFE_TICKS = 20 * 75;

    private void onStageChange(byte stage) {
        switch (stage) {
            case 1 -> {
                bar.setName(Component.translatable("dfcraft.boss.stage2"));
                bar.setColor(BossEvent.BossBarColor.YELLOW);
            }
            case 3 -> {
                bar.setName(Component.translatable("dfcraft.boss.stage4"));
                announce("☠ Стадия IV! Батёк теряет контроль — миномёт бьёт по шести кругам!");
            }
            default -> { }
        }
    }

    /** The shield relays used to be the only way to damage the boss; if nobody finds them the shield now burns out by itself. */
    private void tickShieldFailsafe(ServerLevel server, boolean second, boolean third) {
        boolean relayShield = second && screenMask() != 7;
        boolean coreShield = !relayShield && third && !finalScreen();
        if (!relayShield && !coreShield) { shieldTicks = 0; return; }
        if (shieldTicks == 0) {
            announce(relayShield
                ? "Щит! ЛКМ или ПКМ по трём светящимся реле (особняк, баня, сарай) — иначе они перегорят сами через ~75 с."
                : "Щит ядра! ЛКМ или ПКМ по ядру в центре беседки — иначе оно перегорит само через ~75 с.");
        }
        if (++shieldTicks < SHIELD_FAILSAFE_TICKS) return;
        shieldTicks = 0;
        if (!getPersistentData().contains(DfKeys.NAZAR_ORIGIN_X)) return;
        int ox = getPersistentData().getInt(DfKeys.NAZAR_ORIGIN_X);
        int oz = getPersistentData().getInt(DfKeys.NAZAR_ORIGIN_Z);
        if (relayShield) {
            setScreenMask(7);
            for (int[] r : NazarDachaBuilder.RELAYS)
                server.setBlockAndUpdate(new BlockPos(ox + r[0], r[1], oz + r[2]),
                    net.minecraft.world.level.block.Blocks.GRAY_CONCRETE.defaultBlockState());
            announce("Реле дачи перегорели от перегрузки — щит Батёка снят!");
        } else {
            setFinalScreen();
            server.setBlockAndUpdate(new BlockPos(ox + NazarDachaBuilder.FINAL_CORE[0], NazarDachaBuilder.FINAL_CORE[1],
                    oz + NazarDachaBuilder.FINAL_CORE[2]),
                net.minecraft.world.level.block.Blocks.GRAY_CONCRETE.defaultBlockState());
            announce("Ядро перегорело — последний щит Батёка снят!");
        }
        server.playSound(null, blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 1.0f, 0.8f);
    }

    /** Batyok sucks potassium out of every participant for the whole fight: the lower K+, the slower and weaker you are. */
    private void tickPotassiumDrain(ServerLevel server) {
        if (tickCount % 20 != 0) return;
        int stage = entityData.get(PHASE);
        int drain = 8 + stage * 4;
        for (ServerPlayer p : server.players()) {
            if (!participant(p)) continue;
            NutritionSystem.drainPotassium(p, drain);
            int mg = NutritionSystem.potassiumMg(DFcraft.state(p));
            double severity = NutritionSystem.lowPotassiumSeverity(mg);
            if (severity > 0.05) {
                int amp = severity > 0.66 ? 2 : severity > 0.33 ? 1 : 0;
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 60, amp, true, false, true));
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.WEAKNESS, 60, severity > 0.5 ? 1 : 0, true, false, true));
                if (severity > 0.5 && p.tickCount % 100 == 0)
                    p.displayClientMessage(Component.translatable("dfcraft.boss.potassium_drain"), true);
            }
            if (tickCount % 100 == 0) PhoneNetwork.sync(p);
        }
    }

    private boolean canHit(ServerPlayer attacker) {
        return attacker.isAlive() && !attacker.isSpectator() && (participant(attacker) || NazarArena.inside(attacker));
    }

    private boolean participant(ServerPlayer p) {
        var state = DFcraft.state(p);
        return p.isAlive() && !p.isSpectator() && state.getBoolean(DfKeys.NAZAR_ACTIVE) &&
            state.hasUUID(DfKeys.NAZAR_BOSS) && state.getUUID(DfKeys.NAZAR_BOSS).equals(getUUID());
    }

    private static final class ParticipantFireball extends SmallFireball {
        private final NazarEntity encounter;
        private ParticipantFireball(ServerLevel level, NazarEntity encounter, Vec3 direction) {
            super(level, encounter, direction);
            this.encounter = encounter;
        }
        @Override protected void onHitEntity(EntityHitResult result) {
            if (!(result.getEntity() instanceof ServerPlayer target) || !encounter.participant(target)) {
                discard();
                return;
            }
            super.onHitEntity(result);
        }
    }

    private void fireVolley(ServerLevel server, Player target, boolean overclock) {
        Vec3 start = new Vec3(getX(), getEyeY() - 0.35, getZ());
        Vec3 aim = target.getEyePosition().subtract(start).normalize();
        int count = entityData.get(PHASE) >= 3 ? 7 : overclock ? 5 : 3;
        double spread = overclock ? 0.14 : 0.12;
        for (int i = 0; i < count; i++) {
            double angle = (i - (count - 1) / 2.0) * spread;
            Vec3 direction = aim.yRot((float) angle).normalize();
            SmallFireball projectile = new ParticipantFireball(server, this, direction);
            projectile.setPos(start.x + direction.x * 0.9, start.y, start.z + direction.z * 0.9);
            server.addFreshEntity(projectile);
        }
        playAnim(EVT_VOLLEY);
        server.playSound(null, blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.0f, overclock ? 1.05f : 0.8f);
    }

    private void shootLaser(ServerLevel server, Vec3 aimPos) {
        Vec3 center = new Vec3(getX(), getEyeY() - 0.15, getZ());
        Vec3 forward = aimPos.subtract(center).normalize();
        Vec3 side = new Vec3(-forward.z, 0, forward.x).normalize().scale(0.24);
        for (int eye = -1; eye <= 1; eye += 2) {
            Vec3 from = center.add(side.scale(eye));
            Vec3 direction = aimPos.subtract(from).normalize();
            Vec3 end = from.add(direction.scale(32));
            var hit = server.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            Vec3 stopped = hit.getLocation();
            double length = from.distanceTo(stopped);
            for (double d = 0; d < length; d += 0.28) {
                Vec3 point = from.add(direction.scale(d));
                server.sendParticles(LASER, point.x, point.y, point.z, 1, 0, 0, 0, 0);
            }
            for (ServerPlayer player : server.players()) {
                if (!participant(player)) continue;
                var collision = player.getBoundingBox().inflate(0.15).clip(from, stopped);
                if (collision.isPresent()) player.hurt(server.damageSources().mobAttack(this), 8.5f);
            }
        }
        playAnim(EVT_LASER_FIRE);
        server.playSound(null, blockPosition(), SoundEvents.GUARDIAN_ATTACK, SoundSource.HOSTILE, 1.2f, 0.7f);
    }

    private void drawShieldTethers(ServerLevel server) {
        if (!getPersistentData().contains(DfKeys.NAZAR_ORIGIN_X)) return;
        int ox = getPersistentData().getInt(DfKeys.NAZAR_ORIGIN_X);
        int oz = getPersistentData().getInt(DfKeys.NAZAR_ORIGIN_Z);
        Vec3 bossMid = new Vec3(getX(), getY() + 1.8, getZ());
        float hp = getHealth(), max = getMaxHealth();
        if (hp <= max * 2f / 3f && screenMask() != 7) {
            int[][] screens = NazarDachaBuilder.RELAYS;
            for (int i = 0; i < screens.length; i++) {
                if ((screenMask() & (1 << i)) != 0) continue;
                Vec3 lamp = new Vec3(ox + screens[i][0] + 0.5, screens[i][1] + 0.6, oz + screens[i][2] + 0.5);
                drawParticleBeam(server, lamp, bossMid, SHIELD_TETHER, 0.55);
            }
        } else if (hp <= max / 3f && !finalScreen()) {
            Vec3 centerCrystal = new Vec3(ox + NazarDachaBuilder.FINAL_CORE[0] + 0.5,
                NazarDachaBuilder.FINAL_CORE[1] + 0.8, oz + NazarDachaBuilder.FINAL_CORE[2] + 0.5);
            drawParticleBeam(server, centerCrystal, bossMid, SHIELD_TETHER, 0.45);
        }
    }

    private static void drawParticleBeam(ServerLevel server, Vec3 from, Vec3 to, DustParticleOptions opt, double step) {
        Vec3 delta = to.subtract(from);
        double len = delta.length();
        if (len < 0.2) return;
        Vec3 dir = delta.scale(1.0 / len);
        for (double d = 0; d < len; d += step) {
            Vec3 pt = from.add(dir.scale(d));
            server.sendParticles(opt, pt.x, pt.y, pt.z, 1, 0, 0, 0, 0);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (isDecoy()) {
            if (level() instanceof ServerLevel && tickCount >= 400) discard();
            return;
        }
        if (getCustomName() == null || !getCustomName().getString().contains("Батёк"))
            setCustomName(Component.translatable("dfcraft.boss.name"));
        if (!(level() instanceof ServerLevel server)) return;

        if (overclockBurstTicks > 0) overclockBurstTicks--;
        bar.setProgress(Math.clamp(getHealth() / getMaxHealth(), 0f, 1f));

        float max = getMaxHealth(), hp = getHealth();
        boolean second = hp <= max * 2f / 3f;
        boolean overclock = hp <= max * 0.5f;
        boolean third = hp <= max / 3f;
        byte phaseByte = (byte) (third ? 3 : overclock ? 2 : second ? 1 : 0);
        if (entityData.get(PHASE) != phaseByte) {
            entityData.set(PHASE, phaseByte);
            onStageChange(phaseByte);
        }
        tickShieldFailsafe(server, second, third);
        tickPotassiumDrain(server);
        tickSandevistan(server, third);

        if (second && !getPersistentData().getBoolean(DfKeys.NAZAR_WARNED_SECOND)) {
            getPersistentData().putBoolean(DfKeys.NAZAR_WARNED_SECOND, true);
            setGlowingTag(true);
            announce("Батёк защищён экранами! Отключите три светящихся блока по краям зала.");
        }
        if (overclock && !getPersistentData().getBoolean(DfKeys.NAZAR_OVERCLOCKED)) {
            getPersistentData().putBoolean(DfKeys.NAZAR_OVERCLOCKED, true);
            overclockBurstTicks = 20;
            AttributeInstance spd = getAttribute(Attributes.MOVEMENT_SPEED);
            if (spd != null) spd.setBaseValue(0.35);
            bar.setColor(BossEvent.BossBarColor.RED);
            bar.setOverlay(BossEvent.BossBarOverlay.NOTCHED_10);
            bar.setName(Component.translatable("dfcraft.boss.stage3"));
            server.sendParticles(ParticleTypes.DRAGON_BREATH, getX(), getY() + 1.5, getZ(), 48, 2.2, 1.2, 2.2, 0.08);
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.5, getZ(), 36, 1.8, 1.0, 1.8, 0.25);
            server.playSound(null, blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.75f, 1.15f);
            announce("⚡ БАТЁК ВОШЁЛ В РЕЖИМ ПЕРЕГРУЗКИ (50% HP)! Новые атаки: Теневой рывок и Ударная волна!");
        }
        if (third && screenMask() == 7 && !getPersistentData().getBoolean(DfKeys.NAZAR_WARNED_THIRD)) {
            getPersistentData().putBoolean(DfKeys.NAZAR_WARNED_THIRD, true);
            announce("Последний щит! Отключите фиолетовый экран в центре зала.");
        }

        if (tickCount % 10 == 0) drawShieldTethers(server);
        if (second && tickCount % (overclock ? 180 : 240) == 0) {
            spawnAlgorithmBots(server, overclock ? 3 : 2);
        }
    }

    /** 3-hit melee combo with a sweeping knockback finisher on the third strike. */
    private static final class BatyokMeleeComboGoal extends MeleeAttackGoal {
        private final NazarEntity boss;
        private static final int SMASH_WINDUP_TICKS = 7;
        private static final double SMASH_REACH = 4.4;
        private int comboStep;
        private int smashDelay;
        private LivingEntity smashTarget;

        BatyokMeleeComboGoal(NazarEntity boss) {
            super(boss, 1.08, false);
            this.boss = boss;
        }

        @Override
        public boolean canUse() {
            return !boss.isTelegraphing() && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return !boss.isTelegraphing() && super.canContinueToUse();
        }

        @Override
        public void stop() {
            super.stop();
            smashDelay = 0;
            smashTarget = null;
        }

        @Override
        public void tick() {
            super.tick();
            // Тяжёлый удар приходит не сразу, а когда лапы долетели до земли (анимация SMASH) —
            // от него можно отскочить.
            if (smashDelay > 0 && --smashDelay == 0) {
                LivingEntity victim = smashTarget;
                smashTarget = null;
                if (victim != null && victim.isAlive() && boss.level() instanceof ServerLevel server
                        && boss.distanceToSqr(victim) <= SMASH_REACH * SMASH_REACH) {
                    victim.hurt(server.damageSources().mobAttack(boss), 11.5f);
                    victim.knockback(1.1, boss.getX() - victim.getX(), boss.getZ() - victim.getZ());
                    server.sendParticles(ParticleTypes.SWEEP_ATTACK, victim.getX(), victim.getY() + 1.0, victim.getZ(), 2, 0.3, 0.2, 0.3, 0);
                    server.sendParticles(ParticleTypes.CLOUD, boss.getX(), boss.getY() + 0.1, boss.getZ(), 10, 1.2, 0.05, 1.2, 0.04);
                    server.playSound(null, boss.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.0f, 0.8f);
                    server.playSound(null, boss.blockPosition(), SoundEvents.RAVAGER_ATTACK, SoundSource.HOSTILE, 1.0f, 0.7f);
                }
            }
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target) {
            if (smashDelay > 0 || !canPerformAttack(target)) return;
            resetAttackCooldown();
            boss.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            comboStep = (comboStep + 1) % 3;
            if (comboStep == 0 && !boss.isDecoy()) {
                boss.playAnim(EVT_SMASH);
                boss.playSound(SoundEvents.POLAR_BEAR_WARNING, 1.4F, 0.7F);
                smashTarget = target;
                smashDelay = SMASH_WINDUP_TICKS;
            } else {
                boss.playAnim(comboStep == 1 ? EVT_JAB : EVT_HOOK);
                boss.doHurtTarget(target);
            }
        }
    }

    /** Orchestrates rotating telegraphed boss abilities: Laser, AoE Slam, Shadow Dash, and Fireball Barrage. */
    private static final class BatyokAbilityGoal extends Goal {
        private final NazarEntity boss;
        private int cooldownTicks = 50;
        private int activeMode; // 0=none, 1=laser, 2=aoe_slam, 3=shadow_dash, 4=mortar_zones
        private int chargeTicks;
        private Vec3 lockedAim;
        private Vec3[] mortarTargets;
        private int nextPattern;

        BatyokAbilityGoal(NazarEntity boss) {
            this.boss = boss;
            // LOOK-флаг с приоритетом 1 блокировал ближнюю атаку (MeleeAttackGoal, приоритет 2).
            setFlags(EnumSet.noneOf(Goal.Flag.class));
        }

        @Override
        public boolean canUse() {
            if (boss.isDecoy()) return false;
            return boss.getTarget() instanceof ServerPlayer sp && boss.participant(sp);
        }

        @Override
        public void tick() {
            if (!(boss.level() instanceof ServerLevel server)) return;
            if (!(boss.getTarget() instanceof ServerPlayer target) || !boss.participant(target)) {
                resetCharge();
                return;
            }
            boss.getLookControl().setLookAt(target, 30.0f, 30.0f);

            if (activeMode == 0) {
                if (--cooldownTicks > 0) return;
                boolean overclock = boss.isOverclocked();
                int pattern = nextPattern % (overclock ? 5 : 4);
                nextPattern++;
                switch (pattern) {
                    case 0 -> {
                        if (!boss.hasLineOfSight(target)) { cooldownTicks = 20; return; }
                        activeMode = 1;
                        chargeTicks = 25;
                        lockedAim = target.getEyePosition();
                        boss.entityData.set(TELEGRAPH, (byte) 1);
                        boss.announce("👁 Батёк наводит лазер! Уклонитесь!");
                        server.playSound(null, boss.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 1.0f, 0.65f);
                    }
                    case 1 -> {
                        activeMode = 2;
                        chargeTicks = 24;
                        boss.entityData.set(TELEGRAPH, (byte) 2);
                        boss.getNavigation().stop();
                        boss.setDeltaMovement(0.0, 0.36, 0.0);
                        boss.announce("💥 Батёк готовит ударную волну — отойдите на 6 блоков!");
                        server.playSound(null, boss.blockPosition(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.HOSTILE, 1.2f, 0.6f);
                        server.playSound(null, boss.blockPosition(), SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.4f, 0.8f);
                    }
                    case 2 -> {
                        if (boss.hasLineOfSight(target)) boss.fireVolley(server, target, overclock);
                        cooldownTicks = overclock ? 48 : 65;
                    }
                    case 3 -> {
                        activeMode = 4;
                        chargeTicks = 28;
                        mortarTargets = new Vec3[boss.entityData.get(PHASE) >= 3 ? 6 : 3];
                        for (int m = 0; m < mortarTargets.length; m++) {
                            double ang = boss.getRandom().nextDouble() * Math.PI * 2.0;
                            double r = m == 0 ? 0.0 : 3.0 + boss.getRandom().nextDouble() * 3.0;
                            mortarTargets[m] = new Vec3(target.getX() + Math.cos(ang) * r,
                                target.getY() + 0.1, target.getZ() + Math.sin(ang) * r);
                        }
                        boss.entityData.set(TELEGRAPH, (byte) 4);
                        boss.announce("🎯 Батёк закидывает дачные петарды! Выйдите из фиолетовых кругов!");
                        server.playSound(null, boss.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 0.9f, 1.4f);
                    }
                    case 4 -> {
                        activeMode = 3;
                        chargeTicks = 14;
                        lockedAim = target.position();
                        boss.entityData.set(TELEGRAPH, (byte) 3);
                        boss.announce("⚡ Теневой рывок Батёка!");
                        server.playSound(null, boss.blockPosition(), SoundEvents.ENDERMAN_STARE, SoundSource.HOSTILE, 0.8f, 1.3f);
                    }
                }
                return;
            }

            chargeTicks--;
            if (activeMode == 1) {
                if (chargeTicks > 8) lockedAim = target.getEyePosition();
                if (lockedAim != null && chargeTicks % 3 == 0) {
                    Vec3 eye = new Vec3(boss.getX(), boss.getEyeY() - 0.15, boss.getZ());
                    drawParticleBeam(server, eye, lockedAim, WARNING_RING, 1.2);
                }
                if (chargeTicks <= 0 && lockedAim != null) {
                    boss.shootLaser(server, lockedAim);
                    resetCharge();
                    cooldownTicks = boss.isOverclocked() ? 45 : 65;
                }
            } else if (activeMode == 2) {
                boss.getNavigation().stop();
                if (chargeTicks % 4 == 0) {
                    double r = 5.5 * (1.0 - chargeTicks / 24.0);
                    for (int i = 0; i < 18; i++) {
                        double ang = Math.PI * 2.0 * i / 18.0;
                        server.sendParticles(WARNING_RING, boss.getX() + Math.cos(ang) * r,
                            boss.getY() + 0.15, boss.getZ() + Math.sin(ang) * r, 1, 0, 0, 0, 0);
                    }
                }
                if (chargeTicks <= 0) {
                    boss.playAnim(EVT_SLAM_LAND);
                    server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, boss.getX(), boss.getY() + 0.3, boss.getZ(), 1, 0, 0, 0, 0);
                    server.sendParticles(ParticleTypes.ELECTRIC_SPARK, boss.getX(), boss.getY() + 0.4, boss.getZ(), 32, 2.5, 0.4, 2.5, 0.25);
                    server.playSound(null, boss.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.0f, 0.9f);
                    for (ServerPlayer p : server.players()) {
                        if (!boss.participant(p) || p.distanceToSqr(boss) > 5.5 * 5.5) continue;
                        p.hurt(server.damageSources().mobAttack(boss), 7.5f);
                        p.knockback(1.2, boss.getX() - p.getX(), boss.getZ() - p.getZ());
                    }
                    resetCharge();
                    cooldownTicks = boss.isOverclocked() ? 50 : 75;
                }
            } else if (activeMode == 3) {
                server.sendParticles(ParticleTypes.PORTAL, boss.getX(), boss.getY() + 1.2, boss.getZ(), 10, 0.3, 0.5, 0.3, 0.1);
                if (chargeTicks <= 0) {
                    Vec3 behind = target.position().subtract(target.getLookAngle().normalize().scale(2.2));
                    BlockPos dest = BlockPos.containing(behind.x, target.getY(), behind.z);
                    if (server.isEmptyBlock(dest) && server.isEmptyBlock(dest.above()) && server.isEmptyBlock(dest.above(2))) {
                        boss.teleportTo(dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5);
                        server.playSound(null, boss.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0f, 0.9f);
                    }
                    boss.playAnim(EVT_DASH_STRIKE);
                    if (boss.distanceToSqr(target) <= 4.2 * 4.2) {
                        target.hurt(server.damageSources().mobAttack(boss), 8.5f);
                        server.sendParticles(ParticleTypes.SWEEP_ATTACK, target.getX(), target.getY() + 1.0, target.getZ(), 3, 0.3, 0.2, 0.3, 0);
                    }
                    resetCharge();
                    cooldownTicks = 45;
                }
            } else if (activeMode == 4 && mortarTargets != null) {
                if (chargeTicks % 4 == 0) {
                    for (Vec3 zone : mortarTargets) {
                        for (int i = 0; i < 14; i++) {
                            double ang = Math.PI * 2.0 * i / 14.0;
                            server.sendParticles(WARNING_RING, zone.x + Math.cos(ang) * 2.6,
                                zone.y, zone.z + Math.sin(ang) * 2.6, 1, 0, 0, 0, 0);
                        }
                    }
                }
                if (chargeTicks <= 0) {
                    boss.playAnim(EVT_MORTAR_FIRE);
                    server.sendParticles(ParticleTypes.LARGE_SMOKE, boss.getX(), boss.getY() + 2.2, boss.getZ(), 14, 0.5, 0.2, 0.5, 0.02);
                    for (Vec3 zone : mortarTargets) {
                        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, zone.x, zone.y + 0.3, zone.z, 1, 0, 0, 0, 0);
                        server.playSound(null, BlockPos.containing(zone), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 0.85f, 1.1f);
                        for (ServerPlayer p : server.players()) {
                            if (boss.participant(p) && p.position().distanceToSqr(zone) <= 2.8 * 2.8) {
                                p.hurt(server.damageSources().mobAttack(boss), 7.0f);
                            }
                        }
                    }
                    resetCharge();
                    cooldownTicks = boss.isOverclocked() ? 45 : 60;
                }
            }
        }

        private void resetCharge() {
            activeMode = 0;
            chargeTicks = 0;
            lockedAim = null;
            boss.entityData.set(TELEGRAPH, (byte) 0);
        }
    }
}
