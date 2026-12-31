package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.TerrainProperties;
import com.dawnduskterminal.modules.terrain.block.RosyDirtBlock;
import com.dawnduskterminal.modules.terrain.block.RosyGrassBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** 晨昏线维度的霞草方块、霞土及开垦形成的霞耕地。 */
public final class RosyGround {

    public static final DeferredBlock<RosyGrassBlock> ROSY_GRASS =
            BLOCKS.registerBlock("rosy_grass", RosyGrassBlock::new, TerrainProperties.grassBlock());

    public static final DeferredBlock<RosyDirtBlock> ROSY_DIRT =
            BLOCKS.registerBlock("rosy_dirt", RosyDirtBlock::new, TerrainProperties.dirt());

    public static final DeferredBlock<FarmBlock> ROSY_FARMLAND =
            BLOCKS.registerBlock("rosy_farmland", FarmBlock::new, TerrainProperties.copied(Blocks.FARMLAND));

    public static final DeferredItem<BlockItem> ROSY_GRASS_ITEM = ITEMS.registerSimpleBlockItem(ROSY_GRASS);
    public static final DeferredItem<BlockItem> ROSY_DIRT_ITEM = ITEMS.registerSimpleBlockItem(ROSY_DIRT);
    public static final DeferredItem<BlockItem> ROSY_FARMLAND_ITEM = ITEMS.registerSimpleBlockItem(ROSY_FARMLAND);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private RosyGround() {}
}
