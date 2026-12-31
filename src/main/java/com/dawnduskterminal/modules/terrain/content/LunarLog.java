package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

public final class LunarLog {
    public static final String ID = "lunar_log";
    public static final DeferredBlock<Block> LOG = BLOCKS.registerBlock(
            ID,
            Block::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2)
                    .sound(SoundType.WOOD)
                    .lightLevel(state -> 7)
                    .emissiveRendering((state, level, pos) -> true));
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(LOG);

    public static void touch() {}

    private LunarLog() {}
}
