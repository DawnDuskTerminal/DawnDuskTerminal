package com.dawnduskterminal.modules.equipment.client;

import net.minecraft.util.Mth;

/** 原图决定护甲轮廓和底纹，反光带环绕甲面流动，异色光点逐帧换位。 */
public final class DiracFlow {
    public static final int FRAMES = 16;
    private static final int SPARK_THRESHOLD = Integer.MAX_VALUE / 10;

    // 取自狄拉克锭的暗紫黑和灰绿反光。
    private static final int[] METAL = {
        0x000000, 0x040404, 0x080309, 0x0B070D, 0x0F0A11, 0x110913,
        0x16111A, 0x1C161F, 0x231826, 0x202125, 0x25262A, 0x2A2B2F,
        0x313236, 0x333939, 0x3B4141, 0x424949, 0x566566
    };

    private DiracFlow() {}

    /** 原图和返回值均为 ARGB。上下表面沿正面的横坐标展开。 */
    public static int pixel(int x, int y, int base, int frame) {
        if ((base >>> 24) == 0) return 0;
        frame = Math.floorMod(frame, FRAMES);
        int spark = spark(x, y, frame);
        if (spark != 0) return (base & 0xFF000000) | spark;

        double time = Math.TAU * frame / FRAMES;
        int perimeter = y < 16 ? 32 : x >= 16 && x < 40 ? 24 : 16;
        // 原版头、躯干和四肢的周长分别为 32、24、16 像素。每绕一周，两个波形都回到原相位。
        double u = Math.TAU * (x + 0.5) / perimeter;
        double v = (y + 0.5) * 0.81;
        // 两个方向的扰动使主反光带与较窄的次反光带一起弯曲。
        double swirl = Math.sin(2 * u + 0.45 * v + time) + 0.52 * Math.sin(3 * u - 0.63 * v - time);
        double wave = v + 2 * u - time + 0.82 * swirl;
        double bend = Math.cos(3 * u + 0.37 * v + 2 * time + swirl);
        double gloss = Math.exp(2.42 * (Math.cos(wave) - 1)) * (0.865 + 0.18 * bend);
        double echo = Math.exp(5 * (Math.cos(wave + 2.5 + 0.52 * bend) - 1));
        double grain = Math.min(1, (base & 255) / 90.0);
        double value = 1.4 + 1.3 * swirl + 4.2 * grain + gloss * 11.6 + echo * (7.2 - 1.8 * bend);
        // 限制反光峰值，避免暗底上的高光连成白带。
        int shade = METAL[Math.clamp(Math.round(value), 0, METAL.length - 1)];
        return (base & 0xFF000000) | shade;
    }

    /** 同一帧的所有穿戴者共用同一组光点，相邻帧及首尾帧不在同一像素上连续发光。 */
    private static int spark(int x, int y, int frame) {
        int seed = noise(x, y, frame);
        if (seed >= SPARK_THRESHOLD || noise(x, y, Math.floorMod(frame - 1, FRAMES)) < SPARK_THRESHOLD) return 0;
        // 相邻候选点只保留局部极小值，使亮点保持一像素大小。
        if (seed >= noise(x - 1, y, frame)
                || seed >= noise(x + 1, y, frame)
                || seed >= noise(x, y - 1, frame)
                || seed >= noise(x, y + 1, frame)) return 0;
        float hue = (seed & 1023) / 1024.0F;
        float saturation = 0.45F + ((seed >>> 10) & 255) * (0.40F / 255);
        float brightness = 0.36F + ((seed >>> 18) & 255) * (0.34F / 255);
        return Mth.hsvToRgb(hue, saturation, brightness);
    }

    private static int noise(int x, int y, int frame) {
        return Mth.murmurHash3Mixer((frame * 64 + y + 1) * 128 + x + 1) & Integer.MAX_VALUE;
    }
}
