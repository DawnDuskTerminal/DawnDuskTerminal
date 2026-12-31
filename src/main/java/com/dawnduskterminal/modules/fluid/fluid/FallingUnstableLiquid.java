package com.dawnduskterminal.modules.fluid.fluid;

import com.dawnduskterminal.modules.fluid.block.WaterfallBlock;
import com.dawnduskterminal.modules.fluid.enums.WaterfallFluid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;

/**
 * 在晨昏线维度将符合条件的下落流体交给装饰瀑布。
 */
public final class FallingUnstableLiquid extends BaseFlowingFluid.Flowing {
    public FallingUnstableLiquid(Properties properties) {
        super(properties);
    }

    @Override
    protected void spread(Level level, BlockPos pos, FluidState state) {
        if (WaterfallFluid.UNSTABLE_LIQUID.stopsDetachedFlow(level, pos, state)) {
            return;
        }
        super.spread(level, pos, state);
    }

    @Override
    protected void spreadTo(
            LevelAccessor level, BlockPos pos, BlockState replaced, Direction direction, FluidState fluid) {
        if (WaterfallBlock.trySpread(level, pos, replaced, direction, WaterfallFluid.UNSTABLE_LIQUID)) {
            return;
        }
        super.spreadTo(level, pos, replaced, direction, fluid);
    }
}
