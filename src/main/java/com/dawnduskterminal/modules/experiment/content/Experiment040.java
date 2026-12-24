package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/**
 * 试验物品模块的 Experiment040：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment040 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_040";

    public static final DeferredItem<ShovelItem> ITEM = ITEMS.register(
            ID,
            () ->
                    new ShovelItem(
                            Tiers.DIAMOND,
                            new Item.Properties().attributes(ShovelItem.createAttributes(Tiers.DIAMOND, 1.5F, -3.0F))) {
                        @Override
                        public void appendHoverText(
                                ItemStack stack,
                                Item.TooltipContext context,
                                List<Component> tooltip,
                                TooltipFlag flag) {
                            super.appendHoverText(stack, context, tooltip, flag);
                            ExperimentItemSupport.describe(tooltip, "item.dawnduskterminal.experiment_040.desc");
                        }
                    });

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment040() {}
}
