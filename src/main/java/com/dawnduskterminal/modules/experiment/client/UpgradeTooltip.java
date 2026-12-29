package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.modules.experiment.upgrade.UpgradeSlot;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.mojang.datafixers.util.Either;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;

/** 只替换槽位标题行。说明和附魔仍由原版按照屏幕宽度排版。 */
public record UpgradeTooltip(ItemStack rune, Component title) implements TooltipComponent, ClientTooltipComponent {
    public static void register(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(UpgradeTooltip.class, tooltip -> tooltip);
    }

    public static void gather(RenderTooltipEvent.GatherComponents event) {
        var gear = event.getItemStack();
        if (UpgradeSlot.get(gear) == TowerRune.NONE) return;
        var title = UpgradeSlot.title(gear);
        var lines = event.getTooltipElements();
        for (int i = 1; i < lines.size(); i++) {
            if (title.equals(lines.get(i).left().orElse(null))) {
                lines.set(i, Either.right(new UpgradeTooltip(UpgradeSlot.ingredient(gear), title)));
                if (i + 1 < lines.size() && lines.get(i + 1).left().orElse(null) instanceof Component text) {
                    var parts = text.getString().split("\n");
                    if (parts.length > 1) {
                        lines.remove(i + 1);
                        for (int part = 0; part < parts.length; part++) {
                            lines.add(
                                    i + 1 + part,
                                    Either.left(Component.literal(parts[part]).withStyle(text.getStyle())));
                        }
                    }
                }
                if (event.getMaxWidth() < 0 || event.getMaxWidth() > 240) event.setMaxWidth(240);
                break;
            }
        }
    }

    @Override
    public int getHeight() {
        return 19;
    }

    @Override
    public int getWidth(Font font) {
        return 19 + font.width(title);
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
        graphics.renderFakeItem(rune, x, y);
        graphics.drawString(font, title, x + 19, y + 4, -1);
    }
}
