package com.dawnduskterminal.modules.terrain.block;

import com.dawnduskterminal.modules.terrain.content.Lichen;
import com.dawnduskterminal.modules.terrain.content.TerrainStones;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class LichenTuftBlock extends BushBlock {
    public static final MapCodec<LichenTuftBlock> CODEC = simpleCodec(LichenTuftBlock::new);
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 10, 13);

    public LichenTuftBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<LichenTuftBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(Lichen.CHARNOCKITE_LICHEN.get()) || state.is(TerrainStones.CHARNOCKITE.get());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        var offset = state.getOffset(level, pos);
        return SHAPE.move(offset.x, offset.y, offset.z);
    }
}
