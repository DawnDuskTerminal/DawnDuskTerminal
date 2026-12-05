package com.dawnduskterminal.modules.experiment.block;

import com.dawnduskterminal.modules.experiment.block.entity.Experiment056BlockEntity;
import com.dawnduskterminal.modules.experiment.content.Experiment056;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class Experiment056Block extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ENABLED = BlockStateProperties.ENABLED;

    private static final VoxelShape NORTH = Shapes.or(
            box(2, 0, 4, 14, 12, 14), box(3, 1, 1, 13, 11, 3), box(4, 2, 3, 12, 10, 4), box(7, 5, -1, 9, 7, 1));
    private static final VoxelShape EAST = Shapes.or(
            box(2, 0, 2, 12, 12, 14), box(13, 1, 3, 15, 11, 13), box(12, 2, 4, 13, 10, 12), box(15, 5, 7, 17, 7, 9));
    private static final VoxelShape SOUTH = Shapes.or(
            box(2, 0, 2, 14, 12, 12), box(3, 1, 13, 13, 11, 15), box(4, 2, 12, 12, 10, 13), box(7, 5, 15, 9, 7, 17));
    private static final VoxelShape WEST = Shapes.or(
            box(4, 0, 2, 14, 12, 14), box(1, 1, 3, 3, 11, 13), box(3, 2, 4, 4, 10, 12), box(-1, 5, 7, 1, 7, 9));

    public Experiment056Block(Properties properties) {
        super(properties);
        registerDefaultState(
                stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ENABLED, true));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            default -> NORTH;
        };
    }

    @Override
    protected MapCodec<Experiment056Block> codec() {
        return simpleCodec(Experiment056Block::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ENABLED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Experiment056BlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(
                type,
                Experiment056.BLOCK_ENTITY.get(),
                level.isClientSide ? Experiment056BlockEntity::clientTick : Experiment056BlockEntity::serverTick);
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            BlockState toggled = state.cycle(ENABLED);
            level.setBlock(pos, toggled, Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(pos) instanceof Experiment056BlockEntity entity) {
                entity.onToggle(server, toggled.getValue(ENABLED));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void neighborChanged(
            BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos neighborPos, boolean movedByPiston) {
        if (level instanceof ServerLevel server
                && level.getBlockEntity(pos) instanceof Experiment056BlockEntity entity) {
            entity.updatePower(server);
        }
    }
}
