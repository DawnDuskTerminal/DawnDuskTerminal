package com.dawnduskterminal.modules.experiment.content;

import com.dawnduskterminal.modules.experiment.item.UnknownMeatItem;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment074：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment074 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_074";

    public static final DeferredItem<UnknownMeatItem> ITEM = ExperimentItemSupport.unknownMeat(ID);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment074() {}
}
