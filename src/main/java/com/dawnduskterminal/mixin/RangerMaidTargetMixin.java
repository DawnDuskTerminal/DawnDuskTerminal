package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.creature.entity.ForestRangerEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 在女仆筛选最近的敌人时排除同主游侠，避免游侠遮挡真正的目标。 */
@Pseudo
@Mixin(targets = "com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid", remap = false)
public abstract class RangerMaidTargetMixin {
    @Inject(
            method = "canAttack(Lnet/minecraft/world/entity/LivingEntity;)Z",
            at = @At("HEAD"),
            cancellable = true,
            require = 0)
    private void ddt$skipRanger(LivingEntity target, CallbackInfoReturnable<Boolean> result) {
        if (target instanceof ForestRangerEntity ranger && ranger.sharesOwner((Entity) (Object) this)) {
            result.setReturnValue(false);
        }
    }
}
