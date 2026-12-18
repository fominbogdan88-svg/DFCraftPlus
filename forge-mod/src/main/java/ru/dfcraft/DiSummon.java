package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Ритуальный призыв Ди. Всё состояние — только на сервере, в памяти (при перезапуске ритуал и «гость» исчезают). */
@Mod.EventBusSubscriber(modid = DFcraft.ID)
public final class DiSummon {
    static final int RITUAL_TICKS = 70;
    static final int STAY_TICKS = 600;          // 30 секунд
    static final int COOLDOWN_TICKS = 6000;     // 5 минут на игрока
    private static final String COOLDOWN_KEY = "diSummonCdUntil";

    private static final class Ritual {
        final ServerLevel level; final BlockPos top; final UUID player; int t;
        Ritual(ServerLevel level, BlockPos top, UUID player) { this.level = level; this.top = top; this.player = player; }
    }

    private static final class Stay {
        final ServerLevel level; final UUID di; final UUID player; int left = STAY_TICKS;
        Stay(ServerLevel level, UUID di, UUID player) { this.level = level; this.di = di; this.player = player; }
    }

    private static final Map<UUID, Ritual> RITUALS = new ConcurrentHashMap<>();   // ключ — UUID игрока
    private static final Map<UUID, Stay> STAYS = new ConcurrentHashMap<>();       // ключ — UUID игрока

    private DiSummon() { }

    // ----------------------------------------------------------------- схема

    static boolean matches(ServerLevel l, BlockPos top) {
        if (!l.getBlockState(top).is(ModBlocks.ASH_GRAVEL.get())) return false;
        BlockPos c = top.below();
        if (!l.getBlockState(c).is(Blocks.COAL_BLOCK)) return false;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!l.getBlockState(c.below().offset(dx, 0, dz)).is(ModBlocks.CRACKED_CONCRETE.get())) return false;
            }
        }
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                if (!l.getBlockState(c.offset(sx, 0, sz)).is(Blocks.POLISHED_BLACKSTONE)) return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------- поджигание

    @SubscribeEvent
    public static void ignite(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level)) return;
        if (!e.getItemStack().is(Items.FLINT_AND_STEEL) || e.getFace() != Direction.UP) return;
        BlockPos top = e.getPos();
        if (!matches(level, top)) return;
        e.setCanceled(true);                         // огонь не ставим, ритуал запускаем сами
        if (RITUALS.containsKey(p.getUUID()) || STAYS.containsKey(p.getUUID())) return;
        if (AbandonedWorld.inside(p) || NazarArena.inside(p)) return;
        CompoundTag s = DFcraft.state(p);
        long now = level.getGameTime();
        if (s.getLong(COOLDOWN_KEY) > now) {
            p.sendSystemMessage(Component.translatable("dfcraft.di.summon.cooldown").withStyle(ChatFormatting.GRAY));
            return;
        }
        s.putLong(COOLDOWN_KEY, now + COOLDOWN_TICKS);
        InteractionHand hand = e.getHand();
        e.getItemStack().hurtAndBreak(1, p, LivingEntity.getSlotForHand(hand));
        RITUALS.put(p.getUUID(), new Ritual(level, top.immutable(), p.getUUID()));
        level.playSound(null, top, SoundEvents.ENDERMAN_STARE, SoundSource.AMBIENT, 1.2f, 0.5f);
    }

    // ------------------------------------------------------------------ тики

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        for (Iterator<Ritual> it = RITUALS.values().iterator(); it.hasNext(); ) {
            Ritual r = it.next();
            if (!stepRitual(server, r)) it.remove();
        }
        for (Iterator<Stay> it = STAYS.values().iterator(); it.hasNext(); ) {
            Stay st = it.next();
            if (!stepStay(server, st)) it.remove();
        }
    }

    private static boolean stepRitual(MinecraftServer server, Ritual r) {
        ServerPlayer p = server.getPlayerList().getPlayer(r.player);
        if (p == null || !p.isAlive() || p.level() != r.level) return false;
        if (!matches(r.level, r.top)) {                       // святилище сломали
            p.sendSystemMessage(Component.translatable("dfcraft.di.summon.broken").withStyle(ChatFormatting.GRAY));
            return false;
        }
        r.t++;
        double x = r.top.getX() + .5, y = r.top.getY() + 1.1, z = r.top.getZ() + .5;
        r.level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 3, .25, .1, .25, .01);
        if (r.t % 10 == 0) r.level.sendParticles(ParticleTypes.SMOKE, x, y + 1, z, 8, .4, .6, .4, .01);
        if (r.t == RITUAL_TICKS - 20) DiThunder.strike(r.level, p, x, r.top.getY() - 1, z, true);
        if (r.t < RITUAL_TICKS) return true;
        manifest(server, r, p);
        return false;
    }

    private static void manifest(MinecraftServer server, Ritual r, ServerPlayer p) {
        BlockPos c = r.top.below();
        // святилище сгорает: верх и сердцевина исчезают, основание и столбики остаются руинами
        r.level.setBlockAndUpdate(r.top, Blocks.AIR.defaultBlockState());
        r.level.setBlockAndUpdate(c, Blocks.AIR.defaultBlockState());
        broadcast(server, "dfcraft.di.joined");
        DiEntity di = ModEntities.DI.get().create(r.level);
        if (di == null) { broadcast(server, "dfcraft.di.left"); return; }
        float yaw = (float) (Math.atan2(p.getZ() - (c.getZ() + .5), p.getX() - (c.getX() + .5)) * 180.0 / Math.PI) - 90.0f;
        di.configureSummon(p, STAY_TICKS + 100);
        di.moveTo(c.getX() + .5, c.getY(), c.getZ() + .5, yaw, 0.0f);
        di.setYHeadRot(yaw);
        if (!r.level.addFreshEntity(di)) { broadcast(server, "dfcraft.di.left"); return; }
        STAYS.put(p.getUUID(), new Stay(r.level, di.getUUID(), p.getUUID()));
        r.level.sendParticles(ParticleTypes.PORTAL, c.getX() + .5, c.getY() + 1.5, c.getZ() + .5, 60, .4, 1.2, .4, .3);
        p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, true, false, false));
        p.sendSystemMessage(DiInvite.line(p, 5));            // руническая реплика Ди (сделать line() package-private)
    }

    private static boolean stepStay(MinecraftServer server, Stay st) {
        ServerPlayer p = server.getPlayerList().getPlayer(st.player);
        boolean entityAlive = st.level.getEntity(st.di) instanceof DiEntity;
        if (p == null || !p.isAlive() || p.level() != st.level || !entityAlive || --st.left <= 0) {
            finish(server, st);
            return false;
        }
        return true;
    }

    private static void finish(MinecraftServer server, Stay st) {
        if (st.level.getEntity(st.di) instanceof DiEntity di) {
            st.level.sendParticles(ParticleTypes.PORTAL, di.getX(), di.getY() + 1.5, di.getZ(), 50, .3, 1.2, .3, .25);
            st.level.playSound(null, di.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.AMBIENT, .8f, .5f);
            di.discard();
        }
        broadcast(server, "dfcraft.di.left");
    }

    // ----------------------------------------------------------------- сервис

    private static void broadcast(MinecraftServer server, String key) {
        // Точно как ванильное «<ник> joined the game»: жёлтый системный текст всем игрокам.
        server.getPlayerList().broadcastSystemMessage(Component.translatable(key).withStyle(ChatFormatting.YELLOW), false);
    }

    /** DiEntity просит убрать «гостя» (его ударил игрок). */
    static void banish(UUID diEntity) {
        for (Stay st : STAYS.values()) if (st.di.equals(diEntity)) st.left = 0;
    }

    static boolean isActive(UUID diEntity) {
        for (Stay st : STAYS.values()) if (st.di.equals(diEntity)) return true;
        return false;
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) { RITUALS.remove(p.getUUID()); Stay st = STAYS.get(p.getUUID()); if (st != null) st.left = 0; }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        UUID id = e.getEntity().getUUID();
        RITUALS.remove(id);
        Stay st = STAYS.get(id);
        if (st != null) st.left = 0;
    }
}
