package com.dawnduskterminal.modules.experiment.item;

import com.dawnduskterminal.modules.experiment.registry.ModDataComponents;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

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
    public String getDescriptionId(ItemStack stack) {
        return stack.get(ModDataComponents.BOOK_ORIGIN) == Origin.BLANK
                ? getDescriptionId() + ".blank"
                : getDescriptionId();
    }
}
