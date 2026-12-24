package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.item.Experiment020Item;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment020：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment020 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_020";

    /**
     * 试验物品 020 的食物属性：20 点饥饿、20 点饱和度
     *
     * <p>系数还是 0.5：系数 × 饥饿 × 2 = 0.5 × 20 × 2 = 20.0。20 点饥饿就是整条饥饿条，
     * 饱和度的上限也正好是 20，所以这一口直接吃满
     */
    private static final FoodProperties EXPERIMENT_020_FOOD =
            new FoodProperties.Builder().nutrition(20).saturationModifier(0.5F).build();

    /**
     * 试验物品 020：20 点饥饿、20 点饱和度的食物，吃完随机给 0~3 个效果，每个 10~300 秒
     *
     * <p>摇效果的逻辑在 {@link Experiment020Item}：随机表进不了 {@code FoodProperties}（那张表是固定的、
     * 还会写进 tooltip），只能在吃完那一刻现摇
     */
    public static final DeferredItem<Experiment020Item> ITEM =
            ITEMS.register(ID, () -> new Experiment020Item(new Item.Properties().food(EXPERIMENT_020_FOOD)));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment020() {}
}
