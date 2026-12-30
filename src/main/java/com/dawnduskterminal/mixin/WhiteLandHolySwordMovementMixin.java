package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.equipment.content.WhiteLandHolySword;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LocalPlayer.class)
abstract class WhiteLandHolySwordMovementMixin {
    /** 原版在处理移动输入和开始疾跑时分别检查物品使用状态。 */
    @ModifyExpressionValue(
            method = {"aiStep", "canStartSprinting"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z"))
    private boolean ddt$slowMovementWhileUsingItem(boolean usingItem) {
        return usingItem && !((LocalPlayer) (Object) this).getUseItem().is(WhiteLandHolySword.ITEM.get());
    }
}
