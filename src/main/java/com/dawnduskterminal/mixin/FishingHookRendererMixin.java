package com.dawnduskterminal.mixin;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.client.StringFishingLine;
import com.dawnduskterminal.modules.equipment.content.StringFishingRod;
import com.dawnduskterminal.modules.equipment.entity.StringFishingHook;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.FishingHookRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FishingHookRenderer.class)
public abstract class FishingHookRendererMixin {
    @Unique
    private static final String DDT_RENDER =
            "render(Lnet/minecraft/world/entity/projectile/FishingHook;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

    @Unique
    private static final ResourceLocation DDT_STRING_HOOK =
            DawnDuskTerminal.id("textures/entity/string_fishing_hook.png");

    @Unique
    private static final RenderType DDT_STRING_HOOK_TYPE = RenderType.entityCutout(DDT_STRING_HOOK);

    @ModifyReturnValue(
            method =
                    "getTextureLocation(Lnet/minecraft/world/entity/projectile/FishingHook;)Lnet/minecraft/resources/ResourceLocation;",
            at = @At("RETURN"))
    private ResourceLocation ddt$hookTexture(ResourceLocation original, @Local(argsOnly = true) FishingHook hook) {
        return StringFishingHook.activeHand(hook) == null ? original : DDT_STRING_HOOK;
    }

    /** 原版直接读取静态渲染类型，绘制浮漂时不会调用 getTextureLocation。 */
    @ModifyExpressionValue(
            method = DDT_RENDER,
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/client/renderer/entity/FishingHookRenderer;RENDER_TYPE:Lnet/minecraft/client/renderer/RenderType;"))
    private RenderType ddt$hookRenderType(RenderType original, @Local(argsOnly = true) FishingHook hook) {
        return StringFishingHook.activeHand(hook) == null ? original : DDT_STRING_HOOK_TYPE;
    }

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
            method = DDT_RENDER,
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
