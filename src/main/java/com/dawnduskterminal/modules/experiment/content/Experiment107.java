package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.item.Experiment107Item;
import com.dawnduskterminal.modules.food.registry.SusCakeRegistry;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment107：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment107 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_107";

    /** 红丝绒那一块在 {@link SusCakeRegistry#susCakes()} 里的键，试验物品 107 用它 */
    private static final String RED_VELVET_CAKE = "sus_redvelvet_cake";

    /**
     * 试验物品 107：整块的可疑的红丝绒蛋糕
     *
     * <p>一件方块物品，不带食物组件：右键摆下来的就是满的 8 片（{@code omnomnom=0}，一片那件摆下来只剩 1 片），
     * 要吃就照方块那一套一片一片吃。行为在 {@link Experiment107Item}，方块仍是 {@code sus_redvelvet_cake}
     */
    public static final DeferredItem<Experiment107Item> ITEM = ITEMS.register(
            ID,
            () -> new Experiment107Item(
                    SusCakeRegistry.susCakes().get(RED_VELVET_CAKE).get(), new Item.Properties()));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment107() {}
}
