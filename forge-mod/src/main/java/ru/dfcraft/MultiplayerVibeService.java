package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Multiplayer proximity gadget-craving triggers & PvP Dopamine Steal inside Nazar's Dacha / Arena. */
public final class MultiplayerVibeService {
    public MultiplayerVibeService() { }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent.Post event) {
        if (!(event.player instanceof ServerPlayer source) || source.tickCount % 20 != 0) return;
        if (!(source.level() instanceof ServerLevel srv)) return;
        CompoundTag srcTag = DFcraft.state(source);
        boolean holdingPhone = source.getMainHandItem().is(DFcraft.PHONE.get()) || source.getOffhandItem().is(DFcraft.PHONE.get());
        boolean vaping = srcTag.getInt(DfKeys.VAPE_EXHALE_TICKS) > 0;
        boolean ridingScooter = source.getVehicle() instanceof CyberScooterEntity;
        if (!holdingPhone && !vaping && !ridingScooter) return;

        String cause = vaping ? "вейп" : ridingScooter ? "самокат" : "телефон";
        pulseCravingAround(srv, source.position(), source, cause);
    }

    public static void pulseCravingAround(ServerLevel srv, Vec3 origin, Entity sourceEntity, String cause) {
        double r = ServerConfig.proximityCravingRadius();
        int cdSec = ServerConfig.proximityCravingCooldownSeconds();
        long now = System.currentTimeMillis();
        for (ServerPlayer other : srv.getEntitiesOfClass(ServerPlayer.class, new AABB(origin, origin).inflate(r))) {
            if (other == sourceEntity || other.isCreative() || other.isSpectator()) continue;
            CompoundTag s = DFcraft.state(other);
            if (s.getBoolean(DfKeys.FREEDOM) || s.getInt(DfKeys.ADDICTION) < 35) continue;
            if (s.getLong(DfKeys.PROXIMITY_CRAVING_READY_AT_MS) > now) continue;

            s.putLong(DfKeys.PROXIMITY_CRAVING_READY_AT_MS, now + cdSec * 1000L);
            s.putInt(DfKeys.DOPAMINE, Math.max(0, s.getInt(DfKeys.DOPAMINE) - 2));
            PhoneNetwork.sendHallucination(other, 3, 100);
            other.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.5f, 1.15f);
            other.displayClientMessage(Component.literal("⚡ Ломка! Рядом " + cause + " провоцирует тягу (−2 дофамина).")
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
            PhoneNetwork.sync(other);
        }
    }

    @SubscribeEvent
    public void onPvpHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer victim) || !NazarArena.inside(victim)) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker) || attacker == victim) return;
        CompoundTag atk = DFcraft.state(attacker);
        CompoundTag vic = DFcraft.state(victim);
        long now = System.currentTimeMillis();
        if (atk.getLong(DfKeys.PVP_STEAL_HIT_READY_MS) > now) return;
        atk.putLong(DfKeys.PVP_STEAL_HIT_READY_MS, now + 3_000L);

        int stolen = Math.min(3, Math.max(0, vic.getInt(DfKeys.DOPAMINE)));
        if (stolen > 0) {
            vic.putInt(DfKeys.DOPAMINE, vic.getInt(DfKeys.DOPAMINE) - stolen);
            if (!atk.getBoolean(DfKeys.FREEDOM)) atk.putInt(DfKeys.DOPAMINE, Math.min(100, atk.getInt(DfKeys.DOPAMINE) + stolen));
            attacker.displayClientMessage(Component.literal("💉 Украдено +" + stolen + " дофамина у " + victim.getGameProfile().getName() + "!").withStyle(ChatFormatting.LIGHT_PURPLE), true);
            PhoneNetwork.sync(attacker);
            PhoneNetwork.sync(victim);
        }
    }

    @SubscribeEvent
    public void onPvpKill(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer victim) || !NazarArena.inside(victim)) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer killer) || killer == victim) return;
        CompoundTag vic = DFcraft.state(victim);
        CompoundTag kil = DFcraft.state(killer);
        int stealAmt = Math.min(ServerConfig.pvpDopamineStealAmount(), Math.max(0, vic.getInt(DfKeys.DOPAMINE)));
        vic.putInt(DfKeys.DOPAMINE, Math.max(0, vic.getInt(DfKeys.DOPAMINE) - stealAmt));
        if (!kil.getBoolean(DfKeys.FREEDOM)) kil.putInt(DfKeys.DOPAMINE, Math.min(100, kil.getInt(DfKeys.DOPAMINE) + stealAmt));
        YouthSystems.addHypeCoins(killer, 50);
        if (killer.level() instanceof ServerLevel srv) {
            srv.sendParticles(ParticleTypes.WITCH, victim.getX(), victim.getY() + 1.0, victim.getZ(), 24, 0.4, 0.5, 0.4, 0.08);
        }
        killer.sendSystemMessage(Component.literal("⚡ КРАЖА ДОФАМИНА! Вы забрали +" + stealAmt +
            " дофамина и +50 HC у " + victim.getGameProfile().getName() + "!")
            .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        PhoneNetwork.sync(killer);
        PhoneNetwork.sync(victim);
    }
}
