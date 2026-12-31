package com.dawnduskterminal.modules.creature.ranger.client;

import com.dawnduskterminal.modules.creature.ranger.RangerInventoryMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public final class RangerInventoryScreen extends AbstractContainerScreen<RangerInventoryMenu> {
    private static final ResourceLocation BACKGROUND =
            ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");

    public RangerInventoryScreen(RangerInventoryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 204;
        inventoryLabelY = 110;
    }

    @Override
    public void render(GuiGraphics graphics, int x, int y, float partialTick) {
        super.render(graphics, x, y, partialTick);
        renderTooltip(graphics, x, y);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int x, int y) {
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, 107);
        graphics.blit(BACKGROUND, leftPos, topPos + 107, 0, 126, imageWidth, 96);
        graphics.fill(leftPos + 97, topPos + 17, leftPos + 169, topPos + 35, 0xffc6c6c6);
        graphics.renderOutline(leftPos + 105, topPos + 21, 10, 10, 0xff486738);
        graphics.drawString(
                font, Component.translatable("options.mainHand"), leftPos + 118, topPos + 22, 0xff384637, false);
        graphics.renderOutline(leftPos + 7, topPos + 89, 18, 18, 0xff486738);
    }
}
