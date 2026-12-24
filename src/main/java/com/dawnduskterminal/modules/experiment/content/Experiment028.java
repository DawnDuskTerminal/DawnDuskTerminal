package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.portal.content.Canocan;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredItem;

/** 试验物品 028 由苍穹罐采集，用于合成后返还空罐。 */
public final class Experiment028 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_028";

    public static final DeferredItem<Item> ITEM = ITEMS.register(ID, () -> new Item(new Item.Properties()) {
        @Override
        public boolean hasCraftingRemainingItem(ItemStack stack) {
            return true;
        }

        @Override
        public ItemStack getCraftingRemainingItem(ItemStack stack) {
            return new ItemStack(Canocan.ITEM.get());
        }
    });

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment028() {}
}
