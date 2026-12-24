package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/**
 * 试验物品模块的 Experiment036：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment036 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_036";

    /** 试验物品 036：高塔剑，钻石级，行为与数值照原版钻石剑 */
    public static final DeferredItem<SwordItem> ITEM = ITEMS.register(
            ID,
            () ->
                    new SwordItem(
                            Tiers.DIAMOND,
                            new Item.Properties().attributes(SwordItem.createAttributes(Tiers.DIAMOND, 3.0F, -2.4F))) {
                        @Override
                        public void appendHoverText(
                                ItemStack stack,
                                Item.TooltipContext context,
                                List<Component> tooltip,
                                TooltipFlag flag) {
                            super.appendHoverText(stack, context, tooltip, flag);
                            ExperimentItemSupport.describe(tooltip, "item.dawnduskterminal.experiment_036.desc");
                        }
                    });

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment036() {}
}
