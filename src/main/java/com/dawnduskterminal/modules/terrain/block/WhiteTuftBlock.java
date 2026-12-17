package com.dawnduskterminal.modules.terrain.block;

import com.dawnduskterminal.modules.terrain.content.WhiteLand;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.TallGrassBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class WhiteTuftBlock extends TallGrassBlock {
    public WhiteTuftBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        var tall = WhiteLand.TALL.get().defaultBlockState();
        if (level.isEmptyBlock(pos.above()) && tall.canSurvive(level, pos)) {
            DoublePlantBlock.placeAt(level, tall, pos, UPDATE_ALL);
        }
    }
}
