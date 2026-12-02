package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.equipment.client.TearsOfBloodPose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class TearsOfBloodArmMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void ddt$poseArm(
            LivingEntity entity, float stride, float speed, float age, float yaw, float pitch, CallbackInfo ci) {
        TearsOfBloodPose.poseArm((HumanoidModel<?>) (Object) this, entity, age - entity.tickCount);
    }
}
