package com.dawnduskterminal.modules.terrain.block;

import com.dawnduskterminal.modules.terrain.content.RosyGround;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class SteeleafOreBlock extends SnowyDirtBlock {
    public static final String GRASS_NAME = "grass";
    public static final BooleanProperty GRASS = BooleanProperty.create(GRASS_NAME);

    public SteeleafOreBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(GRASS, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(GRASS);
    }

    public BlockState forHost(BlockState host) {
        boolean grass = host.is(RosyGround.ROSY_GRASS.get());
        return defaultBlockState().setValue(GRASS, grass).setValue(SNOWY, grass && host.getValue(SNOWY));
    }

    @Override
    public BlockState updateShape(
            BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos other) {
        return state.getValue(GRASS)
                ? super.updateShape(state, dir, neighbor, level, pos, other)
                : state.setValue(SNOWY, false);
    }
}
