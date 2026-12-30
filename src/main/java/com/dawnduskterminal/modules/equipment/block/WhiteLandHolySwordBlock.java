package com.dawnduskterminal.modules.equipment.block;

import com.dawnduskterminal.modules.equipment.content.WhiteLandHolySword;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 插地的剑沿用直立火把的底部支撑判定。 */
public final class WhiteLandHolySwordBlock extends BaseTorchBlock {
    private static final MapCodec<WhiteLandHolySwordBlock> CODEC = simpleCodec(WhiteLandHolySwordBlock::new);
    private static final VoxelShape OUTLINE = box(4, 0, 7, 12, 14.5, 9);

    public WhiteLandHolySwordBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<WhiteLandHolySwordBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINE;
    }

    @Override
    public ItemStack getCloneItemStack(
            BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return WhiteLandHolySword.ITEM.toStack();
    }
}
