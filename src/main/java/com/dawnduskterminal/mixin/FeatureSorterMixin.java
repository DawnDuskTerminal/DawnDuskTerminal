package com.dawnduskterminal.mixin;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.compat.FeatureOrderCompat;
import com.dawnduskterminal.config.DdtConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.Function;

@Mixin(FeatureSorter.class)
public class FeatureSorterMixin {
    @Inject(method = "buildFeaturesPerStep", at = @At("HEAD"), cancellable = true)
    private static <T> void dawnduskterminal$tolerateFeatureCycles(
            List<T> biomes,
            Function<T, List<HolderSet<PlacedFeature>>> features,
            boolean reportCycle,
            CallbackInfoReturnable<List<FeatureSorter.StepFeatureData>> callback) {
        if (!DdtConfig.tolerateFeatureCycles()) {
            return;
        }
        // 这个静态方法拿不到 level，只能按群系清单认维度：调色板维度是唯一把本模组群系放进
        // possibleBiomes 的维度（见 PaletteBiomeSource#collectPossibleBiomes），其余维度走原版
        if (!ddt$hasOwnBiome(biomes)) {
            return;
        }
        // 调色板维度混用原版与模组群系，原版 DFS 会因环直接失败，所以开启时整体换成可容忍环的实现
        callback.setReturnValue(FeatureOrderCompat.buildFeaturesPerStep(biomes, features));
    }

    /** 群系元素是 {@code Holder<Biome>}，调色板里的模组群系命名空间即本模组 */
    @Unique
    private static <T> boolean ddt$hasOwnBiome(List<T> biomes) {
        for (T biome : biomes) {
            if (biome instanceof Holder<?> holder
                    && holder.unwrapKey()
                            .map(key -> DawnDuskTerminal.MOD_ID.equals(
                                    key.location().getNamespace()))
                            .orElse(false)) {
                return true;
            }
        }
        return false;
    }
}
