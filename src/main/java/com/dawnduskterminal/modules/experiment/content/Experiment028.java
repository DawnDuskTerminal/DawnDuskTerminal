package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.BLOCKS;
import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.BLOCK_ENTITIES;
import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.ITEMS;

import com.dawnduskterminal.modules.experiment.block.Experiment028Block;
import com.dawnduskterminal.modules.experiment.block.entity.Experiment028BlockEntity;
import com.dawnduskterminal.modules.portal.block.CanocanGlassBlock;
import com.dawnduskterminal.modules.portal.content.Canocan;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** 试验物品 028 由苍穹罐采集，用于合成后返还空罐。 */
public final class Experiment028 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_028";

    public static final int LIGHT = 5;
    public static final DeferredBlock<Experiment028Block> BLOCK = BLOCKS.registerBlock(
            ID, Experiment028Block::new, CanocanGlassBlock.glassProperties().lightLevel(state -> LIGHT));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<Experiment028BlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register(
                    ID,
                    () -> BlockEntityType.Builder.of(Experiment028BlockEntity::new, BLOCK.get())
                            .build(null));

    public static final DeferredItem<Item> ITEM =
            ITEMS.register(ID, () -> new BlockItem(BLOCK.get(), new Item.Properties()) {
                @Override
                public String getDescriptionId() {
                    return getOrCreateDescriptionId();
                }

                @Override
                public boolean hasCraftingRemainingItem(ItemStack stack) {
                    return true;
                }

                @Override
                public ItemStack getCraftingRemainingItem(ItemStack stack) {
                    return new ItemStack(Canocan.ITEM.get());
                }
            });

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment028() {}
}
