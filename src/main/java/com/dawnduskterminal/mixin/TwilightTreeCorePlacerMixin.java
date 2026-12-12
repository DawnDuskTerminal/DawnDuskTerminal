package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.terrain.world.WildMagicTreeFeature;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import twilightforest.world.components.feature.trees.treeplacers.TreeCorePlacer;

@Mixin(TreeCorePlacer.class)
public abstract class TwilightTreeCorePlacerMixin {
    @ModifyArg(
            method = "place",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/levelgen/feature/treedecorators/TreeDecorator$Context;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"),
            index = 1)
    private BlockState ddt$replaceWildCore(BlockState state) {
        return WildMagicTreeFeature.replaceCore(state);
    }
}
