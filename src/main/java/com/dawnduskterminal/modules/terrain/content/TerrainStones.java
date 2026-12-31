package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.TerrainProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 地形模块的整块石材：苍穹石、赭石、绿片岩、榴辉岩、紫苏岩、暮光石、粉砂岩与橙大理石
 *
 * <p>属性统一走 {@link TerrainProperties#stone}：锡、爆炸抗性 9、石头音效，只有硬度与地图色不同。
 */
public final class TerrainStones {

    public static final DeferredBlock<Block> CANOPY_STONE =
            BLOCKS.registerSimpleBlock("canopy_stone", TerrainProperties.stone(MapColor.STONE, 2.5F));

    public static final DeferredBlock<Block> OCHRE =
            BLOCKS.registerSimpleBlock("ochre_block", TerrainProperties.stone(MapColor.DIRT, 2.5F));

    public static final DeferredBlock<Block> GREENSCHIST =
            BLOCKS.registerSimpleBlock("greenschist", TerrainProperties.stone(MapColor.QUARTZ, 2.5F));

    public static final DeferredBlock<Block> CUT_GREENSCHIST =
            BLOCKS.registerSimpleBlock("cut_greenschist", TerrainProperties.stone(MapColor.QUARTZ, 2.5F));

    public static final DeferredBlock<Block> ECLOGITE =
            BLOCKS.registerSimpleBlock("eclogite", TerrainProperties.stone(MapColor.STONE, 5.0F));

    public static final DeferredBlock<Block> CHARNOCKITE = BLOCKS.registerSimpleBlock(
            "charnockite", TerrainProperties.stone(MapColor.DEEPSLATE, 5.0F, SoundType.DEEPSLATE));

    public static final DeferredBlock<Block> TWILIGHT_STONE =
            BLOCKS.registerSimpleBlock("twilight_stone", TerrainProperties.stone(MapColor.TERRACOTTA_GRAY, 2.5F));

    public static final DeferredBlock<Block> SILTSTONE =
            BLOCKS.registerSimpleBlock("siltstone", TerrainProperties.stone(MapColor.TERRACOTTA_WHITE, 1.5F));

    // 橙大理石：石岸群系的整层地表。属性与粉砂岩同档——硬度 1.5、爆炸抗性 9、石头音效，
    // 地图色取陶瓦那一档的橙，与贴图的暖色基调一致
    public static final DeferredBlock<Block> ORANGE_MARBLE =
            BLOCKS.registerSimpleBlock("orange_marble", TerrainProperties.stone(MapColor.TERRACOTTA_ORANGE, 1.5F));

    public static final DeferredItem<BlockItem> CANOPY_STONE_ITEM = ITEMS.registerSimpleBlockItem(CANOPY_STONE);
    public static final DeferredItem<BlockItem> OCHRE_ITEM = ITEMS.registerSimpleBlockItem(OCHRE);
    public static final DeferredItem<BlockItem> GREENSCHIST_ITEM = ITEMS.registerSimpleBlockItem(GREENSCHIST);
    public static final DeferredItem<BlockItem> CUT_GREENSCHIST_ITEM = ITEMS.registerSimpleBlockItem(CUT_GREENSCHIST);
    public static final DeferredItem<BlockItem> ECLOGITE_ITEM = ITEMS.registerSimpleBlockItem(ECLOGITE);
    public static final DeferredItem<BlockItem> CHARNOCKITE_ITEM = ITEMS.registerSimpleBlockItem(CHARNOCKITE);
    public static final DeferredItem<BlockItem> TWILIGHT_STONE_ITEM = ITEMS.registerSimpleBlockItem(TWILIGHT_STONE);
    public static final DeferredItem<BlockItem> SILTSTONE_ITEM = ITEMS.registerSimpleBlockItem(SILTSTONE);
    public static final DeferredItem<BlockItem> ORANGE_MARBLE_ITEM = ITEMS.registerSimpleBlockItem(ORANGE_MARBLE);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private TerrainStones() {}
}
