package com.dawnduskterminal.modules.equipment.content;

import static com.dawnduskterminal.modules.equipment.registry.EquipmentRegistry.ITEMS;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpyglassItem;
import net.neoforged.neoforge.registries.DeferredItem;

public final class GhastSpyglass {
    public static final String ID = "ghast_spyglass";
    public static final DeferredItem<SpyglassItem> ITEM =
            ITEMS.register(ID, () -> new SpyglassItem(new Item.Properties().stacksTo(1)));

    private GhastSpyglass() {}

    public static void touch() {}
}
