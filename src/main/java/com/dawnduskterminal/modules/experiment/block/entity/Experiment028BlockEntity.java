package com.dawnduskterminal.modules.experiment.block.entity;

import com.dawnduskterminal.modules.experiment.content.Experiment028;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 封存的方块仅需客户端动画，不提供流体存储。 */
public final class Experiment028BlockEntity extends BlockEntity {
    public Experiment028BlockEntity(BlockPos pos, BlockState state) {
        super(Experiment028.BLOCK_ENTITY.get(), pos, state);
    }
}
