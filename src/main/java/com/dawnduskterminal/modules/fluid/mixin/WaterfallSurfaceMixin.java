package com.dawnduskterminal.modules.fluid.mixin;

import com.dawnduskterminal.modules.fluid.client.WaterfallMesh;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LiquidBlockRenderer.class)
public abstract class WaterfallSurfaceMixin {
    /**
     * {@link LiquidBlockRenderer#tesselate(BlockAndTintGetter, BlockPos, VertexConsumer, BlockState, FluidState)}
     * 里获取流体贴图的那次调用，激活的瀑布视图覆盖该位置时改用瀑布贴图
     */
    @WrapOperation(
            method = "tesselate",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/neoforged/neoforge/client/textures/FluidSpriteCache;getFluidSprites(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/FluidState;)[Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;"))
    private TextureAtlasSprite[] ddt$waterfallFlowingSprite(
            BlockAndTintGetter level, BlockPos pos, FluidState fluid, Operation<TextureAtlasSprite[]> original) {
        TextureAtlasSprite[] sprites = original.call(level, pos, fluid);
        if (level instanceof WaterfallMesh.RenderView view && view.usesWaterfallSprite(pos)) {
            return WaterfallMesh.waterfallSprites(sprites);
        }
        return sprites;
    }
}
