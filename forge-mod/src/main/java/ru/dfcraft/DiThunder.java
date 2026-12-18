package ru.dfcraft;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;

/** Гром и молния при появлении Ди: чисто визуальная молния (без огня и урона) + раскат грома + тряска света. */
final class DiThunder {
    private DiThunder() { }

    /** @param strong true для приглашения прямо перед игроком — громче, плюс короткая вспышка тьмы. */
    static void strike(ServerLevel level, ServerPlayer watcher, double x, double y, double z, boolean strong) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(x, y, z);
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        float volume = strong ? 2.4f : 1.4f;
        level.playSound(null, x, y, z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, volume, 0.55f);
        level.playSound(null, x, y, z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.WEATHER, volume * 0.6f, 0.7f);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y + 1.0, z, 40, 0.4, 1.0, 0.4, 0.25);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.2, z, 25, 0.5, 0.3, 0.5, 0.03);
        if (watcher != null && strong) {
            // Мгновенная «тьма после вспышки»: 1,5 секунды, без частиц и иконки.
            watcher.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 30, 0, true, false, false));
        }
    }
}
