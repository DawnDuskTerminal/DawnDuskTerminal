package com.dawnduskterminal.modules.fluid.mixin;

import com.dawnduskterminal.modules.fluid.client.WaterfallMesh;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class WaterfallClientUpdateMixin {
    /**
     * {@link ClientLevel#sendBlockUpdated(BlockPos, BlockState, BlockState, int)}
     */
    @Inject(method = "sendBlockUpdated", at = @At("TAIL"))
    private void ddt$rebuildWaterfallSections(
            BlockPos pos, BlockState oldState, BlockState newState, int flags, CallbackInfo ci) {
        WaterfallMesh.dirtyIfChanged((ClientLevel) (Object) this, pos, oldState, newState);
    }
}
