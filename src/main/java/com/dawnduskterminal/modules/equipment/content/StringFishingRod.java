package com.dawnduskterminal.modules.equipment.content;

import static com.dawnduskterminal.modules.equipment.registry.EquipmentRegistry.ITEMS;

import com.dawnduskterminal.modules.equipment.item.StringFishingRodItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

public final class StringFishingRod {
    public static final String ID = "string_fishing_rod";
    public static final DeferredItem<StringFishingRodItem> ITEM =
            ITEMS.register(ID, () -> new StringFishingRodItem(new Item.Properties().durability(256)));

    private StringFishingRod() {}

    public static void touch() {}
}
