package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.TerrainProperties;
import com.dawnduskterminal.modules.terrain.block.CountertopBlock;
import net.minecraft.world.item.BlockItem;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 地形模块的黑木台面与去皮黑木台面
 *
 * <p>两块共用同一张顶面：顶面贴的是封装塔木梁那张 8x8 图集，连接纹理由 {@code CountertopModel} 在客户端按
 * 「邻居是不是台面」裁格，方块本身不存连接状态；侧面与底面各是两张 16x16 单图。
 * 属性同原木一档，见 {@link CountertopBlock}。
 */
public final class Countertops {

    public static final DeferredBlock<CountertopBlock> DARK_LOG_COUNTERTOP =
            BLOCKS.registerBlock("dark_log_countertop", CountertopBlock::new, TerrainProperties.countertop());

    public static final DeferredBlock<CountertopBlock> STRIPPED_DARK_LOG_COUNTERTOP =
            BLOCKS.registerBlock("stripped_dark_log_countertop", CountertopBlock::new, TerrainProperties.countertop());

    public static final DeferredItem<BlockItem> DARK_LOG_COUNTERTOP_ITEM =
            ITEMS.registerSimpleBlockItem(DARK_LOG_COUNTERTOP);
    public static final DeferredItem<BlockItem> STRIPPED_DARK_LOG_COUNTERTOP_ITEM =
            ITEMS.registerSimpleBlockItem(STRIPPED_DARK_LOG_COUNTERTOP);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Countertops() {}
}
