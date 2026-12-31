package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.block.LichenTuftBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

public final class LichenTuft {
    public static final String ID = "lichen_tuft";
    public static final DeferredBlock<LichenTuftBlock> BLOCK = BLOCKS.registerBlock(
            ID,
            LichenTuftBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.SHORT_GRASS)
                    .offsetType(BlockBehaviour.OffsetType.XZ)
                    .lightLevel(state -> 4));
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);

    public static void touch() {}

    private LichenTuft() {}
}
