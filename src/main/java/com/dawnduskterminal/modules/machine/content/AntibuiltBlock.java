package com.dawnduskterminal.modules.machine.content;

import static com.dawnduskterminal.modules.machine.registry.MachineRegistry.ITEMS;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import twilightforest.init.TFBlocks;

public final class AntibuiltBlock {
    public static final String ID = "antibuilt_block";
    public static final DeferredItem<BlockItem> ITEM =
            ITEMS.register(ID, () -> new BlockItem(TFBlocks.ANTIBUILT_BLOCK.get(), new Item.Properties()));

    public static void touch() {}

    private AntibuiltBlock() {}
}
