package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.creature.entity.TowerGhastEntity;
import com.dawnduskterminal.modules.experiment.world.Experiment010Cages;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 只改当前高塔恶魂的寻路结果，避免修改所有生物共用的方块寻路缓存。 */
@Mixin(WalkNodeEvaluator.class)
public abstract class CageWalkNodeMixin extends NodeEvaluator {
    @Inject(method = "getPathType", at = @At("RETURN"), cancellable = true)
    private void ddt$enterCage(PathfindingContext context, int x, int y, int z, CallbackInfoReturnable<PathType> info) {
        if (mob instanceof TowerGhastEntity
                && info.getReturnValue() == PathType.BLOCKED
                && Experiment010Cages.canPass(mob, new BlockPos(x, y, z))) {
            info.setReturnValue(
                    context.getPathTypeFromState(x, y - 1, z) == PathType.BLOCKED ? PathType.WALKABLE : PathType.OPEN);
        }
    }
}
