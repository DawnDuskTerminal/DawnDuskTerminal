package com.dawnduskterminal.modules.terrain.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;

public final class BloodOrangeLeavesBlock extends LeavesBlock {
    public static final MapCodec<BloodOrangeLeavesBlock> CODEC = simpleCodec(BloodOrangeLeavesBlock::new);
    public static final String FRUIT_NAME = "fruit";
    public static final BooleanProperty FRUIT = BooleanProperty.create(FRUIT_NAME);

    public BloodOrangeLeavesBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FRUIT, false));
    }

    @Override
    public MapCodec<BloodOrangeLeavesBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FRUIT);
    }

    @Override
    public boolean onDestroyedByPlayer(
            BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        // 战利品表按挖掘前的状态结算果实，原地保留树叶的含水、距离与持久性。
        if (state.getValue(FRUIT) && !player.isCreative()) {
            return level.setBlockAndUpdate(pos, state.setValue(FRUIT, false));
        }
        return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }
}
