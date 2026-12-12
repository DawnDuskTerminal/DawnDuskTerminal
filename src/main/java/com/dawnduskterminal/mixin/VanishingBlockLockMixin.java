package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.machine.block.LockedTowerBlock;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import twilightforest.block.LockedVanishingBlock;
import twilightforest.block.VanishingBlock;
import twilightforest.init.TFBlocks;

@Mixin(VanishingBlock.class)
public abstract class VanishingBlockLockMixin {
    @WrapOperation(
            method = "areBlocksLocked",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/level/BlockGetter;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState ddt$recognizeBoundLock(BlockGetter level, BlockPos pos, Operation<BlockState> original) {
        BlockState state = original.call(level, pos);
        if (state.getBlock() instanceof LockedTowerBlock && LockedTowerBlock.blocksActivation(level, pos)) {
            return TFBlocks.LOCKED_VANISHING_BLOCK
                    .get()
                    .defaultBlockState()
                    .setValue(LockedVanishingBlock.LOCKED, true);
        }
        return state;
    }
}
