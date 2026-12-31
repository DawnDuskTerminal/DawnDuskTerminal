package com.dawnduskterminal.modules.experiment.e028;

import com.dawnduskterminal.modules.fluid.block.CanocanGlassBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public final class Experiment028Block extends CanocanGlassBlock {
    public Experiment028Block(Properties properties) {
        super(properties);
    }

    @Override
    public Experiment028BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Experiment028BlockEntity(pos, state);
    }
}
