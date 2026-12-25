package com.dawnduskterminal.modules.fluid.mixin;

import com.dawnduskterminal.modules.fluid.client.WaterfallMesh;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.RenderChunkRegion;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.core.SectionPos;
import net.neoforged.neoforge.client.event.AddSectionGeometryEvent.AdditionalSectionRenderer;
import org.spongepowered.asm.mixin.Mixin;

import java.util.List;

@Mixin(SectionCompiler.class)
public abstract class WaterfallSectionMixin {
    /**
     * {@link SectionCompiler#compile(SectionPos, RenderChunkRegion, VertexSorting, SectionBufferBuilderPack, List)}
     */
    @WrapMethod(
            method =
                    "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;")
    private SectionCompiler.Results ddt$joinWaterfallAndFluidMeshes(
            SectionPos section,
            RenderChunkRegion region,
            VertexSorting sorting,
            SectionBufferBuilderPack pack,
            List<AdditionalSectionRenderer> additions,
            Operation<SectionCompiler.Results> original) {
        for (var addition : additions) {
            if (addition instanceof WaterfallMesh waterfall) {
                var previous = WaterfallMesh.activeView();
                WaterfallMesh.setActiveView(waterfall.view(region));
                try {
                    return original.call(section, region, sorting, pack, additions);
                } finally {
                    WaterfallMesh.setActiveView(previous);
                }
            }
        }
        return original.call(section, region, sorting, pack, additions);
    }
}
