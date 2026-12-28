package com.dawnduskterminal.modules.terrain.block;

import com.dawnduskterminal.modules.terrain.content.RosyGround;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.GrassBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LightEngine;
import net.neoforged.neoforge.common.ItemAbility;
import org.jetbrains.annotations.Nullable;

/** 骨粉与覆雪状态沿用草方块的实现。扩散与枯萎仅在霞草与霞土之间转换。 */
public final class RosyGrassBlock extends GrassBlock {
    public RosyGrassBlock(Properties properties) {
        super(properties);
    }

    @Override
    @Nullable
    public BlockState getToolModifiedState(
            BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
        BlockState result = RosyDirtBlock.cultivate(context, ability);
        return result != null ? result : super.getToolModifiedState(state, context, ability, simulate);
    }

    private static boolean survives(ServerLevel level, BlockPos pos, BlockState grass, BlockState cover) {
        if (cover.getBlock() instanceof SnowLayerBlock && cover.getValue(SnowLayerBlock.LAYERS) == 1) {
            return true;
        }
        if (cover.getFluidState().getAmount() == 8) {
            return false;
        }
        BlockPos above = pos.above();
        return LightEngine.getLightBlockInto(
                        level, grass, pos, cover, above, Direction.UP, cover.getLightBlock(level, above))
                < level.getMaxLightLevel();
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!survives(level, pos, state, level.getBlockState(pos.above()))) {
            if (level.isAreaLoaded(pos, 1)) {
                level.setBlockAndUpdate(pos, RosyGround.ROSY_DIRT.get().defaultBlockState());
            }
            return;
        }
        if (!level.isAreaLoaded(pos, 3) || level.getMaxLocalRawBrightness(pos.above()) < 9) {
            return;
        }
        for (int i = 0; i < 4; i++) {
            BlockPos target = pos.offset(random.nextInt(3) - 1, random.nextInt(5) - 3, random.nextInt(3) - 1);
            if (!level.getBlockState(target).is(RosyGround.ROSY_DIRT.get())) {
                continue;
            }
            BlockState cover = level.getBlockState(target.above());
            if (!cover.getFluidState().is(FluidTags.WATER) && survives(level, target, defaultBlockState(), cover)) {
                level.setBlockAndUpdate(target, defaultBlockState().setValue(SNOWY, cover.is(BlockTags.SNOW)));
            }
        }
    }
}
