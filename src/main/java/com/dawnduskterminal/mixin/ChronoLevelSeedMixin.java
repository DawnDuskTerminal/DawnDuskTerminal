package com.dawnduskterminal.mixin;

import com.dawnduskterminal.registry.DimensionRegistry;
import com.dawnduskterminal.world.ChronoSeedAccess;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 结构检查在构造器内直接取种，地形与群系生成则通过维度取种，两者必须一致。 */
@Mixin(ServerLevel.class)
public abstract class ChronoLevelSeedMixin {
    @ModifyExpressionValue(
            method = {"<init>", "getSeed"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/WorldOptions;seed()J"),
            require = 2)
    private long ddt$chronoSeed(long original) {
        ServerLevel level = (ServerLevel) (Object) this;
        if (level.dimension() == DimensionRegistry.CHRONO && level.getServer() instanceof ChronoSeedAccess access) {
            return access.ddt$chronoSeed(original);
        }
        return original;
    }
}
