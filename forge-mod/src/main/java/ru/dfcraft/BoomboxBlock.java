package ru.dfcraft;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** RGB JBL Phonk Boombox block with 4 interactive audio-aura modes: OFF, PHONK, CHILL LO-FI, RAVE. */
public final class BoomboxBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<BoomboxBlock> CODEC = simpleCodec(BoomboxBlock::new);
    public static final IntegerProperty MODE = IntegerProperty.create("mode", 0, 3);
    private static final VoxelShape SHAPE_NS = Block.box(2.0, 0.0, 4.0, 14.0, 9.0, 12.0);
    private static final VoxelShape SHAPE_EW = Block.box(4.0, 0.0, 2.0, 12.0, 9.0, 14.0);
    private static final String[] MODE_NAMES = {"Выключена", "PHONK (Скорость + Сила)", "CHILL LO-FI (Реген + Детокс)", "RAVE (Прыгучесть II + Спешка)"};

    public BoomboxBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MODE, 0));
    }

    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MODE);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()).setValue(MODE, 0);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        Direction dir = state.getValue(FACING);
        return (dir == Direction.EAST || dir == Direction.WEST) ? SHAPE_EW : SHAPE_NS;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        int next = (state.getValue(MODE) + 1) % 4;
        level.setBlock(pos, state.setValue(MODE, next), 3);
        level.playSound(null, pos, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 0.8f, 0.8f + next * 0.25f);
        player.displayClientMessage(Component.literal("🔊 JBL PHONK: " + MODE_NAMES[next]), true);
        if (next > 0) level.scheduleTick(pos, this, 10);
        return InteractionResult.CONSUME;
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int mode = state.getValue(MODE);
        if (mode == 0) return;

        long beat = (level.getGameTime() / 10L) % 8L;
        float pitch = switch (mode) {
            case 1 -> beat % 2 == 0 ? 0.65f : 0.95f;
            case 2 -> 0.8f + (beat % 4) * 0.12f;
            default -> 1.0f + (beat % 3) * 0.2f;
        };
        level.playSound(null, pos, mode == 1 ? SoundEvents.NOTE_BLOCK_BASS.value() : SoundEvents.NOTE_BLOCK_PLING.value(),
            SoundSource.BLOCKS, 0.55f, pitch);
        level.sendParticles(ParticleTypes.NOTE, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5,
            3, 0.35, 0.2, 0.35, 0.5);
        if (mode == 3) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                6, 0.45, 0.3, 0.45, 0.05);
        }

        AABB aura = new AABB(pos).inflate(10.0);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, aura)) {
            if (GreyWorld.inside(p) || NazarArena.inside(p)) continue;
            switch (mode) {
                case 1 -> {
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 35, 0, true, false, true));
                    p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 35, 0, true, false, true));
                }
                case 2 -> {
                    p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 35, 0, true, false, true));
                    if (level.getGameTime() % 300 == 0) {
                        CompoundTag s = DFcraft.state(p);
                        int add = s.getInt("addiction");
                        if (add > 0) s.putInt("addiction", Math.max(0, add - 1));
                    }
                }
                case 3 -> {
                    p.addEffect(new MobEffectInstance(MobEffects.JUMP, 35, 1, true, false, true));
                    p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 35, 0, true, false, true));
                }
            }
            YouthSystems.boostStreamOnBoombox(p);
        }
        level.scheduleTick(pos, this, 10);
    }
}
