package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.item.Experiment027Item;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment027：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment027 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_027";

    /** 试验物品 027：按住右键在视线命中的方块面上每 tick 画一个红石点，行为在 {@link Experiment027Item} */
    public static final DeferredItem<Experiment027Item> ITEM =
            ITEMS.register(ID, () -> new Experiment027Item(new Item.Properties()));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment027() {}
}
