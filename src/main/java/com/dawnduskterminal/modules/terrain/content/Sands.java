package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.TerrainProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 地形模块的两种沙：路之沙与无意识之沙
 *
 * <p>属性各自原样复用原版沙与红沙，前者的贴图与掉落由本模组补上。
 */
public final class Sands {

    public static final DeferredBlock<Block> ROAD_SAND =
            BLOCKS.registerSimpleBlock("road_sand", TerrainProperties.copied(Blocks.SAND));

    public static final DeferredBlock<Block> UNCONSCIOUS_SAND =
            BLOCKS.registerSimpleBlock("unconscious_sand", TerrainProperties.copied(Blocks.RED_SAND));

    public static final DeferredItem<BlockItem> ROAD_SAND_ITEM = ITEMS.registerSimpleBlockItem(ROAD_SAND);
    public static final DeferredItem<BlockItem> UNCONSCIOUS_SAND_ITEM = ITEMS.registerSimpleBlockItem(UNCONSCIOUS_SAND);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Sands() {}
}
