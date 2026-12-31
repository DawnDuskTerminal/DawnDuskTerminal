package com.dawnduskterminal.modules.equipment.content;

import static com.dawnduskterminal.modules.equipment.registry.EquipmentRegistry.ITEMS;

import com.dawnduskterminal.modules.equipment.item.PhantomShieldItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.registries.DeferredItem;

public final class PhantomShield {
    public static final String ID = "phantom_shield";
    public static final DeferredItem<PhantomShieldItem> ITEM = ITEMS.register(
            ID,
            () -> new PhantomShieldItem(new Item.Properties()
                    .durability(336)
                    .component(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY)));

    private PhantomShield() {}

    public static void touch() {}

    /** 在格挡与护甲结算之后按持有者减伤，双手各持一面盾时也只结算一次。 */
    public static void onDamage(LivingDamageEvent.Pre event) {
        if (event.getNewDamage() > 0 && event.getEntity().isHolding(ITEM.get())) {
            event.setNewDamage(event.getNewDamage() * 0.9F);
        }
    }
}
