package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.terrain.TerrainProperties;
import com.dawnduskterminal.modules.terrain.block.ClimbableHollowLogBlock;
import com.dawnduskterminal.modules.terrain.block.HorizontalHollowLogBlock;
import com.dawnduskterminal.modules.terrain.block.VerticalHollowLogBlock;
import com.dawnduskterminal.modules.terrain.item.HollowLogItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.Optional;

/**
 * 地形模块的天门松木家族：原木、去皮原木、木、去皮木、三块空心原木、树叶与树苗
 */
public final class SkygatePine {

    /** 这一族的注册名前缀：原木、木、空心原木、树叶与树苗都从它拼出来 */
    public static final String ID = "skygate_pine";

    public static final DeferredBlock<RotatedPillarBlock> SKYGATE_PINE_LOG =
            BLOCKS.registerBlock(ID + "_log", RotatedPillarBlock::new, TerrainProperties.log(MapColor.COLOR_GREEN));

    // 去皮原木。方块本身只换了贴图，原木到去皮原木的映射不写在代码里：NeoForge 用数据包
    // data/neoforge/data_maps/block/strippables.json 顶掉了原版 AxeItem 的静态表
    // （NeoForgeDataMaps.STRIPPABLES），所以这里既不用 mixin 也不用反射去改 AxeItem。
    // 注意路径的命名空间必须是 neoforge 而不是 dawnduskterminal：加载器按「命名空间:文件名」找数据图类型，
    // 写成 dawnduskterminal 会去找一个叫 dawnduskterminal:strippables 的不存在类型然后静默跳过
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_SKYGATE_PINE_LOG = BLOCKS.registerBlock(
            "stripped_" + ID + "_log", RotatedPillarBlock::new, TerrainProperties.log(MapColor.COLOR_GREEN));

    public static final DeferredBlock<LeavesBlock> SKYGATE_PINE_LEAVES =
            BLOCKS.registerBlock(ID + "_leaves", LeavesBlock::new, TerrainProperties.leaves());

    // 天门松木家族照苍穹木配齐：原木 / 去皮原木 / 木 / 去皮木 / 空心原木（横、竖、攀爬三块共用一个物品）。
    // 木的六面都用原木侧面贴图（原版 oak_wood 也是这么做的，不单独出一张贴图），
    // 树枝用木而不是原木，正是因为原木两端的横截面贴图会露在斜枝上。
    public static final DeferredBlock<RotatedPillarBlock> SKYGATE_PINE_WOOD =
            BLOCKS.registerBlock(ID + "_wood", RotatedPillarBlock::new, TerrainProperties.log(MapColor.COLOR_GREEN));
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_SKYGATE_PINE_WOOD = BLOCKS.registerBlock(
            "stripped_" + ID + "_wood", RotatedPillarBlock::new, TerrainProperties.log(MapColor.COLOR_GREEN));

    public static final DeferredBlock<HorizontalHollowLogBlock> HOLLOW_SKYGATE_PINE_LOG_HORIZONTAL =
            BLOCKS.registerBlock(
                    "hollow_" + ID + "_log_horizontal",
                    HorizontalHollowLogBlock::new,
                    TerrainProperties.log(MapColor.COLOR_GREEN));
    public static final DeferredBlock<VerticalHollowLogBlock> HOLLOW_SKYGATE_PINE_LOG_VERTICAL = BLOCKS.registerBlock(
            "hollow_" + ID + "_log_vertical", VerticalHollowLogBlock::new, TerrainProperties.log(MapColor.COLOR_GREEN));
    public static final DeferredBlock<ClimbableHollowLogBlock> HOLLOW_SKYGATE_PINE_LOG_CLIMBABLE = BLOCKS.registerBlock(
            "hollow_" + ID + "_log_climbable",
            ClimbableHollowLogBlock::new,
            TerrainProperties.log(MapColor.COLOR_GREEN));

    public static final DeferredBlock<SaplingBlock> SKYGATE_PINE_SAPLING = BLOCKS.registerBlock(
            ID + "_sapling",
            properties -> new SaplingBlock(
                    new TreeGrower(
                            "dawnduskterminal:" + ID,
                            Optional.empty(),
                            Optional.of(ResourceKey.create(
                                    Registries.CONFIGURED_FEATURE, DawnDuskTerminal.id("tree/" + ID))),
                            Optional.empty()),
                    properties),
            TerrainProperties.sapling());

    public static final DeferredItem<BlockItem> SKYGATE_PINE_LOG_ITEM = ITEMS.registerSimpleBlockItem(SKYGATE_PINE_LOG);
    public static final DeferredItem<BlockItem> STRIPPED_SKYGATE_PINE_LOG_ITEM =
            ITEMS.registerSimpleBlockItem(STRIPPED_SKYGATE_PINE_LOG);
    public static final DeferredItem<BlockItem> SKYGATE_PINE_WOOD_ITEM =
            ITEMS.registerSimpleBlockItem(SKYGATE_PINE_WOOD);
    public static final DeferredItem<BlockItem> STRIPPED_SKYGATE_PINE_WOOD_ITEM =
            ITEMS.registerSimpleBlockItem(STRIPPED_SKYGATE_PINE_WOOD);

    // 三块空心原木共用一个物品，放置方向由 {@link HollowLogItem} 按点击面决定
    public static final DeferredItem<HollowLogItem> HOLLOW_SKYGATE_PINE_LOG_ITEM = ITEMS.register(
            "hollow_" + ID + "_log",
            () -> new HollowLogItem(
                    HOLLOW_SKYGATE_PINE_LOG_HORIZONTAL.get(),
                    HOLLOW_SKYGATE_PINE_LOG_VERTICAL.get(),
                    HOLLOW_SKYGATE_PINE_LOG_CLIMBABLE.get(),
                    new Item.Properties()));
    public static final DeferredItem<BlockItem> SKYGATE_PINE_LEAVES_ITEM =
            ITEMS.registerSimpleBlockItem(SKYGATE_PINE_LEAVES);
    public static final DeferredItem<BlockItem> SKYGATE_PINE_SAPLING_ITEM =
            ITEMS.registerSimpleBlockItem(SKYGATE_PINE_SAPLING);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private SkygatePine() {}
}
