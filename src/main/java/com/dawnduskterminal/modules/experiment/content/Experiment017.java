package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.equipment.item.MeleeWeaponItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment017：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment017 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_017";

    /**
     * 试验物品 017：攻击伤害、攻击速度、耐久与附魔值均与 {@link Experiment007#ITEM} 相同。
     *
     * <p>两件物品共用 {@link ExperimentItemSupport#meleeAttributes()} 构造各自的属性组件。
     */
    public static final DeferredItem<Item> ITEM = ITEMS.register(
            ID,
            () -> new MeleeWeaponItem(
                    new Item.Properties().durability(250).attributes(ExperimentItemSupport.meleeAttributes()), 15));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment017() {}
}
