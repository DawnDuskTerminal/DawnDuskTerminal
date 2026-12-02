package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ModExperiments.ITEMS;

import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment104：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment104 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_104";

    /**
     * 试验物品 104 一口的数值：10 与 0.6，也就是 10 点饥饿、饱食度 12.0，等于两块烤马铃薯
     * （一块烤马铃薯是 5 与 0.6，即 5 点饥饿、饱食度 6.0）
     *
     * <p>一个 104 能吃两口，两口合起来 20 点饥饿、饱食度 24.0，等于四块烤马铃薯
     */
    private static final FoodProperties EXPERIMENT_104_BITE =
            new FoodProperties.Builder().nutrition(10).saturationModifier(0.6F).build();

    /**
     * 试验物品 104 的半块：第二口，嚼完东西就没了
     *
     * <p>必须写在 {@link #EXPERIMENT_104} 前面：104 的食物属性在注册回调里现取半块的物品栈
     * （{@code usingConvertsTo}），那时半块得已经在注册表里，而 {@code DeferredRegister} 是照插入顺序注册的
     */
    public static final DeferredItem<Item> HALF = ITEMS.register(
            ID + "_half", () -> new Item(new Item.Properties().stacksTo(1).food(EXPERIMENT_104_BITE)));

    /**
     * 试验物品 104：一个能吃两口，不可堆叠
     *
     * <p>第一口把剩下那半换成 {@link #HALF}：{@code usingConvertsTo} 与原版蜂蜜瓶换玻璃瓶
     * 走同一条路（{@code Player#eat} 里换栈），第二口连半块一起嚼掉
     */
    public static final DeferredItem<Item> ITEM = ITEMS.register(
            ID,
            () -> new Item(new Item.Properties()
                    .stacksTo(1)
                    .food(new FoodProperties.Builder()
                            .nutrition(10)
                            .saturationModifier(0.6F)
                            .usingConvertsTo(HALF)
                            .build())));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment104() {}
}
