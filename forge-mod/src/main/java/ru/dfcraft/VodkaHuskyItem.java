package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import java.util.List;

/** Craftable/buyable Vodka "Husky": cures addiction & spikes Dopamine, then triggers hallucination shader & spawns Squirrel-Man. */
public final class VodkaHuskyItem extends Item {
    public VodkaHuskyItem(Properties props) {
        super(props);
    }

    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
    @Override public int getUseDuration(ItemStack stack, LivingEntity entity) { return 32; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide && entity instanceof ServerPlayer sp && level instanceof ServerLevel srv) {
            CompoundTag s = DFcraft.state(sp);
            s.putInt(DfKeys.ADDICTION, 0);
            if (!s.getBoolean(DfKeys.FREEDOM)) s.putInt(DfKeys.DOPAMINE, 100);
            s.putInt(DfKeys.VODKA_TRIP_TICKS, 900); // 45 seconds psychedelic trip

            sp.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 12 * 20, 0, true, false, true));
            sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 25 * 20, 1, true, false, true));
            sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 25 * 20, 0, true, false, true));

            if (!sp.getAbilities().instabuild) stack.shrink(1);

            srv.sendParticles(ParticleTypes.WITCH, sp.getX(), sp.getY() + 1.2, sp.getZ(), 28, 0.5, 0.6, 0.5, 0.08);
            srv.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.8f, 0.85f);
            srv.playSound(null, sp.blockPosition(), SoundEvents.GHAST_SCREAM, SoundSource.HOSTILE, 0.45f, 1.45f);

            sp.sendSystemMessage(Component.literal("🍾 Водка «Хаски»: зависимость СНЯТА (0%), дофамин 100%! Осторожно — пришла БЕЛКА!")
                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
            DFcraft.grantAdvancement(sp, "husky_vodka");
            spawnSquirrelMan(srv, sp);
            PhoneNetwork.sync(sp);
        }
        return stack;
    }

    private static void spawnSquirrelMan(ServerLevel srv, ServerPlayer sp) {
        BlockPos pos = MomoTaxiService.findSafeSurface(srv,
            sp.getBlockX() + (sp.getRandom().nextBoolean() ? 6 : -6),
            sp.getBlockZ() + (sp.getRandom().nextBoolean() ? 6 : -6), 4);
        if (pos == null) pos = sp.blockPosition().offset(3, 0, 3);

        SquirrelManEntity boss = DFcraft.SQUIRREL_MAN.get().create(srv);
        if (boss == null) return;
        boss.setHallucinationTarget(sp.getUUID());
        boss.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, sp.getYRot() + 180f, 0.0f);
        if (srv.addFreshEntity(boss)) {
            srv.sendParticles(ParticleTypes.EXPLOSION, boss.getX(), boss.getY() + 1.0, boss.getZ(), 2, 0.2, 0.2, 0.2, 0);
        } else {
            boss.discard();
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.dfcraft.vodka_husky.tooltip").withStyle(ChatFormatting.AQUA));
    }
}
