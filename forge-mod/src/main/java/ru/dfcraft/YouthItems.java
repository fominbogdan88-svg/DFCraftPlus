package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Collection of youth/trendy interactive items for DFcraft. */
public final class YouthItems {
    private YouthItems() { }

    public static final class EnergyDrinkItem extends Item {
        public EnergyDrinkItem(Properties props) { super(props); }

        @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }
        @Override public int getUseDuration(ItemStack stack, LivingEntity entity) { return 24; }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(player.getItemInHand(hand));
        }

        @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
            if (!level.isClientSide && entity instanceof ServerPlayer sp) {
                // Only spend the can when the drink was actually applied (cooldown may refuse it).
                if (YouthSystems.drinkEnergy(sp) && !sp.getAbilities().instabuild) stack.shrink(1);
            }
            return stack;
        }

        @Override public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("item.dfcraft.energy_drink.tooltip").withStyle(ChatFormatting.AQUA));
        }
    }

    public static final class CyberScooterItem extends Item {
        public CyberScooterItem(Properties props) { super(props); }

        @Override public InteractionResult useOn(UseOnContext ctx) {
            Level level = ctx.getLevel();
            if (level.isClientSide) return InteractionResult.SUCCESS;
            if (!(level instanceof ServerLevel server) || !(ctx.getPlayer() instanceof ServerPlayer sp)) {
                return InteractionResult.PASS;
            }
            if (GreyWorld.inside(sp) || NazarArena.inside(sp)) {
                sp.displayClientMessage(Component.translatable("dfcraft.scooter.no_effect"), true);
                return InteractionResult.FAIL;
            }
            BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
            CyberScooterEntity scooter = ModEntities.CYBER_SCOOTER.get().create(server);
            if (scooter == null) return InteractionResult.FAIL;
            scooter.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, sp.getYRot(), 0.0F);
            if (!server.noCollision(scooter) || !server.addFreshEntity(scooter)) {
                scooter.discard();
                sp.displayClientMessage(Component.translatable("dfcraft.scooter.no_space"), true);
                return InteractionResult.FAIL;
            }
            server.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.45f, 1.55f);
            if (!sp.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
            sp.startRiding(scooter, true);
            return InteractionResult.CONSUME;
        }

        @Override public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("item.dfcraft.cyber_scooter.tooltip").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    public static final class HypeCrateItem extends Item {
        public HypeCrateItem(Properties props) { super(props); }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!level.isClientSide && player instanceof ServerPlayer sp) {
                if (YouthSystems.openHypeCrate(sp)) {
                    if (!sp.getAbilities().instabuild) stack.shrink(1);
                }
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("item.dfcraft.hype_crate.tooltip").withStyle(ChatFormatting.GOLD));
        }
    }

    public static final class CyberSneakersItem extends ArmorItem {
        public CyberSneakersItem(Holder<ArmorMaterial> material, Properties props) {
            super(material, Type.BOOTS, props);
        }

        /** Носимая 3D-модель кроссовок вместо ванильных сапог (клиентская часть вынесена в отдельный класс). */
        @Override
        public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
            consumer.accept(ru.dfcraft.client.SneakerClientExtension.INSTANCE);
        }

        @Override public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("item.dfcraft.cyber_sneakers.tooltip").withStyle(ChatFormatting.AQUA));
        }
    }

    public static final class StreamCameraItem extends Item {
        public StreamCameraItem(Properties props) { super(props); }

        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!level.isClientSide && player instanceof ServerPlayer sp) {
                YouthSystems.startStream(sp);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("item.dfcraft.stream_camera.tooltip").withStyle(ChatFormatting.RED));
        }
    }

    public static final class SportsCarItem extends Item {
        public SportsCarItem(Properties props) { super(props); }

        @Override public InteractionResult useOn(UseOnContext ctx) {
            Level level = ctx.getLevel();
            if (level.isClientSide) return InteractionResult.SUCCESS;
            if (!(level instanceof ServerLevel server) || !(ctx.getPlayer() instanceof ServerPlayer sp)) {
                return InteractionResult.PASS;
            }
            if (GreyWorld.inside(sp) || NazarArena.inside(sp)) {
                sp.displayClientMessage(Component.translatable("dfcraft.car.cannot_pass"), true);
                return InteractionResult.FAIL;
            }
            BlockPos basePos = ctx.getClickedPos().relative(ctx.getClickedFace());
            SportsCarEntity car = ModEntities.SPORTS_CAR.get().create(server);
            if (car == null) return InteractionResult.FAIL;
            car.setPersistenceRequired();
            Vec3 ahead = sp.position().add(sp.getLookAngle().multiply(2.4, 0.0, 2.4));
            BlockPos[] candidates = {
                basePos,
                basePos.above(),
                BlockPos.containing(ahead.x, basePos.getY(), ahead.z)
            };
            boolean placed = false;
            for (BlockPos cand : candidates) {
                car.moveTo(cand.getX() + 0.5, cand.getY(), cand.getZ() + 0.5, sp.getYRot(), 0.0F);
                if (server.noCollision(car) && server.addFreshEntity(car)) {
                    placed = true;
                    break;
                }
            }
            if (!placed) {
                car.discard();
                sp.displayClientMessage(Component.translatable("dfcraft.car.no_space"), true);
                return InteractionResult.FAIL;
            }
            server.playSound(null, basePos, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.55f, 1.15f);
            if (!sp.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
            sp.startRiding(car, true);
            DFcraft.grantAdvancement(sp, "car_driver");
            return InteractionResult.CONSUME;
        }

        @Override public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable("item.dfcraft.sports_car.tooltip").withStyle(ChatFormatting.RED));
        }
    }
}
