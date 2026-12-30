package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.creature.entity.GhastVolley;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;

@Mixin(Projectile.class)
public abstract class ProjectileDeflectionMixin {
    @Inject(
            method = "deflect",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/projectile/Projectile;setOwner(Lnet/minecraft/world/entity/Entity;)V"))
    private void ddt$trackReturn(
            ProjectileDeflection deflection,
            @Nullable Entity deflector,
            @Nullable Entity owner,
            boolean deflectedByPlayer,
            CallbackInfoReturnable<Boolean> callback) {
        GhastVolley.onDeflection(
                (Projectile) (Object) this,
                deflector,
                deflectedByPlayer && deflector == owner && deflection == ProjectileDeflection.AIM_DEFLECT);
    }
}
