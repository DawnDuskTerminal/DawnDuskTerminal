package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.BLOCKS;
import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.ITEMS;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment001：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment001 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_001";

    /**
     * 试验物品 001：属性和工作台完全一样（{@link net.minecraft.world.level.block.Blocks#CRAFTING_TABLE}
     * 的构造参数逐字照抄），只是没有配方，只能创造栏或命令拿到
     *
     * <p>掉自身的战利品表不走 {@code ofFullCopy}，走本方块自己的
     * {@code data/dawnduskterminal/loot_table/blocks/experiment_001.json}
     */
    public static final DeferredBlock<CraftingTableBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            CraftingTableBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(2.5F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava());

    public static final DeferredItem<BlockItem> ITEM =
            ITEMS.register(ID, () -> ExperimentItemSupport.describedBlock(BLOCK.get()));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment001() {}
}
