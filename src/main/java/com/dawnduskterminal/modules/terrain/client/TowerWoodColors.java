package com.dawnduskterminal.modules.terrain.client;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import org.jetbrains.annotations.Nullable;
import twilightforest.util.ColorUtil;
import twilightforest.util.SimplexNoiseHelper;

/**
 * 塔木木板的按坐标着色。
 *
 * <p>直接复用暮色森林给 {@code twilightforest:towerwood} 取色的噪声与 HSV 公式，
 * 保证项目里使用塔木木板贴图的方块和原版塔木木板站在同一处时颜色相同。
 * 无坐标时与暮色森林一样返回 -1。
 */
public final class TowerWoodColors {
    /** 暮色森林方块取色器在没有世界坐标时返回的无着色值 */
    public static final int DEFAULT_COLOR = -1;

    public static int color(@Nullable BlockAndTintGetter level, @Nullable BlockPos pos) {
        if (level == null || pos == null) {
            return DEFAULT_COLOR;
        }
        float f = SimplexNoiseHelper.rippleFractalNoise(2, 32.0F, pos, 0.4F, 1.0F, 2.0F);
        return 0xFF000000 | ColorUtil.hsvToRGB(0.1F, 1.0F - f, (f + 2.0F) / 3.0F);
    }

    private TowerWoodColors() {}
}
