package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.item.ExperimentRepair;
import com.dawnduskterminal.modules.experiment.upgrade.TowerGuard;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeSlot;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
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
                        public boolean isValidRepairItem(ItemStack stack, ItemStack ingredient) {
                            return ExperimentRepair.isIngredient(ingredient);
                        }

                        @Override
                        public void appendHoverText(
                                ItemStack stack,
                                Item.TooltipContext context,
                                List<Component> tooltip,
                                TooltipFlag flag) {
                            super.appendHoverText(stack, context, tooltip, flag);
                            ExperimentItemSupport.describe(tooltip, "item.dawnduskterminal.experiment_037.desc");
                            UpgradeSlot.describe(stack, tooltip);
                        }

                        @Override
                        public UseAnim getUseAnimation(ItemStack stack) {
                            return TowerGuard.enabled(stack) ? UseAnim.BLOCK : super.getUseAnimation(stack);
                        }

                        @Override
                        public int getUseDuration(ItemStack stack, LivingEntity entity) {
                            return TowerGuard.enabled(stack) ? 72000 : super.getUseDuration(stack, entity);
                        }
                    });

    private Experiment037() {}
}
