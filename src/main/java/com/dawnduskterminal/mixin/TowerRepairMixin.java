package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.experiment.registry.DataComponentRegistry;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 工作台修理会创建全新的物品。保留唯一的符文，避免合并时丢失槽内物品。 */
@Mixin(RepairItemRecipe.class)
abstract class TowerRepairMixin {
    @ModifyReturnValue(method = "canCombine", at = @At("RETURN"))
    private static boolean ddt$checkSlots(boolean accepted, ItemStack first, ItemStack second) {
        return accepted && !(first.has(DataComponentRegistry.UPGRADE) && second.has(DataComponentRegistry.UPGRADE));
    }

    @ModifyReturnValue(
            method =
                    "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;",
            at = @At("RETURN"))
    private ItemStack ddt$keepUpgrade(ItemStack result, CraftingInput input, HolderLookup.Provider registries) {
        if (result.isEmpty()) return result;
        for (ItemStack ingredient : input.items()) {
            var upgrade = ingredient.get(DataComponentRegistry.UPGRADE);
            if (upgrade != null) result.set(DataComponentRegistry.UPGRADE, upgrade);
        }
        return result;
    }
}
