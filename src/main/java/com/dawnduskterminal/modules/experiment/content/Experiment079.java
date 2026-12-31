package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.item.ExperimentBookItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/** 血肉书与试验物品 079 共用物品编号。 */
public final class Experiment079 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_079";

    public static final DeferredItem<Item> ITEM = ITEMS.register(ID, ExperimentBookItem::new);

    private Experiment079() {}
}
