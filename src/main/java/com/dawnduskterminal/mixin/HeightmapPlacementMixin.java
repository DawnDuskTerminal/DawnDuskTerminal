package com.dawnduskterminal.mixin;

import com.dawnduskterminal.world.UnderIslandSurface;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.placement.HeightmapPlacement;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.stream.Stream;

/**
 * 让按高度图落点的地物落到竖直遮挡下的每一层地表上
 *
 * <p>高度图只给一列最上面那一层。空岛带里一层压着一层，岛压岛、岛压地面、岛自身下沿被上沿压住，
 * 被压住的层于是收不到候选点，整片光秃。放置链最后一步 {@code minecraft:biome} 要求落点那一格
 * 所属群系确实铺这条特征，所以这些层就算把候选点平移过去也会被丢弃
 * （本维度 152 个放置特征里有 90 个用高度图，90 个全部带这条过滤器）
 *
 * <p>不写数据、不新增放置类型：把 {@code getPositions} 交出来的那一个位置换成
 * {@link UnderIslandSurface#resolve} 给出的一串位置，原方法的其余部分（{@code y > minBuildHeight}
 * 的守卫、空流）一概不动。这样 {@code floatrees} 一类直接引用暮色森林 {@code placed_feature}
 * 的群系也一并覆盖，而那些文件我们改不了，重跑 {@code tools/port_overworld_worldgen.py}
 * 也会把手调数值写回原版
 *
 * <p>语义与 {@code minecraft:count_on_every_layer} 相同：计数按层算，每层各得一份
 */
@Mixin(HeightmapPlacement.class)
public class HeightmapPlacementMixin {
    @Shadow
    @Final
    private Heightmap.Types heightmap;

    @Inject(method = "getPositions", at = @At("RETURN"), cancellable = true)
    private void ddt$layeredSurfaces(
            PlacementContext context, RandomSource random, BlockPos pos, CallbackInfoReturnable<Stream<BlockPos>> cir) {
        List<BlockPos> resolved = cir.getReturnValue().toList();
        if (resolved.isEmpty()) {
            cir.setReturnValue(Stream.empty());
            return;
        }
        cir.setReturnValue(UnderIslandSurface.resolve(context, this.heightmap, resolved.get(0)).stream());
    }
}
