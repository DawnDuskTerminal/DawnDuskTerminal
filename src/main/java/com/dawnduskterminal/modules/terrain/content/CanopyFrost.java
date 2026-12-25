package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.TerrainProperties;
import com.dawnduskterminal.modules.terrain.block.CanopyFrostLayerBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 地形模块的苍穹冰与霜：冰苍穹、脆苍穹、霜层与霜块
 */
public final class CanopyFrost {

    // 用 HalfTransparentBlock，也就是原版冰和原版玻璃共同继承的那个类
    // （IceBlock 继承 HalfTransparentBlock，TransparentBlock 继承 HalfTransparentBlock，玻璃是
    // TransparentBlock）。它存在只为一个原因：Block.shouldRenderFace 先问
    // `state.skipRendering(neighbourState, side)`，而 HalfTransparentBlock 在邻居就是同一种方块时回答
    // 「跳过」，正好剔掉两个相邻半透明立方体之间的内部面
    //
    // 普通 Block 没别的地方能拿到这个剔除：Block.shouldRenderFace 再往下的体素形状分支只有邻居
    // `canOcclude()` 时才会走到，而半透明整方块必须是 noOcclusion（见下面 FRAGILE_CANOPY 的说明），
    // 所以两个相邻苍穹方块之间的每个面都会被画出来，一整块苍穹的内部会像幽灵网格
    public static final DeferredBlock<HalfTransparentBlock> FROZEN_CANOPY =
            BLOCKS.registerBlock("frozen_canopy", HalfTransparentBlock::new, TerrainProperties.copied(Blocks.ICE));

    // 它的贴图（fragile_canopy.png，alpha 统一 204/255）和方块模型
    // （models/block/fragile_canopy.json，"render_type": "minecraft:translucent"）把它放进了半透明区块
    // 层，所以它必须像原版其它半透明整方块（玻璃 冰 蜂蜜 史莱姆）一样 noOcclusion：会遮挡的方块会剔除
    // 邻居的面，而没画出来的面就是一个洞，能直接看穿半透明方块
    public static final DeferredBlock<HalfTransparentBlock> FRAGILE_CANOPY = BLOCKS.registerBlock(
            "fragile_canopy",
            HalfTransparentBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE)
                    .strength(0.4F)
                    .sound(SoundType.GLASS)
                    .noOcclusion());

    // 不用 SnowLayerBlock 本身：原版雪层只要本格方块光照高于 11 就会自己融化掉，而本维度的海洋 含水层
    // 泉都是光照 15 的 unstable_liquid，水边的雪层会全部蒸发。CanopyFrostLayerBlock 只砍掉这个融化
    public static final DeferredBlock<CanopyFrostLayerBlock> CANOPY_FROST =
            BLOCKS.registerBlock("canopy_frost", CanopyFrostLayerBlock::new, TerrainProperties.snowLayer());

    public static final DeferredBlock<Block> CANOPY_FROST_BLOCK = BLOCKS.registerSimpleBlock(
            "canopy_frost_block",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SNOW)
                    .strength(0.5F, 3.0F)
                    .sound(SoundType.SNOW));

    public static final DeferredItem<BlockItem> FROZEN_CANOPY_ITEM = ITEMS.registerSimpleBlockItem(FROZEN_CANOPY);
    public static final DeferredItem<BlockItem> FRAGILE_CANOPY_ITEM = ITEMS.registerSimpleBlockItem(FRAGILE_CANOPY);
    public static final DeferredItem<BlockItem> CANOPY_FROST_ITEM = ITEMS.registerSimpleBlockItem(CANOPY_FROST);
    public static final DeferredItem<BlockItem> CANOPY_FROST_BLOCK_ITEM =
            ITEMS.registerSimpleBlockItem(CANOPY_FROST_BLOCK);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private CanopyFrost() {}
}
