package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.terrain.world.WildMagicTreeFeature;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import twilightforest.world.components.feature.trees.MiningTreeFeature;
import twilightforest.world.components.feature.trees.TimeTreeFeature;

@Mixin({TimeTreeFeature.class, MiningTreeFeature.class})
public abstract class TwilightMagicTreeCoreMixin {
    @ModifyArg(
            method = "generate",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/WorldGenLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"),
            index = 1)
    private BlockState ddt$replaceWildCore(BlockState state) {
        return WildMagicTreeFeature.replaceCore(state);
    }

    @WrapOperation(
            method = "generate",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/WorldGenLevel;scheduleTick(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;I)V"))
    private void ddt$skipWildCoreTick(
            WorldGenLevel level, BlockPos pos, Block block, int delay, Operation<Void> original) {
        if (!WildMagicTreeFeature.isPlacingWildTree()) {
            original.call(level, pos, block, delay);
        }
    }
}
