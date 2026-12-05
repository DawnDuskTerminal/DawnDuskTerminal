package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.ModTerrain.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.ModTerrain.ITEMS;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 地形模块的晨昏地壳：维度的最底层，与基岩同一档的硬度与抗性，自带 3 级光
 */
public final class ChronoBedrock {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "chrono_crust";

    public static final DeferredBlock<Block> BLOCK = BLOCKS.registerSimpleBlock(
            ID,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(-1.0F, 3600000.0F)
                    .noLootTable()
                    .lightLevel(state -> 3));

    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private ChronoBedrock() {}
}
