package com.dawnduskterminal.modules.experiment.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.util.FastColor;

/** 塔木装备的调色板。每个字符占一格，句点保留底色。 */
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

    void erase(int x, int y, int width, int height) {
        image.fillRect(x * unit, y * unit, width * unit, height * unit, 0);
    }

    private void put(int x, int y, char ink) {
        image.fillRect(x * unit, y * unit, unit, unit, pixel(ink));
    }

    // 各件装备均以同一组封装塔木的高光、木芯和暗边为底。
    static int pixel(char ink) {
        if (ink == '-') return 0;
        int rgb = switch (ink) {
            case '#' -> 0x2A0E00;
            case 'K' -> 0x180900;
            case 'd' -> 0x51452F;
            case 's' -> 0x786A48;
            case 't' -> 0x9F8E5D;
            case 'o' -> 0xC5B172;
            case 'w' -> 0xD9C181;
            case 'T' -> 0xF5DA93;
            case 'L' -> 0xFFF4C0;
            case 'k' -> 0x390212;
            case 'r' -> 0x800101;
            case 'R' -> 0xEE0202;
            case 'P' -> 0xFF7776;
            case 'g' -> 0x648001;
            case 'G' -> 0xBAEE02;
            case 'Y' -> 0xFFD800;
            case 'F' -> 0xFF6A00;
            case 'W' -> 0xFFF5E8;
            case 'v' -> 0x847992;
            case 'S' -> 0xC8CBDB;
            case 'a' -> 0x252626;
            default -> throw new IllegalArgumentException("Unknown tower wood color: " + ink);
        };
        return FastColor.ABGR32.fromArgb32(0xFF000000 | rgb);
    }
}
