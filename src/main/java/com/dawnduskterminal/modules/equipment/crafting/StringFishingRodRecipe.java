package com.dawnduskterminal.modules.equipment.crafting;

import com.dawnduskterminal.registry.RecipeSerializerRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/** 沿用无序配方的匹配规则，合成时按原版锻造升级的方式保留钓鱼竿的组件。 */
public final class StringFishingRodRecipe extends ShapelessRecipe {
    private StringFishingRodRecipe(ShapelessRecipe recipe) {
        super(recipe.getGroup(), recipe.category(), recipe.getResultItem(null), recipe.getIngredients());
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        for (ItemStack stack : input.items()) {
            if (stack.is(Items.FISHING_ROD)) {
                ItemStack result = getResultItem(registries);
                ItemStack rod = stack.transmuteCopy(result.getItem(), result.getCount());
                rod.applyComponents(result.getComponentsPatch());
                return rod;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return RecipeSerializerRegistry.STRING_FISHING_ROD.get();
    }

    public static final class Serializer implements RecipeSerializer<StringFishingRodRecipe> {
        @Override
        public MapCodec<StringFishingRodRecipe> codec() {
            return SHAPELESS_RECIPE.codec().xmap(StringFishingRodRecipe::new, recipe -> recipe);
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, StringFishingRodRecipe> streamCodec() {
            return SHAPELESS_RECIPE.streamCodec().map(StringFishingRodRecipe::new, recipe -> recipe);
        }
    }
}
