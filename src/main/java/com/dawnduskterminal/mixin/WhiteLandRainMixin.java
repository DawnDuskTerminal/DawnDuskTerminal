package com.dawnduskterminal.mixin;

import com.dawnduskterminal.world.ChronoRain;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class WhiteLandRainMixin {
    @Inject(method = "tickChunk", at = @At("TAIL"))
    private void ddt$tickWhiteLandRain(LevelChunk chunk, int randomTickSpeed, CallbackInfo ci) {
        ChronoRain.tickChunkTears((ServerLevel) (Object) this, chunk.getPos());
    }
}
