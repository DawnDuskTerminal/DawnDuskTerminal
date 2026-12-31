package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.block.CycadLeavesBlock;
import com.dawnduskterminal.modules.terrain.block.CycadStemBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

public final class Cycad {
    public static final String ID = "cycad";
    public static final DeferredBlock<Block> STEM = BLOCKS.registerBlock(
            ID + "_stem",
            CycadStemBlock::new,
            BlockBehaviour.Properties.of().noOcclusion().strength(2).sound(SoundType.WOOD));
    public static final DeferredBlock<Block> LEAVES = BLOCKS.registerBlock(
            ID + "_leaves",
            CycadLeavesBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(0.2F)
                    .sound(SoundType.GRASS)
                    .noCollission()
                    .noOcclusion());
    public static final DeferredItem<Item> LEAF = ITEMS.registerSimpleItem(ID + "_leaf");
    public static final DeferredItem<BlockItem> STEM_ITEM = ITEMS.registerSimpleBlockItem(STEM);

    public static void touch() {}

    private Cycad() {}
}
