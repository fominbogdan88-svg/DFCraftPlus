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
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Гром и молния Ди. Молния вызывается ТОЛЬКО отказом игрока от испытания (onRefusal).
 * Сцена идёт SCENE_TICKS тиков — всё это время повторный вызов игнорируется (защита от дублей).
 * Кулдаун и «сцена» — в памяти сервера, сбрасываются смертью и выходом из мира.
 */
@Mod.EventBusSubscriber(modid = DFcraft.ID)
public final class DiThunder {
    static final int SCENE_TICKS = 60;
    static final int COOLDOWN_TICKS = 100;

    private static final Map<UUID, Integer> SCENE = new ConcurrentHashMap<>();      // тики до конца сцены
    private static final Map<UUID, Long> COOLDOWN = new ConcurrentHashMap<>();      // gameTime конца кулдауна

    private DiThunder() { }

    /** @return true, если молния сработала. */
    static boolean onRefusal(ServerPlayer p, DiEntity di) {
        if (!(p.level() instanceof ServerLevel level)) return false;
        UUID id = p.getUUID();
        long now = level.getGameTime();
        if (SCENE.containsKey(id)) return false;                       // сцена ещё идёт — дубль
        Long until = COOLDOWN.get(id);
        if (until != null && now < until) return false;                // кулдаун
        SCENE.put(id, SCENE_TICKS);
        COOLDOWN.put(id, now + COOLDOWN_TICKS);
        double x = di != null ? di.getX() : p.getX();
        double y = di != null ? di.getY() : p.getY();
        double z = di != null ? di.getZ() : p.getZ();
        strike(level, p, x, y, z, true);
        return true;
    }

    /** Чисто визуальная молния (без огня и урона) + гром + короткая тьма. Вызывать только из onRefusal/DiSummon. */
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
            watcher.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 30, 0, true, false, false));
        }
    }

    static void reset(UUID id) { SCENE.remove(id); COOLDOWN.remove(id); }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent.Post e) {
        for (Iterator<Map.Entry<UUID, Integer>> it = SCENE.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Integer> en = it.next();
            if (en.getValue() <= 1) it.remove(); else en.setValue(en.getValue() - 1);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) { if (e.getEntity() instanceof ServerPlayer p) reset(p.getUUID()); }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { reset(e.getEntity().getUUID()); }
}
