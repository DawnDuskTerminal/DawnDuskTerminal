package com.dawnduskterminal.mixin;

import com.dawnduskterminal.client.animation.YsmAnimatable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class YsmSwingMixin {
    // 仅在原版接受挥击并写入手别时计数，不能按渲染帧观察到的 swingTime 判定。
    @Inject(
            method = "swing(Lnet/minecraft/world/InteractionHand;Z)V",
            at =
                    @At(
                            value = "FIELD",
                            target =
                                    "Lnet/minecraft/world/entity/LivingEntity;swingingArm:Lnet/minecraft/world/InteractionHand;",
                            opcode = Opcodes.PUTFIELD,
                            shift = At.Shift.AFTER))
    private void ddt$onAcceptedSwing(InteractionHand hand, boolean updateSelf, CallbackInfo ci) {
        if ((Object) this instanceof Mob mob && mob.level().isClientSide) {
            YsmAnimatable.onAcceptedSwing(mob);
        }
    }
}
