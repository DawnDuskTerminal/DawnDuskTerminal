package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.equipment.item.ThrustSpearItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment032：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment032 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_032";

    /** 试验物品 032、033：按住右键架起来突刺的长矛，行为在 {@link ThrustSpearItem} */
    public static final DeferredItem<ThrustSpearItem> ITEM =
            ITEMS.register(ID, () -> new ThrustSpearItem(new Item.Properties().durability(250)));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment032() {}
}
