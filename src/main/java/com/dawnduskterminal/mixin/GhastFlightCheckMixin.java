package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.experiment.world.CageWander;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 恶魂接近笼体时，远侧的笼壁不会阻止其向近侧入口飞行。 */
@Mixin(targets = "net.minecraft.world.entity.monster.Ghast$GhastMoveControl")
public abstract class GhastFlightCheckMixin {
    @Shadow
    @Final
    private Ghast ghast;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void ddt$driftInside(CallbackInfo info) {
        if (CageWander.driftInside(ghast)) info.cancel();
    }

    @ModifyVariable(method = "canReach", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int ddt$limitPreview(int steps, Vec3 direction, int originalSteps) {
        return CageWander.flightSteps(ghast, direction, steps);
    }
}
