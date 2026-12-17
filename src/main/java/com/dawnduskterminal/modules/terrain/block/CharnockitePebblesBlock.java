package com.dawnduskterminal.modules.terrain.block;

import com.dawnduskterminal.modules.terrain.content.TerrainStones;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CharnockitePebblesBlock extends Block {
    // 原版落点向下偏移 0.2 格，因此最低一档须高于 3 像素。
    private static final VoxelShape[] SHAPES = {
        box(3, 0, 3, 13, 4, 13),
        box(3, 0, 3, 13, 5, 13),
        box(3, 0, 3, 13, 6, 13),
        box(3, 0, 3, 13, 7, 13),
        box(3, 0, 3, 13, 9, 13),
        box(3, 0, 3, 13, 11, 13),
        box(3, 0, 3, 13, 13, 13),
        box(3, 0, 3, 13, 15, 13)
    };

    // 与原版 WeightedBakedModel 的等权选择一致，已有区块也按坐标获得对应高度。
    private static int variant(BlockState state, BlockPos pos) {
        long seed = state.getSeed(pos);
        return Math.abs((int) net.minecraft.util.RandomSource.create(seed).nextLong() % SHAPES.length);
    }

    public CharnockitePebblesBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        var offset = state.getOffset(level, pos);
        return SHAPES[variant(state, pos)].move(offset.x, 0, offset.z);
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float distance) {
        // 沿用原版朝上滴水石尖端的跌落伤害计算。
        entity.causeFallDamage(distance + 2.0F, 2.0F, level.damageSources().stalagmite());
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(TerrainStones.CHARNOCKITE.get());
    }

    @Override
    protected BlockState updateShape(
            BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos other) {
        return dir == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
    }
}
