package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.item.Experiment043Item;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment043：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment043 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_043";

    /**
     * 试验物品 043：单击右键沿视线喷一次火，整套过程在 {@link Experiment043Item} 与
     * {@link com.dawnduskterminal.modules.experiment.item.FireJetProcess} 里
     *
     * <p>64 点耐久，喷一次扣 1 点；可损坏的物品默认不可堆叠（{@code MAX_STACK_SIZE} 缺省是 1）
     */
    public static final DeferredItem<Experiment043Item> ITEM = ITEMS.register(
            ID, () -> new Experiment043Item(new Item.Properties().durability(Experiment043Item.DURABILITY)));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment043() {}
}
