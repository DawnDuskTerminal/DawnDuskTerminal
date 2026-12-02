package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Holder;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AnvilMenu.class)
public abstract class TearsOfBloodAnvilMixin {
    @WrapOperation(
            method = "createResult",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/item/enchantment/Enchantment;areCompatible(Lnet/minecraft/core/Holder;Lnet/minecraft/core/Holder;)Z"))
    private boolean allowPiercingAndMultishot(
            Holder<Enchantment> first,
            Holder<Enchantment> second,
            Operation<Boolean> original,
            @Local(ordinal = 0) ItemStack input) {
        if (input.is(Weapons.TEARS_OF_BLOOD.get())
                && ((first.is(Enchantments.PIERCING) && second.is(Enchantments.MULTISHOT))
                        || (first.is(Enchantments.MULTISHOT) && second.is(Enchantments.PIERCING)))) {
            return true;
        }
        return original.call(first, second);
    }
}
