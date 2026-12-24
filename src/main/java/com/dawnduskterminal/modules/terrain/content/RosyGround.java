package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.TerrainProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SnowyDirtBlock;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 地形模块的昼侧草方块与泥土：地表那一层，草方块带 {@code snowy} 状态。
 */
public final class RosyGround {

    public static final DeferredBlock<SnowyDirtBlock> ROSY_GRASS =
            BLOCKS.registerBlock("rosy_grass", SnowyDirtBlock::new, TerrainProperties.grassBlock());

    public static final DeferredBlock<Block> ROSY_DIRT =
            BLOCKS.registerSimpleBlock("rosy_dirt", TerrainProperties.dirt());

    public static final DeferredItem<BlockItem> ROSY_GRASS_ITEM = ITEMS.registerSimpleBlockItem(ROSY_GRASS);
    public static final DeferredItem<BlockItem> ROSY_DIRT_ITEM = ITEMS.registerSimpleBlockItem(ROSY_DIRT);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private RosyGround() {}
}
