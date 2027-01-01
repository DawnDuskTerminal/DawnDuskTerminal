package com.dawnduskterminal.modules.experiment.content;

import static com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry.ITEMS;

import com.dawnduskterminal.modules.experiment.item.ExperimentRepair;
import com.dawnduskterminal.modules.experiment.upgrade.TowerGuard;
import com.dawnduskterminal.modules.experiment.upgrade.TrapItemPull;
import com.dawnduskterminal.modules.experiment.upgrade.UpgradeSlot;
import com.dawnduskterminal.registry.AttachmentRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;
import java.util.function.Supplier;

/**
 * 试验物品模块的 Experiment036：全部形式在这里注册，注册名与属性同屏。
 */
public final class Experiment036 {

    /** 本内容类的注册名，全部条目都由它拼出来 */
    public static final String ID = "experiment_036";

    /** 剑和工具共用的牵引状态只附着于本次捕获的掉落物，不写入存档。 */
    public static final Supplier<AttachmentType<TrapItemPull>> TRAP_PULL = AttachmentRegistry.ATTACHMENTS.register(
            ID + "_trap_pull",
            () -> AttachmentType.<TrapItemPull>builder(() -> {
                        throw new IllegalStateException("A trap pull requires a player");
                    })
                    .build());

    /** 试验物品 036：高塔剑，钻石级，行为与数值照原版钻石剑 */
    public static final DeferredItem<SwordItem> ITEM = ITEMS.register(
            ID,
            () ->
                    new SwordItem(
                            Tiers.DIAMOND,
                            new Item.Properties().attributes(SwordItem.createAttributes(Tiers.DIAMOND, 3.0F, -2.4F))) {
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
                            ExperimentItemSupport.describe(tooltip, "item.dawnduskterminal.experiment_036.desc");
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

    private Experiment036() {}
}
