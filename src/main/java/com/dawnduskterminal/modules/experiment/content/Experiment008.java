package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment008：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment008 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_008";

    /**
     * 试验物品 008 的食物属性：5 点饥饿、5 点饱和度
     *
     * <p>{@link FoodProperties} 里存的不是饱和度本身，是饱和度系数，实际给的点数是
     * 系数 × 饥饿 × 2，所以 5 与 0.5 才等于 5 点饥饿、5 点饱和度（对照烤马铃薯：5 与 0.6 → 6.0）。
     * 5 点饥饿是两块生猪排以下、一块熟猪排以上的量
     */
    private static final FoodProperties EXPERIMENT_008_FOOD =
            new FoodProperties.Builder().nutrition(5).saturationModifier(0.5F).build();

    /**
     * 试验物品 008：食物，5 点饥饿、5 点饱和度，吃完东西就没了
     *
     * <p>可堆叠到 64（食物物品的默认值），没有附加效果、也不带「随时可吃」——饥饿满时吃不下，
     * 与原版普通食物一致
     */
    public static final DeferredItem<Item> ITEM =
            ITEMS.register(ID, () -> new Item(new Item.Properties().food(EXPERIMENT_008_FOOD)));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment008() {}
}
