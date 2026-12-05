package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.ModTerrain.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.ModTerrain.ITEMS;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 地形模块的暮色森林塔木四块：镶边、封装塔木梁、錾制塔木梁与警示塔木
 *
 * <p>四块都是实心整方块；连接纹理的边框与图集由客户端模型绘制，方块本身只是普通 {@link Block}。
 * 硬度 3、爆炸抗性 9、徒手可挖，挂进 {@code mineable/axe} 以便用斧更快。
 */
public final class TowerWood {

    public static final DeferredBlock<Block> MOUNTED_TOWERWOOD =
            BLOCKS.registerSimpleBlock("mounted_towerwood", towerWood());
    public static final DeferredBlock<Block> ENCASED_TOWERBEAM =
            BLOCKS.registerSimpleBlock("encased_towerbeam", towerWood());
    public static final DeferredBlock<Block> CHISELED_TOWERBEAM =
            BLOCKS.registerSimpleBlock("chiseled_towerbeam", towerWood());
    public static final DeferredBlock<Block> WARNING_TOWERWOOD =
            BLOCKS.registerSimpleBlock("warning_towerwood", towerWood());

    public static final DeferredItem<BlockItem> MOUNTED_TOWERWOOD_ITEM =
            ITEMS.registerSimpleBlockItem(MOUNTED_TOWERWOOD);
    public static final DeferredItem<BlockItem> ENCASED_TOWERBEAM_ITEM =
            ITEMS.registerSimpleBlockItem(ENCASED_TOWERBEAM);
    public static final DeferredItem<BlockItem> CHISELED_TOWERBEAM_ITEM =
            ITEMS.registerSimpleBlockItem(CHISELED_TOWERBEAM);
    public static final DeferredItem<BlockItem> WARNING_TOWERWOOD_ITEM =
            ITEMS.registerSimpleBlockItem(WARNING_TOWERWOOD);

    private static BlockBehaviour.Properties towerWood() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .strength(3.0F, 9.0F)
                .sound(SoundType.WOOD);
    }

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private TowerWood() {}
}
