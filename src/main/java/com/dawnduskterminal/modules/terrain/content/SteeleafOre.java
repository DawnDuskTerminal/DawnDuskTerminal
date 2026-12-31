package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.block.SteeleafOreBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

public final class SteeleafOre {
    private static final String MATERIAL = "steeleaf";
    public static final String ID = MATERIAL + "_ore";
    public static final DeferredBlock<SteeleafOreBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            SteeleafOreBlock::new,
            BlockBehaviour.Properties.of().strength(1).sound(SoundType.GRAVEL));
    public static final DeferredItem<Item> FRAGMENT = ITEMS.registerSimpleItem(MATERIAL + "_fragment");
    public static final DeferredItem<BlockItem> BLOCK_ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    public static void touch() {}

    private SteeleafOre() {}
}
