package com.dawnduskterminal.modules.fluid.mixin;

import com.dawnduskterminal.modules.fluid.client.WaterfallMesh;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(BlockRenderDispatcher.class)
public abstract class WaterfallLiquidViewMixin {
    /**
     * {@link BlockRenderDispatcher#renderLiquid(BlockPos, BlockAndTintGetter, VertexConsumer, BlockState, FluidState)}
     */
    @ModifyVariable(method = "renderLiquid", at = @At("HEAD"), argsOnly = true)
    private BlockAndTintGetter ddt$waterfallNeighbors(
            BlockAndTintGetter region, @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) FluidState fluid) {
        var view = region instanceof WaterfallMesh.RenderView explicit ? explicit : WaterfallMesh.activeView();
        return view == null ? region : view.neighborsFor(pos, fluid);
    }
}
