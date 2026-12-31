package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.TerrainProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 地形模块的猩红钼矿：石材一档的矿石方块，掉落与配方另由数据包给出。
 */
public final class ScarletMolybdenumOre {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "scarlet_molybdenum_ore";

    public static final DeferredBlock<Block> SCARLET_MOLYBDENUM_ORE =
            BLOCKS.registerSimpleBlock(ID, TerrainProperties.stone(MapColor.COLOR_RED, 2.5F));

    public static final DeferredItem<BlockItem> SCARLET_MOLYBDENUM_ORE_ITEM =
            ITEMS.registerSimpleBlockItem(SCARLET_MOLYBDENUM_ORE);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private ScarletMolybdenumOre() {}
}
