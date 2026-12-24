package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.equipment.item.CarminiteStaffItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品 046：砷铅铁钼反应权杖
 *
 * <p>注册 ID 仍是不含序号的 {@code carminite_molybdenum_reactor_staff}，行为在
 * {@link CarminiteStaffItem}。
 */
public final class Experiment046 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "carminite_molybdenum_reactor_staff";

    public static final DeferredItem<CarminiteStaffItem> ITEM = ITEMS.register(
            ID,
            () -> new CarminiteStaffItem(
                    new Item.Properties().durability(128).attributes(CarminiteStaffItem.createAttributes())));

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment046() {}
}
