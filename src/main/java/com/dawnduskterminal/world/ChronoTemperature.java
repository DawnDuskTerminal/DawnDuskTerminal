package com.dawnduskterminal.world;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.DensityFunctionRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/** 路由只采样二维温度噪声，群系源再按当前晨昏线计算基础温度。 */
public final class ChronoTemperature implements DensityFunction.SimpleFunction {
    public static final MapCodec<ChronoTemperature> CODEC = MapCodec.unit(new ChronoTemperature(0L));
    private static final double OFFSET_SCALE = 3500.0D;
    private static final double CURVATURE = 0.65D;
    private static final double DETAIL_SCALE = 1280.0D;
    private static final double DETAIL_WEIGHT = 0.15D;
    private static final double EDGE_WEIGHT = 0.18D;
    /** 仅用于构造极温气候表，基础温度不受此限。 */
    public static final float CLIMATE_LIMIT = 2.0F;

    private final SimplexNoise detail;

    public ChronoTemperature(long seed) {
        this.detail = new SimplexNoise(
                new XoroshiroRandomSource(seed).forkPositional().fromHashOf(DawnDuskTerminal.id("temperature_detail")));
    }

    @Override
    public double compute(FunctionContext context) {
        return this.detail.getValue(context.blockX() / DETAIL_SCALE, context.blockZ() / DETAIL_SCALE);
    }

    @Override
    public double minValue() {
        return -1.0D;
    }

    @Override
    public double maxValue() {
        return 1.0D;
    }

    @Override
    public KeyDispatchDataCodec<ChronoTemperature> codec() {
        return DensityFunctionRegistry.TEMPERATURE_DETAIL_CODEC;
    }

    public static double shift(double noise, int blockX, int blockZ) {
        double distance = ChronoLineState.serverLine().distance(blockX, blockZ);
        return distance / OFFSET_SCALE + DETAIL_WEIGHT * noise;
    }

    /** 普通气候表使用三次映射，以扩大晨昏线附近的温区。 */
    static float ordinaryTemperature(double temperature) {
        double p = Math.clamp(temperature, -1.0D, 1.0D);
        return (float) (p * (1.0D - CURVATURE + CURVATURE * p * p));
    }

    /** 极带边界仅由未映射的基础温度与怪异度决定。 */
    static double bandTemperature(double temperature, double weirdness) {
        return temperature + EDGE_WEIGHT * Mth.clamp(weirdness, -1.0D, 1.0D);
    }
}
