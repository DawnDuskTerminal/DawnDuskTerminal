package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.experiment.world.CageWander;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** 只调整随机游荡目标，保留原有的攻击、跟随和返航行为。 */
@Mixin(targets = "net.minecraft.world.entity.monster.Ghast$RandomFloatAroundGoal")
public abstract class GhastWanderMixin {
    @Shadow
    @Final
    private Ghast ghast;

    @ModifyArgs(
            method = "start",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/world/entity/ai/control/MoveControl;setWantedPosition(DDDD)V"))
    private void ddt$scatterWander(Args args) {
        Vec3 goal = CageWander.flightGoal(this.ghast, new Vec3(args.get(0), args.get(1), args.get(2)));
        args.set(0, goal.x);
        args.set(1, goal.y);
        args.set(2, goal.z);
    }
}
