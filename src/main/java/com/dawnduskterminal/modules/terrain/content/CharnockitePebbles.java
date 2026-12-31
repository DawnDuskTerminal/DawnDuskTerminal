package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.block.CharnockitePebblesBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

public final class CharnockitePebbles {
    public static final String ID = "charnockite_pebbles";
    public static final DeferredBlock<CharnockitePebblesBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            CharnockitePebblesBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(1.5F, 6)
                    .sound(SoundType.DEEPSLATE)
                    .dynamicShape()
                    .noOcclusion()
                    .offsetType(BlockBehaviour.OffsetType.XZ));
    public static final DeferredItem<BlockItem> BLOCK_ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    public static void touch() {}

    private CharnockitePebbles() {}
}
