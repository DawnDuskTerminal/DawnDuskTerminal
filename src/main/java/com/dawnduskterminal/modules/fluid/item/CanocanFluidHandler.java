package com.dawnduskterminal.modules.fluid.item;

import com.dawnduskterminal.modules.fluid.content.Canocan;
import com.dawnduskterminal.modules.fluid.content.PassionateTwilight;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** 手持容器与方块掉落共用同一套物品转换规则。 */
public final class CanocanFluidHandler extends FluidTank implements IFluidHandlerItem {
    // 装卸流体可能改变物品种类，因此内容变化后须返回新物品栈，不能仅修改原栈的流体组件。
    private ItemStack container;

    public CanocanFluidHandler(ItemStack stack) {
        super(FluidType.BUCKET_VOLUME);
        container = stack;
        setFluid(contents(stack));
    }

    public static FluidStack contents(ItemStack stack) {
        if (stack.getItem() instanceof CanocanBucketItem bucket) {
            return new FluidStack(bucket.content, FluidType.BUCKET_VOLUME);
        }
        return stack.getOrDefault(Canocan.FLUID.get(), SimpleFluidContent.EMPTY).copy();
    }

    public static ItemStack toItem(FluidStack fluid) {
        if (fluid.isEmpty()) return new ItemStack(Canocan.ITEM.get());
        if (fluid.getAmount() == FluidType.BUCKET_VOLUME && fluid.isComponentsPatchEmpty()) {
            if (fluid.is(UnstableLiquid.SOURCE.get())) return new ItemStack(Canocan.PORTAL_BUCKET.get());
            if (fluid.is(PassionateTwilight.SOURCE.get())) return new ItemStack(Canocan.SCORCHING_BUCKET.get());
        }
        ItemStack stack = new ItemStack(Canocan.FILLED.get());
        stack.set(Canocan.FLUID.get(), SimpleFluidContent.copyOf(fluid));
        return stack;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return container.getCount() == 1 ? super.fill(resource, action) : 0;
    }

    @Override
    public FluidStack drain(int amount, FluidAction action) {
        return container.getCount() == 1 ? super.drain(amount, action) : FluidStack.EMPTY;
    }

    @Override
    protected void onContentsChanged() {
        container = toItem(getFluid());
    }

    @Override
    public ItemStack getContainer() {
        return container;
    }
}
