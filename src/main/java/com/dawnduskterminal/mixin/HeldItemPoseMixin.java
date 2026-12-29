package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.equipment.client.TearsOfBloodPose;
import com.dawnduskterminal.modules.experiment.client.UpgradeAppearance;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public abstract class HeldItemPoseMixin {
    @Inject(
            method = "renderArmWithItem",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void ddt$poseItem(
            LivingEntity entity,
            ItemStack stack,
            ItemDisplayContext context,
            HumanoidArm arm,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            CallbackInfo ci) {
        TearsOfBloodPose.poseHeldItem(
                pose, entity, stack, arm, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        UpgradeAppearance.poseHeldItem(pose, entity, stack, arm);
    }
}
