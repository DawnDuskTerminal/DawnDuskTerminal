package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.equipment.item.ThrustSpearItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment033：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment033 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_033";

    public static final DeferredItem<ThrustSpearItem> ITEM =
            ITEMS.register(ID, () -> new ThrustSpearItem(new Item.Properties().durability(250)));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment033() {}
}
