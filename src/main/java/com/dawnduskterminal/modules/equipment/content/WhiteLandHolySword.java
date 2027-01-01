package com.dawnduskterminal.modules.equipment.content;

import com.dawnduskterminal.modules.equipment.block.WhiteLandHolySwordBlock;
import com.dawnduskterminal.modules.equipment.item.WhiteLandHolySwordItem;
import com.dawnduskterminal.modules.equipment.registry.EquipmentRegistry;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

public final class WhiteLandHolySword {
    public static final String ID = "white_land_holy_sword";
    public static final DeferredBlock<WhiteLandHolySwordBlock> BLOCK = EquipmentRegistry.BLOCKS.registerBlock(
            ID,
            WhiteLandHolySwordBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(1.5F)
                    .sound(SoundType.METAL)
                    .noCollission()
                    .pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<WhiteLandHolySwordItem> ITEM =
            EquipmentRegistry.ITEMS.register(ID, () -> new WhiteLandHolySwordItem(new Item.Properties().stacksTo(1)));

    public static void touch() {}

    private WhiteLandHolySword() {}
}
