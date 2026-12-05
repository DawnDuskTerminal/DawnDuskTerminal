package com.dawnduskterminal.modules.experiment.content;

import com.dawnduskterminal.modules.experiment.item.UnknownMeatItem;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment061：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment061 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_061";

    /**
     * 试验物品 061、070、074：三块不明肉块，同一份规格
     *
     * <p>2 点饥饿、0.3 的饱和度系数，吃下时三成概率饥饿 30 秒、三成概率中毒 5 秒；数值与概率的来源、以及
     * 为什么不另写物品类去摇效果，都在 {@link UnknownMeatItem}。三块肉只差贴图，描述行都是「不明肉块」
     */
    public static final DeferredItem<UnknownMeatItem> ITEM = ExperimentItemSupport.unknownMeat(ID);

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment061() {}
}
