package ru.dfcraft;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Sleek wireless charging dock; charges nearby phones when redstone-powered or on RMB. */
public final class ChargingDockBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 8.0, 14.0);

    public ChargingDockBlock(Properties props) {
        super(props);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        if (!DFcraft.hasPhone(sp)) {
            sp.displayClientMessage(Component.translatable("dfcraft.dock.need_phone").withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.CONSUME;
        }
        int next = PhoneBatteryService.charge(sp, 25);
        if (level instanceof ServerLevel srv) {
            srv.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.2, 0.2, 0.2, 0.05);
        }
        level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.5f, 1.6f);
        sp.displayClientMessage(Component.translatable("dfcraft.auto.dok_stanciya_zaryad_telefona_s", next).withStyle(ChatFormatting.AQUA), true);
        PhoneNetwork.sync(sp);
        return InteractionResult.CONSUME;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        if (!level.isClientSide) level.scheduleTick(pos, this, 20);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos neighborPos, boolean moved) {
        if (!level.isClientSide && level.hasNeighborSignal(pos)) level.scheduleTick(pos, this, 20);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (level.hasNeighborSignal(pos)) {
            for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(3.5))) {
                if (!DFcraft.hasPhone(sp)) continue;
                int before = PhoneBatteryService.battery(sp);
                if (before < 100) {
                    PhoneBatteryService.charge(sp, 5);
                    PhoneBatteryService.markCharging(sp);
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.35, pos.getZ() + 0.5, 3, 0.15, 0.1, 0.15, 0.02);
                    PhoneNetwork.sync(sp);
                }
            }
        }
        level.scheduleTick(pos, this, 20);
    }
}
