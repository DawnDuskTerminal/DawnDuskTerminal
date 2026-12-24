package com.dawnduskterminal.modules.machine.content;

import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.BLOCKS;
import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.ITEMS;

import com.dawnduskterminal.modules.machine.block.TowerdevBuiltType2Block;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 机器模块的砷铅铁构建方块二型：建造器二型建出来的那一格，方块与物品形态在这里一并注册。
 */
public final class TowerdevBuiltType2 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "towerdev_built_type2";

    /**
     * 砷铅铁构建方块二型：建造器二型建出来的那一格，与暮色森林那一块的差别见 {@link TowerdevBuiltType2Block}
     *
     * <p>与暮色森林的 {@code built_block} 相比，这一块去掉了 {@code noLootTable}（挖掉掉自己），
     * 硬度也换成本模组反建方块二型那一档 0.3（那一块是 50）：建造器停不下来，方格会一片一片铺开，
     * 50 点硬度意味着拆一格要九秒多。抗性仍是 2000，爆炸炸不掉。
     * 其余照抄：{@code noOcclusion}（贴图带透明）、{@code pushReaction(BLOCK)}、{@code WOOD} 音效
     *
     * <p>贴图两档各一张 8x8 连接图集：{@code towerdev_built_type2_off_connected} 与
     * {@code towerdev_built_type2_on_connected}，邻格判定与 UV 重映射在 {@code MountedTowerWoodModel}；
     * 两档的 16x16 单图是那一张图集里「四面都不接」的那一格，供粒子与物品图标用
     */
    public static final DeferredBlock<TowerdevBuiltType2Block> BLOCK = BLOCKS.registerBlock(
            ID,
            TowerdevBuiltType2Block::new,
            BlockBehaviour.Properties.of()
                    .noOcclusion()
                    .pushReaction(PushReaction.BLOCK)
                    .sound(SoundType.WOOD)
                    .strength(0.3F, 2000.0F));

    /**
     * 砷铅铁构建方块二型：建造器二型建出来的那一格的物品形态，放下来就是 {@link #BLOCK}，
     * 摆下的那一档是暗的（{@code on=false}）
     *
     * <p>暮色森林的 {@code built_block} 没有物品形态、也挖不出东西；这一块两样都有，
     * 主栏目里直接拿得到，挖掉掉自己
     */
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private TowerdevBuiltType2() {}
}
