package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.experiment.world.Experiment010Cages;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import twilightforest.entity.boss.UrGhast;

/** 保留暮初恶魂的巡航路径和穿墙能力，完整铁笼的边界单独参与碰撞。 */
@Mixin(UrGhast.class)
public abstract class UrGhastCageMixin {
    @ModifyArg(
            method = "travel",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Ltwilightforest/entity/boss/UrGhast;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"),
            index = 1)
    private Vec3 ddt$limitNoClip(Vec3 motion) {
        return Experiment010Cages.limitNoClip((UrGhast) (Object) this, motion);
    }
}
