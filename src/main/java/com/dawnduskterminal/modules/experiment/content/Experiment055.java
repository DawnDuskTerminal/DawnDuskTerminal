package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.item.Experiment055Item;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment055：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment055 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_055";

    /**
     * 试验物品 055：按住右键慢慢充能的那个场，充能 5 秒里影响半径从 0 涨到
     * {@value com.dawnduskterminal.modules.experiment.item.BeetrootProcess#MAX_RADIUS} 格、伤害系数涨到
     * {@value com.dawnduskterminal.modules.experiment.item.BeetrootProcess#MAX_DAMAGE_FACTOR}，
     * 圈内活物每 tick 挨 {@code 系数 × (半径 − 距离)}，充满之后连自己也在掉血；每秒还把半径内的群系
     * 刷成 {@code dawnduskterminal:old_growth_birch_forest}
     *
     * <p>整个过程在 {@link com.dawnduskterminal.modules.experiment.item.BeetrootProcess}，挂在服务端 tick 上推进
     * （与 043、066、095 同一个做法）。{@value Experiment055Item#DURABILITY} 点耐久，每秒扣 1 点，
     * 从头按到尾 5 分钟
     */
    public static final DeferredItem<Experiment055Item> ITEM = ITEMS.register(
            ID, () -> new Experiment055Item(new Item.Properties().durability(Experiment055Item.DURABILITY)));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment055() {}
}
