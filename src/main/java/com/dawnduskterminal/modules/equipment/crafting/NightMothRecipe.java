package com.dawnduskterminal.modules.equipment.crafting;

import com.dawnduskterminal.registry.RecipeSerializerRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import twilightforest.init.TFItems;

/** 夜蛾沿用原有有序配方；非刺莓浆果保留月光蠕虫女王已有的耐久损耗。 */
public final class NightMothRecipe extends ShapedRecipe {
    private NightMothRecipe(ShapedRecipe recipe) {
        super(
                recipe.getGroup(),
                recipe.category(),
                recipe.pattern,
                recipe.getResultItem(null),
                recipe.showNotification());
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack fallback = super.assemble(input, registries);
        boolean stingberry = false;
        for (ItemStack stack : input.items()) {
            if (stack.is(TFItems.STINGBERRY.get())) {
                stingberry = true;
                break;
            }
        }
        for (ItemStack stack : input.items()) {
            if (!stack.is(TFItems.MOONWORM_QUEEN.get())) {
                continue;
            }
            ItemStack result = stack.transmuteCopy(fallback.getItem(), fallback.getCount());
            if (stingberry) {
                result.setDamageValue(0);
            }
            return result;
        }
        return fallback;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return RecipeSerializerRegistry.NIGHT_MOTH.get();
    }

    public static final class Serializer implements RecipeSerializer<NightMothRecipe> {
        @Override
        public MapCodec<NightMothRecipe> codec() {
            return SHAPED_RECIPE.codec().xmap(NightMothRecipe::new, recipe -> recipe);
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, NightMothRecipe> streamCodec() {
            return SHAPED_RECIPE.streamCodec().map(NightMothRecipe::new, recipe -> recipe);
        }
    }
}
