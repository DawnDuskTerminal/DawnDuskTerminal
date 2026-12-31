package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.creature.ranger.RangerContract;
import com.dawnduskterminal.modules.trophy.content.RangerFigurine;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MerchantOffer.class)
public abstract class RangerCakeOfferMixin {
    @Inject(method = "satisfiedBy", at = @At("RETURN"), cancellable = true)
    private void ddt$acceptCake(ItemStack payment, ItemStack extra, CallbackInfoReturnable<Boolean> result) {
        MerchantOffer offer = (MerchantOffer) (Object) this;
        if (!result.getReturnValue()
                && offer.getItemCostB().isEmpty()
                && extra.isEmpty()
                && offer.getResult().is(RangerFigurine.ITEM.get())
                && offer.getBaseCostA().is(Items.CAKE)
                && RangerContract.specialCake(payment)) {
            result.setReturnValue(true);
        }
    }
}
