package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCKS;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.block.Experiment019Block;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment019：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment019 {

    /** 这一件的注册名，方块、物品与花盆形态都由它拼出来 */
    public static final String ID = "experiment_019";

    /**
     * 试验物品 019 摆下来的样子：一丛植物，行为在 {@link Experiment019Block}
     *
     * <p>属性照原版花与草那一套：{@code PLANT} 地图色、{@code instabreak}（空手一下就掉）、{@code GRASS} 音效、
     * {@code noCollission}、随机 XZ 偏移、{@code DESTROY} 推挤反应。掉自身走
     * {@code data/dawnduskterminal/loot_table/blocks/experiment_019.json}
     */
    public static final DeferredBlock<Experiment019Block> BLOCK = BLOCKS.registerBlock(
            ID,
            Experiment019Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PLANT)
                    .randomTicks()
                    .noCollission()
                    .instabreak()
                    .sound(SoundType.GRASS)
                    .offsetType(BlockBehaviour.OffsetType.XZ)
                    .pushReaction(PushReaction.DESTROY));

    /**
     * 试验物品 019 栽进花盆里的样子
     *
     * <p>「能不能塞进花盆」在原版只有一条路：{@code FlowerPotBlock} 构造时把自己连同被栽的方块一起登记进
     * 那张私有静态表 {@code POTTED_BY_CONTENT}，{@code useItemOn} 拿着手上的方块去查表，查不到就当空气。
     * 所以这里注册的是原版的 {@link FlowerPotBlock}，被栽的方块是 {@link #BLOCK}
     *
     * <p>方块属性照 {@code Blocks#flowerPot} 那一行：{@code instabreak}（空手一下就掉）、{@code noOcclusion}、
     * {@code DESTROY} 推挤反应。模型 {@code models/block/potted_experiment_019.json} 继承
     * {@code minecraft:block/flower_pot_cross} 并指向那丛植物自己的贴图，
     * 敲下来掉「空花盆 + 那丛植物」，见 {@code data/dawnduskterminal/loot_table/blocks/potted_experiment_019.json}
     *
     * <p>没有物品形态：原版七个 {@code potted_*} 也都没有，取回走 {@code useWithoutItem}
     */
    public static final DeferredBlock<FlowerPotBlock> POTTED = BLOCKS.registerBlock(
            "potted_" + ID,
            properties -> new FlowerPotBlock(BLOCK.get(), properties),
            BlockBehaviour.Properties.of().instabreak().noOcclusion().pushReaction(PushReaction.DESTROY));

    /** 试验物品 019：那丛植物的物品形态，放下来就是 {@link #BLOCK} */
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment019() {}
}
