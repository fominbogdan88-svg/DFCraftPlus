package ru.dfcraft;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Живые эффекты «Искры», «Волны» и «Чёрной» поверх базовых (скорость/прыжок, рывок добычи, сила/броня):
 * у каждой свой визуал (частицы, тряска экрана, тьма), звук и «отходняк» после окончания.
 * Вызывается каждый тик из DFcraft.applyHappinessEffects; всё привязано к player.tickCount.
 */
final class DrugFx {
    private static final String MASK = "drugMask";
    private static final Map<ServerPlayer, Map<Holder<MobEffect>, MobEffectInstance>> SPARK = new WeakHashMap<>();
    private static final Map<ServerPlayer, Map<Holder<MobEffect>, MobEffectInstance>> WAVE = new WeakHashMap<>();
    private static final Map<ServerPlayer, Map<Holder<MobEffect>, MobEffectInstance>> BLACK = new WeakHashMap<>();

    private DrugFx() { }

    static void tick(ServerPlayer p, CompoundTag s) {
        boolean active = s.getInt(DfKeys.SUGAR_VISION_SECONDS) > 0 && !AbandonedWorld.inside(p);
        boolean spark = active && s.getInt(DfKeys.SPARK_EFFECT_SECONDS) > 0;
        boolean wave = active && s.getInt(DfKeys.WAVE_EFFECT_SECONDS) > 0;
        boolean black = active && s.getInt(DfKeys.BLACK_EFFECT_SECONDS) > 0;
        comedown(p, s, spark, wave, black);

        if (spark) {
            DFcraft.maintainEffect(SPARK, p, MobEffects.SLOW_FALLING, 6, 0);
            if (p.tickCount % 3 == 0) sendParticles(p, ParticleTypes.ELECTRIC_SPARK, 4, 0.35, 0.05);
            if (p.tickCount % 10 == 0) sendParticles(p, ParticleTypes.FIREWORK, 2, 0.3, 0.02);
            if (p.tickCount % 90 == 0) p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE,
                SoundSource.PLAYERS, 0.8f, 1.9f);
        } else DFcraft.clearOwnedEffects(SPARK, p);

        if (wave) {
            DFcraft.maintainEffect(WAVE, p, MobEffects.DOLPHINS_GRACE, 6, 0);
            DFcraft.maintainEffect(WAVE, p, MobEffects.WATER_BREATHING, 6, 0);
            if (p.tickCount % 4 == 0) sendParticles(p, ParticleTypes.NAUTILUS, 3, 0.6, 0.15);
            if (p.tickCount % 8 == 0) sendParticles(p, ParticleTypes.BUBBLE_POP, 3, 0.4, 0.02);
            // Каждые 30 секунд «накатывает волна»: 6 секунд тошнотного искажения экрана.
            if (p.tickCount % 600 == 0) {
                p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 120, 0, true, false, false));
                p.level().playSound(null, p.blockPosition(), SoundEvents.AMBIENT_UNDERWATER_ENTER,
                    SoundSource.PLAYERS, 0.9f, 0.8f);
            }
            if (p.tickCount % 120 == 0) p.level().playSound(null, p.blockPosition(),
                SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.PLAYERS, 0.6f, 1.0f);
        } else DFcraft.clearOwnedEffects(WAVE, p);

        if (black) {
            DFcraft.maintainEffect(BLACK, p, MobEffects.ABSORPTION, 6, 1);
            if (p.tickCount % 4 == 0) sendParticles(p, ParticleTypes.SQUID_INK, 2, 0.45, 0.01);
            if (p.tickCount % 6 == 0) sendParticles(p, ParticleTypes.SMOKE, 3, 0.4, 0.02);
            // Пульс тьмы: 3 секунды темноты каждые 10 секунд и «сердцебиение» только для самого игрока.
            if (p.tickCount % 200 == 0) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, true, false, false));
            if (p.tickCount % 28 == 0) p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.8f, 1.0f);
        } else DFcraft.clearOwnedEffects(BLACK, p);
    }

    private static void sendParticles(ServerPlayer p, net.minecraft.core.particles.ParticleOptions type,
                                      int count, double spread, double speed) {
        if (p.level() instanceof ServerLevel level)
            level.sendParticles(type, p.getX(), p.getY() + 1.0, p.getZ(), count, spread, 0.6, spread, speed);
    }

    /** Отходняк: когда действие закончилось — слабость, голод и (для «Чёрной») тошнота. */
    private static void comedown(ServerPlayer p, CompoundTag s, boolean spark, boolean wave, boolean black) {
        int now = (spark ? 1 : 0) | (wave ? 2 : 0) | (black ? 4 : 0);
        int before = s.getInt(MASK);
        if (now == before) return;
        s.putInt(MASK, now);
        // B3/B4: клиентские галлюцинации и «я рыба» — только в момент, когда эффект начался.
        int started = ~before & now;
        if ((started & 1) != 0) PhoneNetwork.sendDrugTrip(p, 1, s.getInt(DfKeys.SPARK_EFFECT_SECONDS) * 20);
        if ((started & 2) != 0) {
            PhoneNetwork.sendDrugTrip(p, 2, s.getInt(DfKeys.WAVE_EFFECT_SECONDS) * 20);
            FishTrip.start(p);
        }
        if ((started & 4) != 0) {
            int blackTicks = s.getInt(DfKeys.BLACK_EFFECT_SECONDS) * 20;
            PhoneNetwork.sendDrugTrip(p, 3, blackTicks);
            BlackTrip.start(p, blackTicks);      // полёт на элитрах: тело стоит, всё остальное — только в голове игрока
        }
        if ((~now & before) != 0) PhoneNetwork.sendDrugTrip(p, 0, 0);
        int ended = before & ~now;
        if ((ended & 4) != 0) BlackTrip.stop(p, false);       // «Чёрная»: камера плавно возвращается на землю
        if (ended == 0 || p.isCreative() || p.isSpectator() || AbandonedWorld.inside(p)) return;
        boolean heavy = (ended & 4) != 0;
        // Длительности — из ServerConfig (G12), в тиках: секунды * 20.
        int weakness = 20 * (heavy ? ServerConfig.drugComedownHeavyWeaknessSeconds()
                                   : ServerConfig.drugComedownLightWeaknessSeconds());
        int hunger = 20 * (heavy ? ServerConfig.drugComedownHeavyHungerSeconds()
                                 : ServerConfig.drugComedownLightHungerSeconds());
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, weakness, heavy ? 1 : 0, false, true, true));
        p.addEffect(new MobEffectInstance(MobEffects.HUNGER, hunger, 0, false, true, true));
        if (heavy) {
            int confusion = 20 * ServerConfig.drugComedownHeavyConfusionSeconds();
            p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, confusion, 0, false, false, false));
        }
        p.displayClientMessage(Component.translatable(heavy
            ? "dfcraft.drug.comedown_heavy"
            : "dfcraft.drug.comedown_light"), true);
    }
}
