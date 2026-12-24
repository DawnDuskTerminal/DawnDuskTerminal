package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/** 试验物品 003：没有行为，只有图标与名字 */
public final class Experiment003 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_003";

    /** 试验物品 003：图标已有自己那张，描述行见语言文件 */
    public static final DeferredItem<Item> ITEM = ITEMS.register(ID, () -> new Item(new Item.Properties()) {
        @Override
        public void appendHoverText(
                ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
            super.appendHoverText(stack, context, tooltip, flag);
            ExperimentItemSupport.describe(tooltip, "item.dawnduskterminal.experiment_003.desc");
        }
    });

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment003() {}
}
