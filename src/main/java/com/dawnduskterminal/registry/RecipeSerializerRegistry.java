package com.dawnduskterminal.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.crafting.TagSmeltingRecipe;
import com.dawnduskterminal.modules.equipment.content.StringFishingRod;
import com.dawnduskterminal.modules.equipment.crafting.NightMothRecipe;
import com.dawnduskterminal.modules.equipment.crafting.StringFishingRodRecipe;
import com.dawnduskterminal.modules.experiment.content.ExpowheelFleshbook;
import com.dawnduskterminal.modules.experiment.crafting.BookRepairRecipe;
import com.dawnduskterminal.modules.experiment.crafting.ExpowheelRingRecipe;
import com.dawnduskterminal.modules.machine.crafting.TowerKeyShapedRecipe;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 配方序列化器
 *
 * <p>各序列化器为标准烧炼或工作台配方提供额外行为。
 */
public final class RecipeSerializerRegistry {
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, DawnDuskTerminal.MOD_ID);

    /** 产物按物品标签现查的熔炉配方，见 {@link TagSmeltingRecipe} */
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<TagSmeltingRecipe>> TAG_SMELTING =
            SERIALIZERS.register("tag_smelting", () -> new RecipeSerializer<>() {
                @Override
                public MapCodec<TagSmeltingRecipe> codec() {
                    return TagSmeltingRecipe.CODEC;
                }

                @Override
                public StreamCodec<RegistryFriendlyByteBuf, TagSmeltingRecipe> streamCodec() {
                    return TagSmeltingRecipe.STREAM_CODEC;
                }
            });

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<TowerKeyShapedRecipe>> TOWER_KEY_SHAPED =
            SERIALIZERS.register("tower_key_shaped", () -> new RecipeSerializer<>() {
                @Override
                public MapCodec<TowerKeyShapedRecipe> codec() {
                    return TowerKeyShapedRecipe.CODEC;
                }

                @Override
                public StreamCodec<RegistryFriendlyByteBuf, TowerKeyShapedRecipe> streamCodec() {
                    return TowerKeyShapedRecipe.STREAM_CODEC;
                }
            });

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ExpowheelRingRecipe>> EXPOWHEEL_RING =
            SERIALIZERS.register(ExpowheelFleshbook.ID + "_ring", ExpowheelRingRecipe.Serializer::new);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<StringFishingRodRecipe>>
            STRING_FISHING_ROD = SERIALIZERS.register(StringFishingRod.ID, StringFishingRodRecipe.Serializer::new);

    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<BookRepairRecipe>>
            BOOK_REPAIR = SERIALIZERS.register(
                    "book_repair", () -> new SimpleCraftingRecipeSerializer<>(BookRepairRecipe::new));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<NightMothRecipe>> NIGHT_MOTH =
            SERIALIZERS.register("night_moth", NightMothRecipe.Serializer::new);

    private RecipeSerializerRegistry() {}

    public static void register(IEventBus bus) {
        SERIALIZERS.register(bus);
    }
}
