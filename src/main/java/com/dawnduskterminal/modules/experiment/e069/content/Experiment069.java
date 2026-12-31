package com.dawnduskterminal.modules.experiment.e069.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCKS;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCK_ENTITIES;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.content.ExperimentItemSupport;
import com.dawnduskterminal.modules.experiment.e069.Experiment069Block;
import com.dawnduskterminal.modules.experiment.e069.Experiment069BlockEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment069：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment069 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_069";

    /**
     * 试验物品 069：反建器那一档里更高级的第二台，压出一张 17×17×17 的「更新不处理」场
     *
     * <p>方块属性与 065 同档（3.5 硬度、石头音效、红这一档地图色、要镐子、常亮 15 级光），
     * 地图色用 {@code TERRACOTTA_ORANGE}：比 065 那个 {@code COLOR_ORANGE} 偏棕一档，与 069 那张更暗的贴图
     * 对得上，两台摆在一起在地图上分得清
     *
     * <p>场不扫方块，服务端也不挂 ticker，方块实体只用来登记场心，见 {@link Experiment069Block} 与
     * {@code world/Experiment069Field}；场有多大由 {@code common/CubeFieldMarker} 那圈立方框粒子画出来
     * （客户端画）。贴图只有一张，方块自己发 15 级光
     *
     * <p>掉自身走 {@code data/dawnduskterminal/loot_table/blocks/experiment_069.json}
     */
    public static final DeferredBlock<Experiment069Block> BLOCK = BLOCKS.registerBlock(
            ID,
            Experiment069Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .requiresCorrectToolForDrops()
                    .strength(3.5F)
                    .sound(SoundType.STONE)
                    .lightLevel(state -> 15));

    /** 试验物品 069：那台让方块更新不处理的机器的物品形态，放下来就是 {@link #BLOCK} */
    public static final DeferredItem<BlockItem> ITEM =
            ITEMS.register(ID, () -> ExperimentItemSupport.describedBlock(BLOCK.get()));

    /** 试验物品 069 的方块实体：同样只为登记「更新不处理」那张场的场心，见 {@link Experiment069BlockEntity} */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Experiment069BlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    ID,
                    () -> BlockEntityType.Builder.of(Experiment069BlockEntity::new, Experiment069.BLOCK.get())
                            .build(null));

    private Experiment069() {}
}
