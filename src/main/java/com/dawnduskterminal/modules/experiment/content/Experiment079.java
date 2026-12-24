package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/** 试验物品 079：没有行为，只有图标与名字 */
public final class Experiment079 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_079";

    /** 图标已有自己那张 */
    public static final DeferredItem<Item> ITEM = ITEMS.registerSimpleItem(ID, new Item.Properties());

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment079() {}
}
