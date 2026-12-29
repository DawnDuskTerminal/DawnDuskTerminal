package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.item.ExperimentArmorItem;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

import java.io.IOException;
import java.util.EnumSet;

/** 物品图与穿戴模型分别在各自的塔木基底上绘制纹饰。 */
public final class TowerArmorArt {
    private TowerArmorArt() {}

    static void icon(TowerPixels art, EquipmentSlot slot, TowerRune rune) {
        TowerArmorBase.icon(art, slot);
        TowerArmorIcons.draw(art, slot, rune);
    }

    public static void textures(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            var textures = Minecraft.getInstance().getTextureManager();
            var source = ExperimentArmorItem.armorTexture(TowerRune.NONE, false);
            try (var stream = resources.open(source);
                    NativeImage original = NativeImage.read(stream);
                    NativeImage wood = TowerArmorBase.skin(original)) {
                var runes = EnumSet.noneOf(TowerRune.class);
                for (var mount : UpgradeModel.MOUNTS) {
                    if (mount.item().get() instanceof ExperimentArmorItem) runes.addAll(mount.runes());
                }
                for (var rune : runes) {
                    NativeImage base = new NativeImage(original.getWidth(), original.getHeight(), false);
                    base.copyFrom(wood);
                    TowerArmorPattern.draw(new TowerPixels(base, base.getWidth() / 64), rune);
                    NativeImage glow = glow(base);
                    textures.register(ExperimentArmorItem.armorTexture(rune, false), new DynamicTexture(base));
                    textures.register(ExperimentArmorItem.armorTexture(rune, true), new DynamicTexture(glow));
                }
            } catch (IOException | IllegalArgumentException error) {
                DawnDuskTerminal.LOGGER.warn("无法读取高塔护甲贴图。", error);
            }
        });
    }

    /** 只让纹路的亮部发光。木纹、凹槽和背光面的暗色继续接受环境光照。 */
    private static NativeImage glow(NativeImage base) {
        NativeImage result = new NativeImage(base.getWidth(), base.getHeight(), true);
        int red = TowerPixels.pixel('R');
        int lime = TowerPixels.pixel('G');
        int pink = TowerPixels.pixel('P');
        int white = TowerPixels.pixel('W');
        for (int y = 0; y < base.getHeight(); y++) {
            for (int x = 0; x < base.getWidth(); x++) {
                int p = base.getPixelRGBA(x, y);
                if (p == red || p == lime || p == pink || p == white) {
                    result.setPixelRGBA(x, y, p);
                }
            }
        }
        return result;
    }
}
