package com.dawnduskterminal.mixin;

import com.dawnduskterminal.world.DarkForestSpawns;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import twilightforest.entity.monster.CarminiteGhastling;

/** 晨昏线附近的露天树冠不会入夜。恶灵在此自然生成时仍受方块光限制。 */
@Mixin(CarminiteGhastling.class)
public abstract class GhastlingSpawnLightMixin {
    @WrapOperation(
            method = "canSpawnHere",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/world/entity/monster/Monster;isDarkEnoughToSpawn(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)Z"))
    private static boolean ddt$canopyLight(
            ServerLevelAccessor level,
            BlockPos pos,
            RandomSource random,
            Operation<Boolean> original,
            @Local(argsOnly = true) MobSpawnType reason) {
        if ((reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION)
                && DarkForestSpawns.isCanopy(level.getBlockState(pos.below()))
                && level.getBiome(pos).is(DarkForestSpawns.BIOME)) {
            return level.getBrightness(LightLayer.BLOCK, pos)
                    <= level.dimensionType().monsterSpawnBlockLightLimit();
        }
        return original.call(level, pos, random);
    }
}
