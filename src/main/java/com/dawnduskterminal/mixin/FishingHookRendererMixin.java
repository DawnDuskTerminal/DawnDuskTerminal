package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.equipment.client.StringFishingLine;
import com.dawnduskterminal.modules.equipment.content.StringFishingRod;
import com.dawnduskterminal.modules.equipment.entity.StringFishingHook;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FishingHookRenderer.class)
public abstract class FishingHookRendererMixin {
    /** 双手各持一竿时，钓线应连接实际使用的钓鱼竿。 */
    @ModifyExpressionValue(
            method = "getPlayerHandPos",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/item/ItemStack;canPerformAction(Lnet/neoforged/neoforge/common/ItemAbility;)Z"))
    private boolean ddt$lineInMainHand(boolean original, @Local(argsOnly = true) Player player) {
        InteractionHand hand = StringFishingHook.activeHand(player.fishing);
        if (hand != null) return hand == InteractionHand.MAIN_HAND;
        if (player.getMainHandItem().is(StringFishingRod.ITEM)
                && player.getOffhandItem().is(Items.FISHING_ROD)) {
            return false;
        }
        return original;
    }

    /** 第一个缓冲区属于浮漂，第二个缓冲区用于绘制钓线。 */
    @ModifyExpressionValue(
            method =
                    "render(Lnet/minecraft/world/entity/projectile/FishingHook;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/MultiBufferSource;getBuffer(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;",
                            ordinal = 1))
    private VertexConsumer ddt$lineColor(VertexConsumer original, @Local(argsOnly = true) FishingHook hook) {
        return StringFishingHook.activeHand(hook) == null ? original : new StringFishingLine(original);
    }
}
