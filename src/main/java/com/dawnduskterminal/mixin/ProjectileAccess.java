package com.dawnduskterminal.mixin;

import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Projectile.class)
public interface ProjectileAccess {
    @Accessor("hasBeenShot")
    boolean ddt$hasBeenShot();
}
