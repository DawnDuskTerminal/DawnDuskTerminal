package com.dawnduskterminal.modules.experiment.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.util.FastColor;

/** 高塔护甲穿戴模型的调色板。每个字符占一格，句点保留底色。 */
record TowerPixels(NativeImage image, int unit) {
    void draw(int x, int y, String... rows) {
        for (int v = 0; v < rows.length; v++) {
            String row = rows[v];
            for (int u = 0; u < row.length(); u++) {
                char ink = row.charAt(u);
                if (ink != '.') put(x + u, y + v, ink);
            }
        }
    }

    private void put(int x, int y, char ink) {
        image.fillRect(x * unit, y * unit, unit, unit, pixel(ink));
    }

    // 各件装备均以同一组封装塔木的高光、木芯和暗边为底。
    static int pixel(char ink) {
        if (ink == '-') return 0;
        int rgb = switch (ink) {
            case 't' -> 0x9F8E5D;
            case 'o' -> 0xC5B172;
            case 'w' -> 0xD9C181;
            case 'T' -> 0xF5DA93;
            case 'k' -> 0x390212;
            case 'r' -> 0x800101;
            case 'R' -> 0xEE0202;
            case 'P' -> 0xFF7776;
            case 'g' -> 0x648001;
            case 'G' -> 0xBAEE02;
            case 'W' -> 0xFFF5E8;
            case 'a' -> 0x252626;
            // 052 晶体的高光。
            case 'V' -> 0xFF4444;
            default -> throw new IllegalArgumentException("Unknown tower wood color: " + ink);
        };
        return FastColor.ABGR32.fromArgb32(0xFF000000 | rgb);
    }
}
