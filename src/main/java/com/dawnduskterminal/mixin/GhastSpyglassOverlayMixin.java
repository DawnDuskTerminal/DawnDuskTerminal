package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.equipment.client.GhastSpyglassScope;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Gui.class)
abstract class GhastSpyglassOverlayMixin {
    @WrapOperation(
            method = "renderSpyglassOverlay",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIFFIIII)V"))
    private void ddt$drawScopeLayers(
            GuiGraphics graphics,
            ResourceLocation texture,
            int x,
            int y,
            int depth,
            float u,
            float v,
            int width,
            int height,
            int textureWidth,
            int textureHeight,
            Operation<Void> original) {
        original.call(graphics, texture, x, y, depth, u, v, width, height, textureWidth, textureHeight);
        GhastSpyglassScope.renderPortrait(graphics, texture, x, y, depth, width, height);
    }
}
