package com.dawnduskterminal.modules.experiment.crafting;

import com.dawnduskterminal.modules.experiment.content.Experiment042;
import com.dawnduskterminal.modules.experiment.content.Experiment043;
import com.dawnduskterminal.modules.experiment.content.Experiment066;
import com.dawnduskterminal.modules.experiment.content.Experiment079;
import com.dawnduskterminal.modules.experiment.content.ExpowheelFleshbook;
import com.dawnduskterminal.modules.experiment.e057.content.Experiment057;
import com.dawnduskterminal.modules.experiment.e095.content.Experiment095;
import com.dawnduskterminal.modules.experiment.item.ExperimentBookItem;
import com.dawnduskterminal.modules.experiment.item.ExperimentBookItem.Origin;
import com.dawnduskterminal.modules.experiment.registry.DataComponentRegistry;
import com.dawnduskterminal.registry.RecipeSerializerRegistry;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public final class BookRepairRecipe extends CustomRecipe {
    public BookRepairRecipe(CraftingBookCategory category) {
        super(category);
    }

    private static ItemStack weapon(CraftingInput input) {
        if (input.ingredientCount() != 2) return ItemStack.EMPTY;
        ItemStack book = ItemStack.EMPTY;
        ItemStack weapon = ItemStack.EMPTY;
        for (var stack : input.items()) {
            if (stack.getItem() instanceof ExperimentBookItem) book = stack;
            else if (stack.isDamaged()) weapon = stack;
        }
        var origin = book.get(DataComponentRegistry.BOOK_ORIGIN);
        if (origin != Origin.CHEST && origin != Origin.COPY) return ItemStack.EMPTY;
        if (book.is(Experiment042.ITEM.get())
                && (weapon.is(Experiment043.ITEM.get())
                        || weapon.is(Experiment057.ITEM.get())
                        || weapon.is(Experiment066.ITEM.get()))) return weapon;
        if (book.is(Experiment079.ITEM.get())
                && (weapon.is(Experiment095.ITEM.get()) || weapon.is(ExpowheelFleshbook.ITEM.get()))) return weapon;
        return ItemStack.EMPTY;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !weapon(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        var result = weapon(input).copyWithCount(1);
        if (!result.isEmpty()) result.setDamageValue(0);
        return result;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return RecipeSerializerRegistry.BOOK_REPAIR.get();
    }
}
