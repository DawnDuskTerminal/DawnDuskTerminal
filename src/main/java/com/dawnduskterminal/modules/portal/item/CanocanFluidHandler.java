package com.dawnduskterminal.modules.portal.item;

import com.dawnduskterminal.modules.machine.content.ScorchingTwilight;
import com.dawnduskterminal.modules.portal.content.Canocan;
import com.dawnduskterminal.modules.portal.content.PortalFluid;
import com.dawnduskterminal.registry.ModScorchingTwilight;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** 手持容器与方块掉落共用同一套物品转换规则。 */
public final class CanocanFluidHandler extends FluidTank implements IFluidHandlerItem {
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
            if (fluid.is(PortalFluid.FLUID.get())) return new ItemStack(Canocan.BUCKET.get());
            if (fluid.is(ModScorchingTwilight.SOURCE.get())) return new ItemStack(ScorchingTwilight.ITEM.get());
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
