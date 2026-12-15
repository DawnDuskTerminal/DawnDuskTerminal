package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.creature.client.DeathRagdoll;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class RagdollPoofMixin {
    @Inject(method = "makePoofParticles", at = @At("HEAD"), cancellable = true)
    private void ddt$deferPoof(CallbackInfo ci) {
        if ((Object) this instanceof Mob mob && mob.level().isClientSide && DeathRagdoll.deferPoof(mob)) ci.cancel();
    }
}
