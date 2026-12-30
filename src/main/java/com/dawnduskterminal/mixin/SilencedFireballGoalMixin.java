package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.experiment.upgrade.SilenceEffect;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

/** 仅让火球攻击在沉默期间失去目标，沿用原版停止蓄力的逻辑。 */
@Mixin(
        targets = {
            "net.minecraft.world.entity.monster.Blaze$BlazeAttackGoal",
            "net.minecraft.world.entity.monster.Ghast$GhastShootFireballGoal"
        })
abstract class SilencedFireballGoalMixin {
    @WrapOperation(
            method = {"canUse", "tick"},
            at = {
                @At(
                        value = "INVOKE",
                        target =
                                "Lnet/minecraft/world/entity/monster/Blaze;getTarget()Lnet/minecraft/world/entity/LivingEntity;"),
                @At(
                        value = "INVOKE",
                        target =
                                "Lnet/minecraft/world/entity/monster/Ghast;getTarget()Lnet/minecraft/world/entity/LivingEntity;")
            },
            require = 2)
    private LivingEntity ddt$fireballTarget(@Coerce Mob shooter, Operation<LivingEntity> original) {
        return SilenceEffect.blocksLaunch(shooter) ? null : original.call(shooter);
    }
}
