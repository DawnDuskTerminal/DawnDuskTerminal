package com.dawnduskterminal.modules.experiment.crafting;

import com.dawnduskterminal.modules.terrain.content.TowerRunes;
import com.dawnduskterminal.registry.RecipeSerializerRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;

/** 中心与外圈由有序配方限定，高阶符文可以位于外圈任意一格。 */
public final class ExpowheelRingRecipe extends ShapedRecipe {
    private ExpowheelRingRecipe(ShapedRecipe recipe) {
        super(
                recipe.getGroup(),
                recipe.category(),
                recipe.pattern,
                recipe.getResultItem(null),
                recipe.showNotification());
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (!super.matches(input, level)) return false;
        for (int i = 0; i < input.size(); i++) {
            if (i != 4 && input.getItem(i).is(TowerRunes.ADVANCED)) return true;
        }
        return false;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return RecipeSerializerRegistry.EXPOWHEEL_RING.get();
    }

    public static final class Serializer implements RecipeSerializer<ExpowheelRingRecipe> {
        @Override
        public MapCodec<ExpowheelRingRecipe> codec() {
            return ShapedRecipe.Serializer.CODEC.xmap(ExpowheelRingRecipe::new, recipe -> recipe);
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ExpowheelRingRecipe> streamCodec() {
            return ShapedRecipe.Serializer.STREAM_CODEC.map(ExpowheelRingRecipe::new, recipe -> recipe);
        }
    }
}
