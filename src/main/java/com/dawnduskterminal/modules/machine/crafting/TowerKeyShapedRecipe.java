package com.dawnduskterminal.modules.machine.crafting;

import com.dawnduskterminal.registry.RecipeSerializerRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import twilightforest.init.TFItems;

public final class TowerKeyShapedRecipe extends ShapedRecipe {
    public static final MapCodec<TowerKeyShapedRecipe> CODEC =
            ShapedRecipe.Serializer.CODEC.xmap(TowerKeyShapedRecipe::new, recipe -> recipe);
    public static final StreamCodec<RegistryFriendlyByteBuf, TowerKeyShapedRecipe> STREAM_CODEC =
            ShapedRecipe.Serializer.STREAM_CODEC.map(TowerKeyShapedRecipe::new, recipe -> recipe);

    private TowerKeyShapedRecipe(ShapedRecipe recipe) {
        super(
                recipe.getGroup(),
                recipe.category(),
                recipe.pattern,
                recipe.getResultItem(null),
                recipe.showNotification());
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = super.getRemainingItems(input);
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.is(TFItems.TOWER_KEY.get())) {
                remaining.set(slot, stack.copyWithCount(1));
            }
        }
        return remaining;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return RecipeSerializerRegistry.TOWER_KEY_SHAPED.get();
    }
}
