package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/**
 * 试验物品模块的 Experiment037：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment037 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_037";

    /** 试验物品 037：高塔镐，钻石级 */
    public static final DeferredItem<PickaxeItem> ITEM = ITEMS.register(
            ID,
            () ->
                    new PickaxeItem(
                            Tiers.DIAMOND,
                            new Item.Properties()
                                    .attributes(PickaxeItem.createAttributes(Tiers.DIAMOND, 1.0F, -2.8F))) {
                        @Override
                        public void appendHoverText(
                                ItemStack stack,
                                Item.TooltipContext context,
                                List<Component> tooltip,
                                TooltipFlag flag) {
                            super.appendHoverText(stack, context, tooltip, flag);
                            ExperimentItemSupport.describe(tooltip, "item.dawnduskterminal.experiment_037.desc");
                        }
                    });

    /** 触发本类静态初始化：注册字段只有在这一刻才会进入注册表 */
    public static void touch() {}

    private Experiment037() {}
}
