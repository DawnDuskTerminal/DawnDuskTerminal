package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCKS;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCK_ENTITIES;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.block.Experiment065Block;
import com.dawnduskterminal.modules.experiment.block.entity.Experiment065BlockEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment065：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment065 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_065";

    /**
     * 试验物品 065：反建器那一档里更高级的一台，压出一张 17×17×17 的「打不出伤害」场
     *
     * <p>方块属性照 052 那一档的塔木机器给：3.5 硬度、石头音效、红这一档地图色，挖它要镐子
     * （进 {@code #minecraft:mineable/pickaxe}）。方块自己发 15 级光，贴图只有一张、直接读满亮；
     * 场有多大由 {@code world/CubeFieldMarker} 那圈立方框粒子画出来（客户端画，服务端不挂 ticker）
     *
     * <p>场没有状态，方块实体只用来登记场心，见 {@link Experiment065Block} 与
     * {@code world/Experiment065Field}；掉自身走 {@code data/dawnduskterminal/loot_table/blocks/experiment_065.json}
     */
    public static final DeferredBlock<Experiment065Block> BLOCK = BLOCKS.registerBlock(
            ID,
            Experiment065Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .requiresCorrectToolForDrops()
                    .strength(3.5F)
                    .sound(SoundType.STONE)
                    .lightLevel(state -> 15));

    /** 试验物品 065：那台让人打不出伤害的机器的物品形态，放下来就是 {@link #BLOCK} */
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    /**
     * 试验物品 065 的方块实体：没有数据，只为在区块载入/卸载时登记与撤掉那张场的场心，
     * 见 {@link Experiment065BlockEntity}
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Experiment065BlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    ID,
                    () -> BlockEntityType.Builder.of(Experiment065BlockEntity::new, Experiment065.BLOCK.get())
                            .build(null));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment065() {}
}
