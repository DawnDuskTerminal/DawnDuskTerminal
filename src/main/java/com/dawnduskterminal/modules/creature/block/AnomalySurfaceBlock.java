package com.dawnduskterminal.modules.creature.block;

import com.dawnduskterminal.modules.creature.entity.SurfaceAnomalyEntity;
import com.dawnduskterminal.modules.portal.content.PortalFluidBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.jetbrains.annotations.Nullable;

/** 排开表层液体的临时方块。 */
public final class AnomalySurfaceBlock extends Block implements LiquidBlockContainer {
    public AnomalySurfaceBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public boolean canPlaceLiquid(
            @Nullable Player player, BlockGetter level, BlockPos pos, BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    public boolean placeLiquid(LevelAccessor level, BlockPos pos, BlockState state, FluidState fluid) {
        return false;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (SurfaceAnomalyEntity.ownsSurface(level, pos)) {
            level.scheduleTick(pos, this, 20);
        } else {
            level.setBlock(pos, PortalFluidBlock.BLOCK.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }
}
