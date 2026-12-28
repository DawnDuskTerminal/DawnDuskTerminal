package com.dawnduskterminal.modules.portal.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/** 储液罐与封存试验物品的罐共用玻璃外壳，相邻时隐去接触面。 */
public abstract class CanocanGlassBlock extends TransparentBlock implements EntityBlock {
    protected CanocanGlassBlock(Properties properties) {
        super(properties);
    }

    public static Properties glassProperties() {
        return Properties.ofFullCopy(Blocks.GLASS).mapColor(MapColor.COLOR_CYAN);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction side) {
        return adjacent.getBlock() instanceof CanocanGlassBlock || super.skipRendering(state, adjacent, side);
    }
}
