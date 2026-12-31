package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

public final class Jupitrooms {
    public static final String ID = "jupitrooms";
    public static final DeferredBlock<RotatedPillarBlock> STEM = BLOCKS.registerBlock(
            ID + "_stem", RotatedPillarBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CRIMSON_STEM));
    // 菌盖采用疣块的实体表面，只有下垂的条带使用透明像素。
    public static final DeferredBlock<Block> LEAVES =
            BLOCKS.registerSimpleBlock(ID + "_leaves", BlockBehaviour.Properties.ofFullCopy(Blocks.NETHER_WART_BLOCK));
    public static final DeferredItem<BlockItem> STEM_ITEM = ITEMS.registerSimpleBlockItem(STEM);
    public static final DeferredItem<BlockItem> LEAVES_ITEM = ITEMS.registerSimpleBlockItem(LEAVES);

    public static void touch() {}

    private Jupitrooms() {}
}
