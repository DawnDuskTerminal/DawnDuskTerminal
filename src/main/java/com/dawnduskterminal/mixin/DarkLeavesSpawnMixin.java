package com.dawnduskterminal.mixin;

import com.dawnduskterminal.world.DarkForestSpawns;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import twilightforest.init.TFBlocks;

/** 暮色森林的硬化黑树树叶会在位置检查事件前拒绝生成。群系判定取生物脚部所在格。 */
@Mixin(TFBlocks.class)
public abstract class DarkLeavesSpawnMixin {
    @Inject(method = "noSpawning", at = @At("HEAD"), cancellable = true)
    private static void ddt$allowCanopySpawn(
            BlockState state,
            BlockGetter level,
            BlockPos pos,
            EntityType<?> type,
            CallbackInfoReturnable<Boolean> cir) {
        if (state.is(TFBlocks.HARDENED_DARK_LEAVES.get())
                && DarkForestSpawns.isCanopyMob(type)
                && level instanceof LevelReader reader
                && reader.getBiome(pos.above()).is(DarkForestSpawns.BIOME)) {
            cir.setReturnValue(true);
        }
    }
}
