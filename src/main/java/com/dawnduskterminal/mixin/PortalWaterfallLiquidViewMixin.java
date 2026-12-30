package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.portal.client.PortalWaterfallMesh;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(BlockRenderDispatcher.class)
public abstract class PortalWaterfallLiquidViewMixin {
    @ModifyVariable(method = "renderLiquid", at = @At("HEAD"), argsOnly = true)
    private BlockAndTintGetter ddt$waterfallNeighbors(
            BlockAndTintGetter region, @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) FluidState fluid) {
        var view =
                region instanceof PortalWaterfallMesh.RenderView explicit ? explicit : PortalWaterfallMesh.activeView();
        return view == null ? region : view.neighborsFor(pos, fluid);
    }
}
