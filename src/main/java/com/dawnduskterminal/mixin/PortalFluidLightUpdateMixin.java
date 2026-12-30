package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.portal.logic.PortalFluidLight;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public abstract class PortalFluidLightUpdateMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void ddt$updateFluidLight(
            BlockPos pos, BlockState state, boolean moving, CallbackInfoReturnable<BlockState> callback) {
        PortalFluidLight.blockChanged((LevelChunk) (Object) this, pos, callback.getReturnValue(), state);
    }
}
