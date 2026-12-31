package com.dawnduskterminal.mixin;

import com.dawnduskterminal.debug.ChunkLoadProgress;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.TestFunction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Method;

@Mixin(GameTestRegistry.class)
public abstract class GameTestRegistryMixin {
    @Inject(method = "turnMethodIntoTestFunction", at = @At("RETURN"))
    private static void ddt$recordRegistration(Method method, CallbackInfoReturnable<TestFunction> cir) {
        ChunkLoadProgress.recordRegistration(method.getDeclaringClass(), cir.getReturnValue());
    }
}
