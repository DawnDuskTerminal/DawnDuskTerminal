package com.dawnduskterminal.modules.material.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 台面铺满方块顶面，桌下仅中央支柱及其底座参与碰撞。 */
public final class CarminitedLeatherTableBlock extends Block {
    private static final VoxelShape SHAPE =
            Shapes.or(box(0, 13, 0, 16, 16, 16), box(5, 2, 5, 11, 13, 11), box(3, 0, 3, 13, 2, 13));

    public CarminitedLeatherTableBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
