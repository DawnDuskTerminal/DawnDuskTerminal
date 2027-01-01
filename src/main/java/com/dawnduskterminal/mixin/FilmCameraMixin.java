package com.dawnduskterminal.mixin;

import com.dawnduskterminal.film.FilmClient;
import com.dawnduskterminal.film.FilmShared;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 拍摄期间由导演接管镜头位置与朝向。 */
@Mixin(Camera.class)
public abstract class FilmCameraMixin {
    @Shadow
    private Vec3 position;

    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot, float roll);

    @Inject(method = "setup", at = @At("TAIL"))
    private void ddtfilm$setup(
            BlockGetter level,
            Entity entity,
            boolean detached,
            boolean thirdPersonReverse,
            float partialTick,
            CallbackInfo ci) {
        FilmClient.CameraState state = FilmClient.cameraState(partialTick);
        if (state == null) return;
        this.setPosition(new Vec3(state.x(), state.y(), state.z()));
        this.setRotation(state.yaw(), state.pitch(), 0.0F);
    }

    @Inject(method = "getFluidInCamera", at = @At("HEAD"), cancellable = true)
    private void ddtfilm$portalFluidIsWater(CallbackInfoReturnable<FogType> cir) {
        if (FilmShared.active
                && "ocean".equals(FilmShared.scene)
                && this.position.y < FilmShared.oceanSurfaceY - 0.001) {
            cir.setReturnValue(FogType.WATER);
        }
    }
}
