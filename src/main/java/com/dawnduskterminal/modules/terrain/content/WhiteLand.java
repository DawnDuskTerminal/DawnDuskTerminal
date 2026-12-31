package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.block.WhiteTuftBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

public final class WhiteLand {
    public static final String ID = "white_land";
    public static final DeferredBlock<Block> GRASS = BLOCKS.registerSimpleBlock(
            ID + "_grass",
            BlockBehaviour.Properties.ofFullCopy(Blocks.GRASS_BLOCK)
                    .mapColor(net.minecraft.world.level.material.MapColor.SNOW));
    public static final DeferredBlock<WhiteTuftBlock> TUFT = BLOCKS.registerBlock(
            ID + "_tuft",
            WhiteTuftBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.SHORT_GRASS).offsetType(BlockBehaviour.OffsetType.XZ));
    public static final DeferredBlock<DoublePlantBlock> TALL = BLOCKS.registerBlock(
            ID + "_tall_tuft",
            DoublePlantBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.TALL_GRASS).offsetType(BlockBehaviour.OffsetType.XZ));
    public static final DeferredBlock<RotatedPillarBlock> LOG = BLOCKS.registerBlock(
            ID + "_log", RotatedPillarBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.BIRCH_LOG));
    public static final DeferredBlock<LeavesBlock> RED = BLOCKS.registerBlock(
            ID + "_red_leaves", LeavesBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.BIRCH_LEAVES));
    public static final DeferredBlock<LeavesBlock> ORANGE = BLOCKS.registerBlock(
            ID + "_orange_leaves", LeavesBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.BIRCH_LEAVES));
    public static final DeferredItem<BlockItem> GRASS_ITEM = ITEMS.registerSimpleBlockItem(GRASS);
    public static final DeferredItem<BlockItem> TUFT_ITEM = ITEMS.registerSimpleBlockItem(TUFT);
    public static final DeferredItem<BlockItem> TALL_ITEM = ITEMS.registerSimpleBlockItem(TALL);
    public static final DeferredItem<BlockItem> LOG_ITEM = ITEMS.registerSimpleBlockItem(LOG);
    public static final DeferredItem<BlockItem> RED_ITEM = ITEMS.registerSimpleBlockItem(RED);
    public static final DeferredItem<BlockItem> ORANGE_ITEM = ITEMS.registerSimpleBlockItem(ORANGE);

    public static void touch() {}

    private WhiteLand() {}
}
