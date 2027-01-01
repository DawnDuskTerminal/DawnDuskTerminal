package com.dawnduskterminal.modules.experiment.item;

import com.dawnduskterminal.modules.experiment.content.Experiment036;
import com.dawnduskterminal.modules.experiment.content.Experiment037;
import com.dawnduskterminal.modules.experiment.content.Experiment038;
import com.dawnduskterminal.modules.experiment.content.Experiment040;
import com.dawnduskterminal.modules.experiment.content.Experiment041;
import com.dawnduskterminal.modules.experiment.content.Experiment046;
import com.dawnduskterminal.modules.material.content.Materials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** 高塔工具、高塔护甲与试验物品 046 共用的维修规则。 */
public final class ExperimentRepair {
    private ExperimentRepair() {}

    public static boolean isIngredient(ItemStack stack) {
        return stack.is(Materials.CARMINITE_INGOT.get())
                || stack.is(Materials.SCARLET_MOLYBDENUM_INGOT.get())
                || stack.is(Materials.HUI_INGOT.get());
    }

    /** 砷铅铁恢复四分之一，绯色钼恢复一半，䤧直接补满。 */
    public static int restoreAmount(int maxDamage, ItemStack ingredient) {
        if (ingredient.is(Materials.HUI_INGOT.get())) {
            return maxDamage;
        }
        if (ingredient.is(Materials.SCARLET_MOLYBDENUM_INGOT.get())) {
            return Math.max(1, maxDamage / 2);
        }
        if (ingredient.is(Materials.CARMINITE_INGOT.get())) {
            return Math.max(1, maxDamage / 4);
        }
        return 0;
    }

    public static boolean isTarget(ItemStack stack) {
        Item item = stack.getItem();
        return item == Experiment036.ITEM.get()
                || item == Experiment037.ITEM.get()
                || item == Experiment038.ITEM.get()
                || item == Experiment040.ITEM.get()
                || item == Experiment041.ITEM.get()
                || item == Experiment046.ITEM.get()
                || item instanceof ExperimentArmorItem;
    }
}
