package com.dawnduskterminal.modules.terrain.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import twilightforest.block.BanisterBlock;

/**
 * 封装塔木梁横栏杆：两根横杆分别位于满格高与半格高，瞄准框与碰撞框和模型一致。
 */
public final class EncasedTowerBeamBanisterBlock extends BanisterBlock {

    private static final VoxelShape NORTH =
            Shapes.or(Block.box(0.0, 5.0, 0.0, 16.0, 8.0, 3.0), Block.box(0.0, 13.0, 0.0, 16.0, 16.0, 3.0));
    private static final VoxelShape SOUTH =
            Shapes.or(Block.box(0.0, 5.0, 13.0, 16.0, 8.0, 16.0), Block.box(0.0, 13.0, 13.0, 16.0, 16.0, 16.0));
    private static final VoxelShape EAST =
            Shapes.or(Block.box(13.0, 5.0, 0.0, 16.0, 8.0, 16.0), Block.box(13.0, 13.0, 0.0, 16.0, 16.0, 16.0));
    private static final VoxelShape WEST =
            Shapes.or(Block.box(0.0, 5.0, 0.0, 3.0, 8.0, 16.0), Block.box(0.0, 13.0, 0.0, 3.0, 16.0, 16.0));

    public EncasedTowerBeamBanisterBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    private static VoxelShape shape(BlockState state) {
        return switch (state.getValue(HorizontalDirectionalBlock.FACING)) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case WEST -> WEST;
            default -> SOUTH;
        };
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state);
    }

    @Override
    protected VoxelShape getCollisionShape(
            BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state);
    }
}
