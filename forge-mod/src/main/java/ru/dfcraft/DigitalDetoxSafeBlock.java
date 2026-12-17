package ru.dfcraft;

import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Locks the player's phone for 3 minutes, tripling passive addiction decay without losing the phone. */
public final class DigitalDetoxSafeBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<DigitalDetoxSafeBlock> CODEC = simpleCodec(DigitalDetoxSafeBlock::new);
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 14.0, 15.0);
    private static final String LOCK_SECONDS_KEY = "detoxLockSeconds";
    private static final String STORED_PHONE_KEY = "detoxStoredPhone";

    public DigitalDetoxSafeBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    public static boolean isLocked(CompoundTag state) {
        return state.getInt(LOCK_SECONDS_KEY) > 0;
    }

    public static int lockSeconds(CompoundTag state) {
        return Math.max(0, state.getInt(LOCK_SECONDS_KEY));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        CompoundTag s = DFcraft.state(sp);
        if (s.getBoolean(DfKeys.FREEDOM)) {
            sp.displayClientMessage(Component.literal("Вы уже свободны от телефона.").withStyle(ChatFormatting.GREEN), true);
            return InteractionResult.CONSUME;
        }
        if (isLocked(s)) {
            sp.displayClientMessage(Component.literal("🔒 Сейф закрыт: осталось " + lockSeconds(s) +
                " с. Распад зависимости ускорен в " + ServerConfig.detoxSafeDecayMultiplier() + "×!").withStyle(ChatFormatting.YELLOW), true);
            level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.6f, 0.65f);
            return InteractionResult.CONSUME;
        }
        ItemStack phone = takePhoneFromPlayer(sp);
        if (phone.isEmpty()) {
            sp.displayClientMessage(Component.literal("Возьмите телефон в инвентарь, чтобы убрать его в сейф.").withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.CONSUME;
        }
        int duration = ServerConfig.detoxSafeDurationSeconds();
        s.put(STORED_PHONE_KEY, phone.save(sp.registryAccess()));
        s.putInt(LOCK_SECONDS_KEY, duration);
        PhoneBatteryService.stopAllApps(sp, s, "Телефон убран в сейф цифрового детокса.");
        if (level instanceof ServerLevel srv) {
            srv.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 16, 0.35, 0.35, 0.35, 0.05);
        }
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 0.85f);
        sp.sendSystemMessage(Component.literal("🔒 Телефон заперт в сейфе на " + (duration / 60) +
            " мин! Зависимость снижается в " + ServerConfig.detoxSafeDecayMultiplier() + " раза быстрее.")
            .withStyle(ChatFormatting.AQUA));
        DFcraft.grantAdvancement(sp, "detox_safe");
        PhoneNetwork.sync(sp);
        return InteractionResult.CONSUME;
    }

    /** Called once per second from DFcraft player tick. */
    public static void tickSecond(ServerPlayer player, CompoundTag s) {
        int remaining = s.getInt(LOCK_SECONDS_KEY);
        if (remaining <= 0) return;

        // Triple addiction decay while locked in the detox safe.
        int mult = Math.max(1, ServerConfig.detoxSafeDecayMultiplier());
        int tickCounter = s.getInt(DfKeys.DETOX_DECAY_TICKER) + mult;
        if (tickCounter >= 12) {
            tickCounter = 0;
            int add = s.getInt(DfKeys.ADDICTION);
            if (add > 0) s.putInt(DfKeys.ADDICTION, Math.max(0, add - 1));
        }
        s.putInt(DfKeys.DETOX_DECAY_TICKER, tickCounter);

        remaining--;
        s.putInt(LOCK_SECONDS_KEY, remaining);
        if (remaining > 0) return;

        ItemStack stored = s.contains(STORED_PHONE_KEY)
            ? ItemStack.parseOptional(player.registryAccess(), s.getCompound(STORED_PHONE_KEY))
            : new ItemStack(DFcraft.PHONE.get());
        if (stored.isEmpty()) stored = new ItemStack(DFcraft.PHONE.get());
        s.remove(STORED_PHONE_KEY);
        s.putInt(DfKeys.DETOX_DECAY_TICKER, 0);
        if (!player.getInventory().add(stored)) player.drop(stored, false);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6f, 1.3f);
        player.sendSystemMessage(Component.literal("🔓 Сейф детокса открылся! Телефон возвращён в инвентарь.")
            .withStyle(ChatFormatting.GREEN));
    }

    private static ItemStack takePhoneFromPlayer(ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack st = inv.items.get(i);
            if (st.is(DFcraft.PHONE.get())) {
                inv.items.set(i, ItemStack.EMPTY);
                inv.setChanged();
                player.inventoryMenu.broadcastChanges();
                return st;
            }
        }
        if (player.getOffhandItem().is(DFcraft.PHONE.get())) {
            ItemStack st = player.getOffhandItem().copy();
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            inv.setChanged();
            return st;
        }
        return ItemStack.EMPTY;
    }
}
