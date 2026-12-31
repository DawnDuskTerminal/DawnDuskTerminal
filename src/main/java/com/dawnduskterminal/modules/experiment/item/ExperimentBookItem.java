package com.dawnduskterminal.modules.experiment.item;

import com.dawnduskterminal.modules.experiment.content.ExperimentItemSupport;
import com.dawnduskterminal.modules.experiment.registry.DataComponentRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Locale;

/** 042 与 079 各自共用一个物品编号，书籍的来源随物品栈保存。 */
public final class ExperimentBookItem extends Item {
    public enum Origin implements StringRepresentable {
        BLANK,
        CHEST,
        COPY;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public ExperimentBookItem() {
        super(new Properties());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        ExperimentItemSupport.describe(tooltip, getDescriptionId() + ".desc");
    }

    @Override
    public String getDescriptionId(ItemStack stack) {
        return stack.get(DataComponentRegistry.BOOK_ORIGIN) == Origin.BLANK
                ? getDescriptionId() + ".blank"
                : getDescriptionId();
    }
}
