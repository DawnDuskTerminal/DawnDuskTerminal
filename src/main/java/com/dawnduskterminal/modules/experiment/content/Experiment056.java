package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCKS;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCK_ENTITIES;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.block.Experiment056Block;
import com.dawnduskterminal.modules.experiment.block.entity.Experiment056BlockEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment056：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment056 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_056";

    /**
     * 试验物品 056：残响，按下后按当前曲式奏出一段音，音高与节奏由方块实体逐 tick 推进
     *
     * <p>属性取 2.5 硬度与金属音效，不遮挡相邻面：模型本身是竖立的共鸣箱，透出光才像乐器
     */
    public static final DeferredBlock<Experiment056Block> BLOCK = BLOCKS.registerBlock(
            ID,
            Experiment056Block::new,
            BlockBehaviour.Properties.of().strength(2.5F).sound(SoundType.METAL).noOcclusion());

    /** 056 的方块物品 */
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    /** 056 的方块实体：曲式、音阶与上一次奏出的音都在这里 */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Experiment056BlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    ID,
                    () -> BlockEntityType.Builder.of(Experiment056BlockEntity::new, BLOCK.get())
                            .build(null));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment056() {}
}
