package com.dawnduskterminal.client.model;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;

/** 纵向连接图集按单块、下段、上段、中段的顺序排列。每个面沿自身的贴图纵轴连接。 */
public record VerticalConnection(int sides, int top, int bottom) {
    public static VerticalConnection at(BlockGetter level, BlockPos pos, Block block, boolean connectEnds) {
        int sides = tile(
                level.getBlockState(pos.above()).is(block),
                level.getBlockState(pos.below()).is(block));
        if (!connectEnds) {
            return new VerticalConnection(sides, 0, 0);
        }
        // 从方块外侧观察时，顶面的上方朝北，底面的上方朝南。
        boolean north = level.getBlockState(pos.north()).is(block);
        boolean south = level.getBlockState(pos.south()).is(block);
        return new VerticalConnection(sides, tile(north, south), tile(south, north));
    }

    private static int tile(boolean above, boolean below) {
        return (above ? 1 : 0) | (below ? 2 : 0);
    }

    public int tile(Direction face) {
        return switch (face) {
            case UP -> top;
            case DOWN -> bottom;
            default -> sides;
        };
    }
}
