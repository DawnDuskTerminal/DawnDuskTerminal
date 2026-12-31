package com.dawnduskterminal.modules.fluid.common;

import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * 流体模块液体方块的共用方块属性
 */
public final class FluidBlocks {

    /**
     * 液体方块属性：可替换、无碰撞、随机刻、强度 100、光照 15、摧毁式推动、无掉落表、液体、空桶音效
     */
    public static BlockBehaviour.Properties liquidBlockProperties(MapColor mapColor) {
        return dynamicLiquidBlockProperties(mapColor).lightLevel(state -> 15);
    }

    public static BlockBehaviour.Properties dynamicLiquidBlockProperties(MapColor mapColor) {
        return BlockBehaviour.Properties.of()
                .mapColor(mapColor)
                .replaceable()
                .noCollission()
                .randomTicks()
                .strength(100.0F)
                .pushReaction(PushReaction.DESTROY)
                .noLootTable()
                .liquid()
                .sound(SoundType.EMPTY);
    }

    private FluidBlocks() {}
}
