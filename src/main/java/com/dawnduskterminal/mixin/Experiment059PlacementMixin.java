package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.experiment.content.Experiment059;
import com.dawnduskterminal.modules.experiment.world.ExperimentSlimes;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
abstract class Experiment059PlacementMixin {
    @WrapOperation(
            method = "useOn",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/neoforged/neoforge/common/CommonHooks;onPlaceItemIntoWorld(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult ddt$placeGrid(UseOnContext context, Operation<InteractionResult> original) {
        if (!context.getItemInHand().is(Experiment059.ITEM)
                || !(context.getPlayer() instanceof ServerPlayer player)
                || !ExperimentSlimes.hasSet(player)) return original.call(context);
        var result = original.call(context);
        if (result.consumesAction()) ExperimentSlimes.spawn(player);
        return result;
    }
}
