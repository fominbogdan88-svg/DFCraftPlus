package ru.dfcraft;

import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTickRateManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingKnockBackEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Настоящая остановка времени Сандевистана.
 *
 * <h3>Модель</h3>
 * <ul>
 *   <li><b>Эмиттер</b> — тот, кто «двигает» время: игрок с эффектом «Сандевистан» или Батёк в режиме
 *       кибер-импланта. Вокруг каждого эмиттера — сфера {@link #RADIUS}.</li>
 *   <li><b>Заморожен</b> любой, кто попал в сферу хотя бы одного эмиттера и сам не является эмиттером
 *       (или не освобождён: транспорт с эмиттером, снаряд эмиттера, Батёк-босс, наблюдатель, умирающий).
 *       Замороженный вообще не тикает: ни ИИ, ни движения, ни гравитации, ни таймеров. Урон он получает,
 *       но отбрасывания нет.</li>
 *   <li><b>Сессия</b> — первый, кто включил Сандевистан, владеет полем. Тот, кто включил его внутри чужого поля,
 *       входит в сессию как участник: оба бегают в остановленном времени, но лимит у участника не больше остатка
 *       у владельца, а когда у владельца всё закончилось — время возвращается для всех.</li>
 * </ul>
 *
 * <h3>Как замораживаем</h3>
 * <ul>
 *   <li>Все не-игроки: {@link TickRateManager#isEntityFrozen} (ваниль пропускает tick() сущности целиком — так
 *       работает /tick freeze). Подменяем менеджер на сервере и в ClientLevel на наследника.</li>
 *   <li>Любой LivingEntity (в т.ч. игроки): отмена {@code LivingTickEvent} — запасной путь, если подмена менеджера
 *       не удалась, и единственный для игроков (ваниль их не замораживает).</li>
 *   <li>Игроки: сервер вешает скрытый маркер-эффект {@code time_frozen}, клиент по нему останавливает
 *       локальный tick, ввод и взаимодействие — так сервер и клиент всегда согласны.</li>
 * </ul>
 */
public final class TimeStop {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Радиус остановленного времени вокруг каждого эмиттера. */
    public static final double RADIUS = 40.0;
    /** Урон Батька по замороженному игроку (он не может увернуться) — множитель. */
    public static final float BOSS_VS_FROZEN_DAMAGE = 0.5F;

    private TimeStop() {
    }

    // ---------------------------------------------------------------- эмиттеры

    private static final class Cache {
        long tick = Long.MIN_VALUE;
        final List<Entity> list = new ArrayList<>();
    }

    private static final Map<Level, Cache> SERVER_CACHE = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Level, Cache> CLIENT_CACHE = Collections.synchronizedMap(new WeakHashMap<>());
    /** Эмиттеры не-игроки (Батёк): сущность -> игровое время последней отметки. Валидна 3 тика. */
    private static final Map<Entity, Long> EXTRA = Collections.synchronizedMap(new WeakHashMap<>());

    /** Сущность сама заявляет, что в этот тик она эмиттер (Батёк в кибер-режиме). Вызывать каждый тик. */
    public static void noteEmitter(Entity entity) {
        EXTRA.put(entity, entity.level().getGameTime());
    }

    private static boolean sandUser(Entity e) {
        return e instanceof LivingEntity le && le.isAlive() && !(le instanceof Player p && p.isSpectator())
                && SandevistanService.hasSand(le);
    }

    /** Все эмиттеры уровня на этот тик (кэш по игровому времени). Не изменять. */
    public static List<Entity> emitters(Level level) {
        Map<Level, Cache> map = level.isClientSide() ? CLIENT_CACHE : SERVER_CACHE;
        Cache cache = map.computeIfAbsent(level, l -> new Cache());
        long now = level.getGameTime();
        if (cache.tick == now) {
            return cache.list;
        }
        cache.tick = now;
        cache.list.clear();
        for (Player p : level.players()) {
            if (sandUser(p)) {
                cache.list.add(p);
            }
        }
        synchronized (EXTRA) {
            for (Map.Entry<Entity, Long> entry : EXTRA.entrySet()) {
                Entity e = entry.getKey();
                if (e != null && e.level() == level && e.isAlive() && now - entry.getValue() <= 3L
                        && (!(e instanceof NazarEntity boss) || boss.sandMode() == 2)) {
                    cache.list.add(e);
                }
            }
        }
        return cache.list;
    }

    public static boolean isEmitter(Entity e) {
        return e != null && emitters(e.level()).contains(e);
    }

    // ---------------------------------------------------------------- заморозка

    /** Свободен ли от остановки времени (эмиттер, его транспорт/снаряд, босс, наблюдатель, умирающий). */
    private static boolean isExempt(Entity e, List<Entity> emitters) {
        if (emitters.contains(e)) {
            return true;
        }
        if (e instanceof Player p && p.isSpectator()) {
            return true;
        }
        if (e instanceof LivingEntity le && le.isDeadOrDying()) {
            return true; // анимация смерти должна доиграть, иначе труп повиснет навсегда
        }
        if (e instanceof NazarEntity boss && boss.isTimeImmune()) {
            return true;
        }
        if (e instanceof TraceableEntity t && t.getOwner() != null && emitters.contains(t.getOwner())) {
            return true; // стрелы, зелья, динамит и т.п. эмиттера летят в его времени
        }
        return carriesEmitter(e, emitters) || ridesEmitter(e, emitters);
    }

    private static boolean carriesEmitter(Entity e, List<Entity> emitters) {
        for (Entity passenger : e.getPassengers()) {
            if (emitters.contains(passenger) || carriesEmitter(passenger, emitters)) {
                return true;
            }
        }
        return false;
    }

    private static boolean ridesEmitter(Entity e, List<Entity> emitters) {
        for (Entity v = e.getVehicle(); v != null; v = v.getVehicle()) {
            if (emitters.contains(v)) {
                return true;
            }
        }
        return false;
    }

    /** Чистая геометрия: попадает ли сущность под остановку времени прямо сейчас. */
    public static boolean shouldFreeze(Entity e) {
        if (e == null || e.isRemoved()) {
            return false;
        }
        List<Entity> emitters = emitters(e.level());
        if (emitters.isEmpty() || isExempt(e, emitters)) {
            return false;
        }
        double r2 = RADIUS * RADIUS;
        for (Entity m : emitters) {
            if (m.level() == e.level() && m.distanceToSqr(e) <= r2) {
                return true;
            }
        }
        return false;
    }

    /**
     * Замороженность «как её видят обе стороны». Для игроков — по маркеру-эффекту, который выставляет сервер
     * (так клиент точно знает, что его локальный игрок остановлен); для остальных — по геометрии.
     */
    public static boolean isFrozen(Entity e) {
        if (e == null) {
            return false;
        }
        if (e instanceof Player p) {
            return !p.isSpectator() && p.hasEffect(SandevistanService.frozen());
        }
        return shouldFreeze(e);
    }

    // ---------------------------------------------------------------- сессии (лимит у того, кто включил первым)

    private static final Map<UUID, UUID> OWNER = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> STARTED = new ConcurrentHashMap<>();

    /** Зарегистрировать участника сессии. owner == null или owner == member — member сам владелец поля. */
    public static void begin(Entity member, Entity owner) {
        UUID id = member.getUUID();
        OWNER.put(id, owner == null ? id : owner.getUUID());
        if (owner == null || owner == member) {
            STARTED.put(id, member.level().getGameTime());
        }
    }

    /** Для эмиттера без записи о сессии (например, после перезапуска сервера): он владелец собственного поля. */
    public static void beginIfMissing(Entity member) {
        UUID id = member.getUUID();
        if (OWNER.putIfAbsent(id, id) == null) {
            STARTED.putIfAbsent(id, member.level().getGameTime());
        }
    }

    public static void forget(Entity member) {
        OWNER.remove(member.getUUID());
        STARTED.remove(member.getUUID());
    }

    public static boolean isParticipant(Entity member) {
        UUID owner = OWNER.get(member.getUUID());
        return owner != null && !owner.equals(member.getUUID());
    }

    /** Владелец сессии участника; сам участник, если он владелец; null — владельца уже нет. */
    public static Entity ownerOf(ServerLevel level, Entity member) {
        UUID ownerId = OWNER.get(member.getUUID());
        if (ownerId == null || ownerId.equals(member.getUUID())) {
            return member;
        }
        Entity owner = level.getEntity(ownerId);
        return owner != null && emitters(level).contains(owner) ? owner : null;
    }

    /** Остаток времени у эмиттера (тики). */
    public static int remaining(Entity e) {
        if (e instanceof NazarEntity boss) {
            return boss.timeStopRemaining();
        }
        if (e instanceof LivingEntity le) {
            MobEffectInstance effect = le.getEffect(SandevistanService.sand());
            return effect == null ? 0 : effect.getDuration();
        }
        return 0;
    }

    /** Если newcomer включается внутри чужого поля — владелец самой старой сессии, иначе null. */
    public static Entity findSessionOwner(ServerLevel level, Entity newcomer) {
        Entity best = null;
        long bestStart = Long.MAX_VALUE;
        double r2 = RADIUS * RADIUS;
        for (Entity m : emitters(level)) {
            if (m == newcomer || m.distanceToSqr(newcomer) > r2) {
                continue;
            }
            Entity owner = ownerOf(level, m);
            if (owner == null) {
                owner = m;
            }
            long started = STARTED.getOrDefault(owner.getUUID(), Long.MAX_VALUE - 1);
            if (best == null || started < bestStart) {
                best = owner;
                bestStart = started;
            }
        }
        return best;
    }

    // ---------------------------------------------------------------- замена менеджера тиков

    /** Менеджер тиков сервера: ваниль + «остановка времени» (не-игроки). */
    public static final class ServerRates extends ServerTickRateManager {
        public ServerRates(MinecraftServer server) {
            super(server);
        }

        @Override
        public boolean isEntityFrozen(Entity entity) {
            return super.isEntityFrozen(entity) || (!(entity instanceof Player) && shouldFreeze(entity));
        }
    }

    /** То же для ClientLevel. */
    public static final class ClientRates extends TickRateManager {
        @Override
        public boolean isEntityFrozen(Entity entity) {
            return super.isEntityFrozen(entity) || (!(entity instanceof Player) && shouldFreeze(entity));
        }
    }

    /** Подмена final-поля по ТИПУ (а не по имени) — не зависит от маппингов. */
    private static boolean swapField(Object target, Class<?> owner, Class<?> exactType, Object value) {
        try {
            for (Field f : owner.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || f.getType() != exactType) {
                    continue;
                }
                f.setAccessible(true);
                f.set(target, value);
                return true;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.error("DFcraft: time stop could not swap tick rate manager in {}.", owner.getName(), e);
        }
        return false;
    }

    private static final Map<Level, Boolean> CLIENT_TRIED = Collections.synchronizedMap(new WeakHashMap<>());

    /** Клиент: вызывается каждый тик; один раз на уровень заменяет менеджер ClientLevel. */
    public static void ensureClientManager(Level level) {
        if (level == null || !level.isClientSide() || level.tickRateManager() instanceof ClientRates
                || CLIENT_TRIED.put(level, Boolean.TRUE) != null) {
            return;
        }
        TickRateManager old = level.tickRateManager();
        ClientRates fresh = new ClientRates();
        fresh.setTickRate(old.tickrate());
        fresh.setFrozen(old.isFrozen());
        fresh.setFrozenTicksToRun(old.frozenTicksToRun());
        if (!swapField(level, level.getClass(), TickRateManager.class, fresh)) {
            LOGGER.warn("DFcraft: client tick manager not replaced; non-living entities will not freeze on the client.");
        }
    }

    // ---------------------------------------------------------------- события (обе стороны)

    @Mod.EventBusSubscriber(modid = DFcraft.ID)
    public static final class Events {
        private Events() {
        }

        @SubscribeEvent
        public static void onServerAboutToStart(ServerAboutToStartEvent event) {
            MinecraftServer server = event.getServer();
            if (!swapField(server, MinecraftServer.class, ServerTickRateManager.class, new ServerRates(server))) {
                LOGGER.warn("DFcraft: server tick manager not replaced; only living entities will freeze.");
            }
        }

        /** Полная остановка tick() живых существ: ИИ, движение, гравитация, горение, эффекты, таймеры. */
        @SubscribeEvent
        public static void onLivingTick(LivingEvent.LivingTickEvent event) {
            if (isFrozen(event.getEntity())) {
                event.setCanceled(true);
            }
        }

        /** Урон замороженный получает, но отбрасывания «во времени» нет. */
        @SubscribeEvent
        public static void onKnockBack(LivingKnockBackEvent event) {
            if (isFrozen(event.getEntity())) {
                event.setStrength(0.0F);
                event.setCanceled(true);
            }
        }

        /** Батёк бьёт замороженного игрока слабее — тот не может ни увернуться, ни блокировать. */
        @SubscribeEvent
        public static void onHurt(LivingHurtEvent event) {
            if (event.getEntity() instanceof ServerPlayer victim && isFrozen(victim)
                    && event.getSource().getEntity() instanceof NazarEntity) {
                event.setAmount(event.getAmount() * BOSS_VS_FROZEN_DAMAGE);
            }
        }

        // Замороженный игрок не может действовать (но может смотреть по сторонам и нажать V, чтобы войти в сессию).
        private static void block(Player player, Event event) {
            if (player != null && isFrozen(player) && event.isCancelable()) {
                event.setCanceled(true);
            }
        }

        @SubscribeEvent
        public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
            if (isFrozen(event.getEntity())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.FAIL);
            }
        }

        @SubscribeEvent
        public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
            if (isFrozen(event.getEntity())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.FAIL);
            }
        }

        @SubscribeEvent
        public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
            if (isFrozen(event.getEntity())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.FAIL);
            }
        }

        @SubscribeEvent
        public static void onEntityInteractSpecific(PlayerInteractEvent.EntityInteractSpecific event) {
            if (isFrozen(event.getEntity())) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.FAIL);
            }
        }

        @SubscribeEvent
        public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
            block(event.getEntity(), event);
        }

        @SubscribeEvent
        public static void onAttack(AttackEntityEvent event) {
            block(event.getEntity(), event);
        }

        @SubscribeEvent
        public static void onBreak(BlockEvent.BreakEvent event) {
            block(event.getPlayer(), event);
        }

        @SubscribeEvent
        public static void onUseItem(LivingEntityUseItemEvent.Start event) {
            if (event.getEntity() instanceof Player p) {
                block(p, event);
            }
        }

        @SubscribeEvent
        public static void onToss(ItemTossEvent event) {
            block(event.getPlayer(), event);
        }

        @SubscribeEvent
        public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
            forget(event.getEntity());
        }

        // -------- сервер: маркеры, окончание сессий, «замороженные» таймеры урона --------
        @SubscribeEvent
        public static void onLevelTick(TickEvent.LevelTickEvent.Post event) {
            if (event.level instanceof ServerLevel level) {
                serverPass(level);
            }
        }
    }

    private static void serverPass(ServerLevel level) {
        List<Entity> emitters = emitters(level);

        // 1. Маркер «время остановлено» на игроках.
        for (ServerPlayer p : level.players()) {
            boolean should = !emitters.isEmpty() && shouldFreeze(p);
            MobEffectInstance cur = p.getEffect(SandevistanService.frozen());
            if (should) {
                if (cur == null || cur.getDuration() < 4) {
                    p.addEffect(new MobEffectInstance(SandevistanService.frozen(), 10, 0, false, false, false));
                }
                if (p.invulnerableTime > 0) {
                    p.invulnerableTime--; // кадры неуязвимости идут в реальном времени, хотя сам tick() игрока отменён
                }
            } else if (cur != null) {
                p.removeEffect(SandevistanService.frozen());
            }
        }
        if (emitters.isEmpty()) {
            return;
        }

        // 2. Участники чужого поля: лимит не больше остатка владельца; владелец закончил — время возвращается.
        for (Entity m : new ArrayList<>(emitters)) {
            if (!(m instanceof ServerPlayer sp) || !isParticipant(sp)) {
                continue;
            }
            Entity owner = ownerOf(level, sp);
            int rem = owner == null ? 0 : remaining(owner);
            if (rem <= 0) {
                SandevistanService.expire(sp);
                continue;
            }
            MobEffectInstance cur = sp.getEffect(SandevistanService.sand());
            if (cur != null && cur.getDuration() > rem) {
                sp.removeEffect(SandevistanService.sand());
                sp.addEffect(new MobEffectInstance(SandevistanService.sand(), rem, 0, false, false, true));
            }
        }

        // 3. Замороженные существа: удары должны проходить КАЖДЫЙ, а не раз в 10 тиков (их tick() не идёт,
        //    значит, и «кадры неуязвимости» сами не тают).
        Set<LivingEntity> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Entity m : emitters) {
            seen.addAll(level.getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(RADIUS),
                    x -> !(x instanceof Player)));
        }
        for (LivingEntity le : seen) {
            if (shouldFreeze(le)) {
                le.invulnerableTime = 0;
                if (le.hurtTime > 0) {
                    le.hurtTime--;
                }
            }
        }
    }
}
