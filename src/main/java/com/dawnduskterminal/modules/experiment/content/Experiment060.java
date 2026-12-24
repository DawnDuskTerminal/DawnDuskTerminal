package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.item.Experiment060Item;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment060：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment060 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_060";

    /**
     * 试验物品 060：金探针，单击右键往下探一层，报出石头与沙土层下面第一块别的东西
     *
     * <p>起点是使用者正下方那一格，先找到第一块石头类方块，再往下跳过石头与沙土，
     * 停在第一块既不是石头、也不是沙土的方块上，actionbar 报它的名字——空气也算结果。
     * 扫到世界底部还没结果就报「下方没有东西」。
     * 探到了才扣 1 点耐久，{@value com.dawnduskterminal.modules.experiment.item.Experiment060Item#DURABILITY} 点；
     * 判定与扫描都在 {@link Experiment060Item#probe}
     */
    public static final DeferredItem<Experiment060Item> ITEM = ITEMS.register(
            ID, () -> new Experiment060Item(new Item.Properties().durability(Experiment060Item.DURABILITY)));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment060() {}
}
