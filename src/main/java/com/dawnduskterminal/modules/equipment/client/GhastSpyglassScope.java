package com.dawnduskterminal.modules.equipment.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.content.GhastSpyglass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

public final class GhastSpyglassScope implements IClientItemExtensions {
    private static final ResourceLocation SCOPE =
            DawnDuskTerminal.id("textures/misc/" + GhastSpyglass.ID + "_scope.png");
    private static final ResourceLocation PORTRAIT =
            DawnDuskTerminal.id("textures/misc/" + GhastSpyglass.ID + "_portrait.png");
    private static final float PORTRAIT_SCALE = 0.52F;
    private static final float CENTER_GAP = 0.02F;

    @Override
    public ResourceLocation getScopeOverlayTexture(ItemStack stack) {
        return SCOPE;
    }

    public static void renderPortrait(
            GuiGraphics graphics, ResourceLocation scope, int x, int y, int depth, int width, int height) {
        if (SCOPE.equals(scope)) {
            int w = Math.round(width * PORTRAIT_SCALE);
            int h = Math.round(height * PORTRAIT_SCALE);
            int left = Math.round(width * (0.5F + CENTER_GAP));
            int top = Math.round(height * (0.5F + CENTER_GAP));
            // 右侧与底部按镜面边界裁切，纹理坐标仍按人物图的完整绘制尺寸计算。
            int visibleWidth = Math.min(w, width - left);
            int visibleHeight = Math.min(h, height - top);
            graphics.blit(PORTRAIT, x + left, y + top, depth + 1, 0.0F, 0.0F, visibleWidth, visibleHeight, w, h);
        }
    }

    /** 镜内已有十字分划，开镜时须隐藏随后绘制的原版准星。 */
    public static void hideCrosshair(RenderGuiLayerEvent.Pre event) {
        if (!VanillaGuiLayers.CROSSHAIR.equals(event.getName())) return;
        Minecraft client = Minecraft.getInstance();
        if (client.options.getCameraType().isFirstPerson()
                && client.player != null
                && client.player.getUseItem().is(GhastSpyglass.ITEM)) {
            event.setCanceled(true);
        }
    }
}
