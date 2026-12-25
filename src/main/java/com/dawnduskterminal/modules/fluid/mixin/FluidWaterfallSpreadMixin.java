package com.dawnduskterminal.modules.fluid.mixin;

import com.dawnduskterminal.modules.fluid.block.WaterfallBlock;
import com.dawnduskterminal.modules.fluid.enums.WaterfallFluid;
import com.dawnduskterminal.registry.DimensionRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 让原版水与岩浆在晨昏线维度同样接入装饰瀑布
 *
 * <p>锚点判定在 {@link WaterfallBlock}，种类判定在 {@link WaterfallFluid}。
 * 本模组的两种流体在各自的 {@code Flowing} 类里覆写过这两个方法，水与岩浆没有可覆写的入口，
 * 因此注入到共同基类：所有流体的下落扩散都要经过这两处。
 *
 * <p>基类里这两个注入对模组流体是重复判定：它们先自己判一遍，未成立才调 {@code super}，
 * 而 {@link WaterfallBlock#trySpread} 对同种流体的既有锚点返回 {@code true}、对别的流体返回 {@code false}，
 * 因此重复判定不改变结果。其余模组的流体被 {@link WaterfallFluid#of} 判为 {@code null}，行为不变
 */
@Mixin(FlowingFluid.class)
public abstract class FluidWaterfallSpreadMixin {
    /**
     * {@link FlowingFluid#spread(Level, BlockPos, FluidState)}
     */
    @Inject(method = "spread", at = @At("HEAD"), cancellable = true)
    private void ddt$stopDetachedWaterfall(Level level, BlockPos pos, FluidState state, CallbackInfo ci) {
        if (!level.dimension().equals(DimensionRegistry.CHRONO)) {
            return;
        }
        WaterfallFluid type = WaterfallFluid.of(state.getType());
        if (type != null && type.stopsDetachedFlow(level, pos, state)) {
            ci.cancel();
        }
    }

    /**
     * {@link FlowingFluid#spreadTo(LevelAccessor, BlockPos, BlockState, Direction, FluidState)}
     */
    @Inject(method = "spreadTo", at = @At("HEAD"), cancellable = true)
    private void ddt$extendWaterfall(
            LevelAccessor level,
            BlockPos pos,
            BlockState replaced,
            Direction direction,
            FluidState fluid,
            CallbackInfo ci) {
        if (direction != Direction.DOWN) {
            return;
        }
        WaterfallFluid type = WaterfallFluid.of(fluid.getType());
        if (type != null && WaterfallBlock.trySpread(level, pos, replaced, direction, type)) {
            ci.cancel();
        }
    }
}
