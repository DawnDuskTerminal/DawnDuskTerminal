package com.dawnduskterminal.modules.fluid.item;

import com.dawnduskterminal.modules.fluid.content.Canocan;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;

public final class FilledCanocanItem extends Item {
    public FilledCanocanItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return Canocan.ITEM.get().place(new BlockPlaceContext(context));
    }

    @Override
    public Component getName(ItemStack stack) {
        var fluid = CanocanFluidHandler.contents(stack);
        return fluid.isEmpty()
                ? Canocan.ITEM.get().getName(stack)
                : Component.translatable(getDescriptionId(), fluid.getHoverName(), fluid.getAmount());
    }
}
