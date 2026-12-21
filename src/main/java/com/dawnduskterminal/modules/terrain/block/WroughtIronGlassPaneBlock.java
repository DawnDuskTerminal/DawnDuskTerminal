package com.dawnduskterminal.modules.terrain.block;

import com.dawnduskterminal.modules.terrain.content.WroughtIronGlass;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 锻铁玻璃板：沿用锻铁玻璃与活板门的两张单面贴图，并按玻璃板的方式连接
 *
 * <p>只与同种玻璃板、锻铁玻璃整方块以及形状完整的方块连接；栅栏、墙、台阶等非完整异种方块不连接。
 * 刻意不继承 {@code IronBarsBlock}：暮色森林的锻铁栅栏会把所有 {@code IronBarsBlock} 当成同类栏杆，
 * 继承它就会让锻铁栅栏错误地连到这块玻璃板上。
 */
public final class WroughtIronGlassPaneBlock extends CrossCollisionBlock {

    public WroughtIronGlassPaneBlock(BlockBehaviour.Properties properties) {
        super(1.0F, 1.0F, 16.0F, 16.0F, 16.0F, properties);
        registerDefaultState(stateDefinition
                .any()
                .setValue(NORTH, false)
                .setValue(EAST, false)
                .setValue(SOUTH, false)
                .setValue(WEST, false)
                .setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<? extends CrossCollisionBlock> codec() {
        return simpleCodec(WroughtIronGlassPaneBlock::new);
    }

    private static boolean connects(BlockGetter level, BlockPos pos, BlockState state) {
        return state.is(WroughtIronGlass.WROUGHT_IRON_GLASS_PANE.get())
                || state.is(WroughtIronGlass.WROUGHT_IRON_GLASS.get())
                || Block.isShapeFullBlock(state.getShape(level, pos));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockGetter level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        FluidState fluid = level.getFluidState(pos);
        return defaultBlockState()
                .setValue(NORTH, connects(level, pos.north(), level.getBlockState(pos.north())))
                .setValue(EAST, connects(level, pos.east(), level.getBlockState(pos.east())))
                .setValue(SOUTH, connects(level, pos.south(), level.getBlockState(pos.south())))
                .setValue(WEST, connects(level, pos.west(), level.getBlockState(pos.west())))
                .setValue(WATERLOGGED, fluid.getType() == Fluids.WATER);
    }

    @Override
    protected BlockState updateShape(
            BlockState state,
            Direction direction,
            BlockState neighbourState,
            LevelAccessor level,
            BlockPos pos,
            BlockPos neighbourPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        if (direction.getAxis().isHorizontal()) {
            return state.setValue(PROPERTY_BY_DIRECTION.get(direction), connects(level, neighbourPos, neighbourState));
        }
        return super.updateShape(state, direction, neighbourState, level, pos, neighbourPos);
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    /** 玻璃板上下相邻时接续；水平方向仍按两侧的连接状态剔除内部面。 */
    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacentState, Direction side) {
        if (adjacentState.is(this)) {
            if (!side.getAxis().isHorizontal()) {
                return true;
            }
            if (state.getValue(PROPERTY_BY_DIRECTION.get(side))
                    && adjacentState.getValue(PROPERTY_BY_DIRECTION.get(side.getOpposite()))) {
                return true;
            }
        }
        return super.skipRendering(state, adjacentState, side);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, WEST, SOUTH, WATERLOGGED);
    }
}
