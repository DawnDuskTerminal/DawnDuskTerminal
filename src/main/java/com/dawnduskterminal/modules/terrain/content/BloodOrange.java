package com.dawnduskterminal.modules.terrain.content;

import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.BLOCKS;
import static com.dawnduskterminal.modules.terrain.registry.TerrainRegistry.ITEMS;

import com.dawnduskterminal.modules.terrain.block.BloodOrangeLeavesBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

public final class BloodOrange {
    public static final String ID = "blood_orange";
    public static final DeferredBlock<BloodOrangeLeavesBlock> LEAVES = BLOCKS.registerBlock(
            ID + "_leaves", BloodOrangeLeavesBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES));
    public static final DeferredItem<BlockItem> LEAVES_ITEM = ITEMS.registerSimpleBlockItem(LEAVES);

    public static void touch() {}

    private BloodOrange() {}
}
