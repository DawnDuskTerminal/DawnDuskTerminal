package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.creature.entity.GhaslimeEntity;
import com.dawnduskterminal.modules.experiment.world.CageWander;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.monster.Slime;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** 恶魂史莱姆只在自行重新选择跳跃朝向时受到引导。 */
@Mixin(targets = "net.minecraft.world.entity.monster.Slime$SlimeRandomDirectionGoal")
public abstract class SlimeWanderMixin {
    @Shadow
    @Final
    private Slime slime;

    @ModifyExpressionValue(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/RandomSource;nextInt(I)I", ordinal = 1))
    private int ddt$scatterJump(int degrees) {
        return slime instanceof GhaslimeEntity ? Math.round(CageWander.jumpAngle(slime, degrees)) : degrees;
    }
}
