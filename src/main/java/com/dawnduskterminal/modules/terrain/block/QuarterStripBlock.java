package com.dawnduskterminal.modules.terrain.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 四分条：占方块四分之一体积的条状装饰方块
 *
 * <p>形状与伪装半阶一致：面向某一侧时，只占该侧一半宽度与上下某一半高度。
 * 只保存朝向与上下半，不保存连接状态。
 */
public final class QuarterStripBlock extends Block {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Half> HALF = BlockStateProperties.HALF;

    public QuarterStripBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(
                stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, Half.BOTTOM));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        Half half;
        if (clicked.getAxis().isHorizontal()) {
            double hitY = context.getClickLocation().y - context.getClickedPos().getY();
            half = hitY >= 0.5 ? Half.TOP : Half.BOTTOM;
        } else {
            half = clicked == Direction.DOWN ? Half.TOP : Half.BOTTOM;
        }
        // FACING 指的是条所占的那一半：贴在所点那一侧时取所点面的反向，落在上下表面时取玩家的朝向，
        // 与 Create 的 copycat_step 一致。取玩家朝向的反向会把条放到远端，前后正好颠倒。
        Direction facing = clicked.getAxis().isHorizontal() ? clicked.getOpposite() : context.getHorizontalDirection();
        return defaultBlockState().setValue(FACING, facing).setValue(HALF, half);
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state.getValue(FACING), state.getValue(HALF));
    }

    @Override
    protected VoxelShape getCollisionShape(
            BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state.getValue(FACING), state.getValue(HALF));
    }

    private static VoxelShape shape(Direction facing, Half half) {
        boolean top = half == Half.TOP;
        double y0 = top ? 8.0 : 0.0;
        Direction occupied = facing;
        double x0 = 0.0;
        double x1 = 16.0;
        double z0 = 0.0;
        double z1 = 16.0;
        switch (occupied) {
            case NORTH -> z1 = 8.0;
            case SOUTH -> z0 = 8.0;
            case EAST -> x0 = 8.0;
            case WEST -> x1 = 8.0;
            default -> {}
        }
        return Shapes.box(x0 / 16.0, y0 / 16.0, z0 / 16.0, x1 / 16.0, (y0 + 8.0) / 16.0, z1 / 16.0);
    }
}
