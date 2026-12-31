package com.dawnduskterminal.modules.fluid.mixin;

import com.dawnduskterminal.modules.fluid.world.WaterfallColumns;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class WaterfallUpdateMixin {
    /**
     * {@link ServerLevel#onBlockStateChange(BlockPos, BlockState, BlockState)}
     */
    @Inject(method = "onBlockStateChange", at = @At("TAIL"))
    private void ddt$refreshWaterfalls(BlockPos pos, BlockState oldState, BlockState newState, CallbackInfo ci) {
        WaterfallColumns.blockChanged((ServerLevel) (Object) this, pos, oldState, newState);
    }
}
