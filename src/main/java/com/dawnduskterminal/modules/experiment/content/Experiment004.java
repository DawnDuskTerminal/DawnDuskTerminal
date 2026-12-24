package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCKS;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.BLOCK_ENTITIES;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;
import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.MENUS;

import com.dawnduskterminal.modules.experiment.block.Experiment004Block;
import com.dawnduskterminal.modules.experiment.block.entity.Experiment004BlockEntity;
import com.dawnduskterminal.modules.experiment.inventory.Experiment004Menu;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment004：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment004 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_004";

    /**
     * 试验物品 004：照熔炉工作的那一台
     *
     * <p>属性逐条照抄原版熔炉（{@code Blocks.FURNACE}）的注册参数：{@code mapColor(STONE)}、
     * {@code requiresCorrectToolForDrops()}、3.5 硬度、石头音效，烧着时 13 级光
     * （原版 {@code litBlockEmission(13)} 写死了 {@code BlockStateProperties.LIT}，这里用的正是
     * {@link AbstractFurnaceBlock#LIT}，所以直接写一行 lambda）
     *
     * <p>方块模型、方块实体与界面见 {@link Experiment004Block}、
     * {@code Experiment004BlockEntity}、{@code Experiment004Menu}；掉自身走
     * {@code data/dawnduskterminal/loot_table/blocks/experiment_004.json}
     */
    public static final DeferredBlock<Experiment004Block> BLOCK = BLOCKS.registerBlock(
            ID,
            Experiment004Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .requiresCorrectToolForDrops()
                    .strength(3.5F)
                    .sound(SoundType.STONE)
                    .lightLevel(state -> state.getValue(AbstractFurnaceBlock.LIT) ? 13 : 0));

    /** 试验物品 004：那台熔炉的物品形态，放下来就是 {@link #BLOCK} */
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Experiment004BlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    ID,
                    () -> BlockEntityType.Builder.of(Experiment004BlockEntity::new, Experiment004.BLOCK.get())
                            .build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<Experiment004Menu>> MENU =
            MENUS.register(ID, () -> new MenuType<>(Experiment004Menu::new, FeatureFlags.DEFAULT_FLAGS));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment004() {}
}
