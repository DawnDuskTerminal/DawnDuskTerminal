package com.dawnduskterminal.modules.equipment.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TooltipFlag;
import twilightforest.init.TFItems;

import java.util.List;

public final class PhantomShieldItem extends ShieldItem {
    public PhantomShieldItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack ingredient) {
        return ingredient.is(TFItems.KNIGHTMETAL_INGOT.get());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.dawnduskterminal.phantom_shield")
                .withStyle(ChatFormatting.GRAY));
    }
}
