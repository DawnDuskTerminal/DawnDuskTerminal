package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.experiment.upgrade.SilenceEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Illusioner;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.piglin.Piglin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 在消耗弩中弹药及播放发射音效之前中止远程攻击。 */
@Mixin({
    AbstractSkeleton.class,
    Drowned.class,
    Illusioner.class,
    Llama.class,
    Piglin.class,
    Pillager.class,
    SnowGolem.class,
    Witch.class
})
abstract class SilencedRangedAttackMixin {
    @Inject(method = "performRangedAttack", at = @At("HEAD"), cancellable = true)
    private void ddt$preventShot(CallbackInfo ci) {
        if (SilenceEffect.blocksLaunch((LivingEntity) (Object) this)) ci.cancel();
    }
}
