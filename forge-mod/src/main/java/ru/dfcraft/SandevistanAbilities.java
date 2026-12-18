package ru.dfcraft;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Способности Сандевистана, добавленные поверх SandevistanService (серверная часть):
 *
 *  1. Дилатация времени — все живые существа (мобы: пропуск 3 тиков из 4; игроки: эффект time_drag) и снаряды
 *                         не-пользователей в радиусе замедляются. Пользователи Сандевистана друг для друга иммунны.
 *  2. Нейроразгон       — скорость/атака/шаг/падение (уже в SandevistanService — не дублируем).
 *  3. Кинетический удар — ближний урон растёт со скоростью владельца (до +60 %).
 *  4. Жатва             — каждое убийство во время активации продлевает эффект на 2 с (максимум 16 с остатка).
 *  5. Послеобразы       — клиентская часть (client/SandevistanAfterimages).
 *  6. Перегрузка        — «жар»: чем чаще включаешь, тем тяжелее откат (тошнота, потом урон).
 *                         Жар сбрасывается через 5 минут без использования.
 *
 * Регистрация: MinecraftForge.EVENT_BUS.register(new SandevistanAbilities());  (см. install_kit.py)
 */
public final class SandevistanAbilities {
    // ===== Баланс — меняйте здесь =====
    public static final double FIELD_RADIUS = SandevistanService.TIME_FIELD_RADIUS;
    /** Мобы в поле выполняют только 1 тик из N (N=4 -> 25 % скорости ИИ, движения и атак). Игроков так не замедлить — см. SandevistanService.TIME_DRAG. */
    public static final int TIME_DILATION = 4;
    public static final int WEAKNESS_AMPLIFIER = 2;           // Слабость III (как было)
    public static final double PROJECTILE_MAX_SPEED = 0.35;   // блоков/тик у чужих снарядов
    public static final double KINETIC_PER_SPEED = 1.5;       // бонус = скорость(бл/тик) * 1.5
    public static final double KINETIC_MAX_BONUS = 0.60;      // не больше +60 %
    public static final int KILL_EXTEND_TICKS = 40;           // +2 с за убийство
    public static final int MAX_REMAINING_TICKS = 20 * 16;    // потолок остатка
    public static final int HEAT_RESET_TICKS = 20 * 60 * 5;   // 5 минут
    public static final int HEAT_NAUSEA_AT = 3;               // с 3-й активации подряд — тошнота
    public static final int HEAT_DAMAGE_AT = 4;               // с 4-й — урон при откате

    private static final String WAS_ON = "sandWasOn";
    private static final String HEAT = "sandHeat";
    private static final String HEAT_LAST = "sandHeatLast";

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent.Post event) {
        if (!(event.player instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel lvl)) {
            return;
        }
        CompoundTag s = player.getPersistentData();
        boolean on = SandevistanService.hasSand(player);
        boolean was = s.getBoolean(WAS_ON);
        long now = lvl.getGameTime();
        if (on != was) {
            s.putBoolean(WAS_ON, on);
            if (on) {
                onStart(player, s, now);
            } else {
                onStop(player, s);
            }
        }
        if (!on) {
            return;
        }
        // Снаряды режем каждый тик: иначе свежая стрела успевает пролететь 3 блока до проверки.
        capProjectiles(player, lvl);
        if (player.tickCount % 4 == 0) {
            dragLiving(player, lvl);
        }
    }

    // ---------- 1. Дилатация времени ----------
    /** Все, кроме пользователей Сандевистана (любого, не только владельца поля) — наравне друг с другом. */
    private static boolean isFieldImmune(LivingEntity e) {
        return SandevistanService.hasSand(e) || (e instanceof ServerPlayer sp && sp.isSpectator());
    }

    /** Батёк после диалога про Сандевистан не попадает под чужое поле времени (см. NazarEntity.timeImmune). */
    private static boolean isBossTimeImmune(Entity e) {
        return e instanceof NazarEntity boss && boss.timeImmune();
    }

    /** Сидит ли на сущности (верховое животное, такси, самокат) пользователь Сандевистана — тогда транспорт не замедляем. */
    private static boolean carriesSandUser(Entity e) {
        for (Entity passenger : e.getPassengers()) {
            if (passenger instanceof LivingEntity le && SandevistanService.hasSand(le)) {
                return true;
            }
            if (carriesSandUser(passenger)) {
                return true;
            }
        }
        return false;
    }

    /** Эффект торможения (скорость/прыжок/гравитация/скорость атаки) + слабость для всех в поле, кроме пользователей. */
    private static void dragLiving(ServerPlayer owner, ServerLevel lvl) {
        double r2 = FIELD_RADIUS * FIELD_RADIUS;
        AABB box = owner.getBoundingBox().inflate(FIELD_RADIUS);
        for (LivingEntity e : lvl.getEntitiesOfClass(LivingEntity.class, box,
                x -> x != owner && x.isAlive() && !isFieldImmune(x) && !isBossTimeImmune(x)
                        && x.distanceToSqr(owner) <= r2 && !carriesSandUser(x))) {
            e.addEffect(new MobEffectInstance(SandevistanService.drag(), 12, 0, false, false, false));
            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 12, WEAKNESS_AMPLIFIER, false, false, false));
        }
    }

    /**
     * Настоящее замедление времени для мобов: в радиусе поля любого активного Сандевистана моб
     * выполняет лишь 1 тик из {@link #TIME_DILATION}. Отмена LivingTickEvent пропускает весь LivingEntity.tick()
     * (ИИ, движение, атаки, горение, эффекты). Только на сервере; игроков и дракона не трогаем;
     * транспорт с пользователем Сандевистана не трогаем.
     */
    @SubscribeEvent
    public void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide() || !(e.level() instanceof ServerLevel lvl)) {
            return;
        }
        if (e instanceof Player || e instanceof EnderDragon || !e.isAlive() || isBossTimeImmune(e)) {
            return;
        }
        boolean inField = false;
        double r2 = FIELD_RADIUS * FIELD_RADIUS;
        for (ServerPlayer p : lvl.players()) {
            if (p.isAlive() && SandevistanService.hasSand(p) && p.distanceToSqr(e) <= r2) {
                inField = true;
                break;
            }
        }
        if (!inField || carriesSandUser(e)) {
            return;
        }
        if ((lvl.getGameTime() + e.getId()) % TIME_DILATION != 0) {
            event.setCanceled(true);
        }
    }

    /** Снаряд принадлежит пользователю Сандевистана (своему или чужому) — он летит с обычной скоростью. */
    private static boolean isSandOwned(Projectile p) {
        return p.getOwner() instanceof LivingEntity owner && SandevistanService.hasSand(owner);
    }

    private static void capProjectiles(ServerPlayer owner, ServerLevel lvl) {
        AABB box = owner.getBoundingBox().inflate(FIELD_RADIUS);
        for (Projectile p : lvl.getEntitiesOfClass(Projectile.class, box, x -> !isSandOwned(x))) {
            Vec3 v = p.getDeltaMovement();
            double len = v.length();
            if (len > PROJECTILE_MAX_SPEED) {
                p.setDeltaMovement(v.scale(PROJECTILE_MAX_SPEED / len));
                p.hurtMarked = true;
            }
        }
    }

    // ---------- 3. Кинетический удар ----------
    @SubscribeEvent
    public void onHurt(LivingHurtEvent event) {
        DamageSource src = event.getSource();
        if (!(src.getEntity() instanceof ServerPlayer attacker) || src.getDirectEntity() != attacker
                || !SandevistanService.hasSand(attacker)) {
            return;
        }
        double speed = attacker.getDeltaMovement().horizontalDistance();
        double bonus = Math.min(KINETIC_MAX_BONUS, speed * KINETIC_PER_SPEED);
        if (bonus < 0.05) {
            return;
        }
        event.setAmount((float) (event.getAmount() * (1.0 + bonus)));
        if (attacker.level() instanceof ServerLevel lvl) {
            LivingEntity t = event.getEntity();
            lvl.sendParticles(ParticleTypes.ELECTRIC_SPARK, t.getX(), t.getY() + t.getBbHeight() * 0.6, t.getZ(),
                    8, 0.25, 0.3, 0.25, 0.15);
        }
    }

    // ---------- 4. Жатва ----------
    @SubscribeEvent
    public void onKill(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer killer) || !SandevistanService.hasSand(killer)) {
            return;
        }
        MobEffectInstance cur = SandevistanService.activeEffect(killer);
        if (cur == null) {
            return;
        }
        int dur = Math.min(cur.getDuration() + KILL_EXTEND_TICKS, MAX_REMAINING_TICKS);
        killer.addEffect(new MobEffectInstance(SandevistanService.sand(), dur, 0, false, false, true));
        killer.displayClientMessage(Component.translatable("dfcraft.auto.s_s", (KILL_EXTEND_TICKS / 20)), true);
    }

    // ---------- 6. Перегрузка (жар) ----------
    private static void onStart(ServerPlayer p, CompoundTag s, long now) {
        if (now - s.getLong(HEAT_LAST) > HEAT_RESET_TICKS) {
            s.putInt(HEAT, 0);
        }
        int heat = s.getInt(HEAT) + 1;
        s.putInt(HEAT, heat);
        s.putLong(HEAT_LAST, now);
        if (heat >= HEAT_DAMAGE_AT) {
            DFcraft.message(p, "⚠ Жар имплантата " + heat + ": следующий откат ударит по организму. Киберпсихоз близко.");
        } else if (heat >= HEAT_NAUSEA_AT) {
            DFcraft.message(p, "Жар имплантата " + heat + ": откат будет тяжёлым.");
        }
    }

    private static void onStop(ServerPlayer p, CompoundTag s) {
        int heat = s.getInt(HEAT);
        if (heat >= HEAT_NAUSEA_AT) {
            p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 20 * (4 + heat * 2), 0, false, true, false));
        }
        if (heat >= HEAT_DAMAGE_AT) {
            // Никогда не убиваем: оставляем минимум 1 HP.
            float dmg = Math.min((heat - HEAT_DAMAGE_AT + 1) * 2.0F, Math.max(0.0F, p.getHealth() - 1.0F));
            if (dmg > 0.0F) {
                p.hurt(p.damageSources().magic(), dmg);
            }
        }
    }
}
