package com.dawnduskterminal.modules.experiment.client;

import com.mojang.blaze3d.platform.NativeImage;

/** 穿戴模型只在原甲片的范围内接续被镶嵌遮住的木纹。 */
final class TowerArmorBase {
    private TowerArmorBase() {}

    static NativeImage skin(NativeImage original) {
        int width = original.getWidth();
        if (width != original.getHeight() || width % 64 != 0) {
            throw new IllegalArgumentException("Invalid tower armor atlas size " + width + "x" + original.getHeight());
        }
        var base = new NativeImage(width, width, true);
        var art = new TowerPixels(base, width / 64);
        // 盔顶、额带和两侧甲片。眼睛前的悬空饰物不属于木胎。
        copy(original, art, 8, 0, 8, 8);
        copy(original, art, 0, 8, 32, 3);
        copy(original, art, 0, 11, 8, 2);
        copy(original, art, 16, 11, 8, 2);
        copy(original, art, 24, 11, 8, 4);
        art.draw(0, 9, "Twow.Two", "...wwo.w");
        art.draw(8, 9, "..wTTw..", "w.o..o.w");
        art.draw(16, 9, "owT.wowT", "w.oww...");
        // 胸背与袖口。胸板开口下方的悬饰仍然独立于木胎。
        copy(original, art, 16, 23, 24, 5);
        copy(original, art, 16, 29, 24, 1);
        for (int u : new int[] {22, 34}) {
            art.draw(u, 23, "wTTw", "w..o", "o..t", "o-t-");
        }
        copy(original, art, 40, 16, 16, 9);
        // 靴子的底板与鞋面。护膝和护肩外侧均为悬空纹饰。
        copy(original, art, 8, 16, 4, 4);
        art.draw(8, 16, "toot", "w..o", "o..o", "ottt");
        copy(original, art, 0, 20, 16, 2);
        return base;
    }

    private static void copy(NativeImage source, TowerPixels art, int x, int y, int width, int height) {
        int step = art.unit();
        for (int v = y * step; v < (y + height) * step; v++) {
            for (int u = x * step; u < (x + width) * step; u++) {
                art.image().setPixelRGBA(u, v, source.getPixelRGBA(u, v));
            }
        }
    }
}
