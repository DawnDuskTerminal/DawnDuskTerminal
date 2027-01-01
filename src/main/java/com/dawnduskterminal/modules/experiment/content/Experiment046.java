package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.item.CarminiteStaffItem;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品 046：砷铅铁钼反应权杖
 *
 * <p>注册 ID 仍是不含序号的 {@code carminite_molybdenum_reactor_staff}，行为在
 * {@link CarminiteStaffItem}。
 */
public final class Experiment046 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "carminite_molybdenum_reactor_staff";

    public static final DeferredItem<CarminiteStaffItem> ITEM = ITEMS.register(
            ID,
            () -> new CarminiteStaffItem(
                    new Item.Properties().durability(256).attributes(CarminiteStaffItem.createAttributes())));

    private Experiment046() {}

    /** 创造模式下的铁砧会跳过附魔兼容性检查，因此须在计算结果前拒绝权杖的无限附魔。 */
    public static void onAnvilUpdate(AnvilUpdateEvent event) {
        if (!event.getLeft().is(ITEM.get())) {
            return;
        }
        for (Holder<Enchantment> enchantment :
                EnchantmentHelper.getEnchantmentsForCrafting(event.getRight()).keySet()) {
            if (enchantment.is(Enchantments.INFINITY)) {
                event.setCanceled(true);
                return;
            }
        }
    }
}
