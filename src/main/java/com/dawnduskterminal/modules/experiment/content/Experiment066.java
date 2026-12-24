package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.item.Experiment066Item;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment066：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment066 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_066";

    /**
     * 试验物品 066：那本手持式的恶魂陷阱书，单击右键沿视线压出一条 6 秒的走廊，里面的活物被拽住、每 tick
     * 试一次 7 点（无敌帧自己排成每 0.5 秒一下），整套在 {@link Experiment066Item} 与
     * {@link com.dawnduskterminal.modules.experiment.item.GhastTrapProcess} 里
     *
     * <p>不需要充能（暮色那块方块要先杀恶魂才充得上）；场不挑对象，怪物、动物、玩家都会中招，所以也能装到
     * 敌怪身上去打玩家。冷却 120 + 60 = 180 tick，64 点耐久，一次扣 1 点
     */
    public static final DeferredItem<Experiment066Item> ITEM = ITEMS.register(
            ID, () -> new Experiment066Item(new Item.Properties().durability(Experiment066Item.DURABILITY)));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment066() {}
}
