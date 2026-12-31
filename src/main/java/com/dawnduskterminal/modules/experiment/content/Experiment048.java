package com.dawnduskterminal.modules.experiment.content;

import com.dawnduskterminal.modules.experiment.item.ExperimentArmorItem;
import net.minecraft.world.item.ArmorItem;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * 试验物品模块的 Experiment048：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment048 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_048";

    public static final DeferredItem<ExperimentArmorItem> ITEM =
            ExperimentItemSupport.armor(ID, ArmorItem.Type.CHESTPLATE);

    private Experiment048() {}
}
