package com.dawnduskterminal.modules.creature.surface;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/** 弦与液面异常共用体型采样、速度换算和沿岸转向规则。 */
final class SurfaceMovement {
    static final float MIN_SIZE = 0.85F;
    static final float MAX_SIZE = 1.15F;

    /** 大型的基准移速为小型的 {@link #LARGE_SPEED_FACTOR} 倍。 */
    static final double SMALL_BASE_SPEED = 0.80D;

    private static final double LARGE_SPEED_FACTOR = 1.35D;
    static final int[] SHORE_TURNS = {30, -30, 60, -60, 90, -90, 120, -120, 150, -150, 180};

    private SurfaceMovement() {}

    static double naturalMovementSpeed(boolean large, float scale) {
        return SMALL_BASE_SPEED * (large ? LARGE_SPEED_FACTOR : 1.0D) * scale;
    }

    static float randomSizeScale(RandomSource random) {
        return MIN_SIZE + random.nextFloat() * (MAX_SIZE - MIN_SIZE);
    }

    static double surfaceSpeedMultiplier(boolean fast) {
        return fast ? 1.55D : 1.15D;
    }

    static float surfaceStep(double speed) {
        return (float) (speed * 0.5D);
    }

    static float turnOnSurface(float heading, float target) {
        return heading + Mth.clamp(Mth.wrapDegrees(target - heading), -30.0F, 30.0F);
    }
}
