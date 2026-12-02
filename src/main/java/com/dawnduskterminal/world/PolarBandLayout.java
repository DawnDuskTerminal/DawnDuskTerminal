package com.dawnduskterminal.world;

import com.mojang.datafixers.util.Pair;
import net.minecraft.world.level.biome.Climate;

import java.util.ArrayList;
import java.util.List;

/**
 * 极带陆地格布局：每侧 16 格，四轴各一刀的中位数二分。
 *
 * <h2>为什么是这四条轴</h2>
 *
 * <p>占位群系只铺地表陆地，所以温度固定在带内、深度固定为地表 0，真正能切的只有大陆性、湿度、侵蚀与
 * 怪异度。大陆性只切陆地段 {@code [-0.11, 1]}，海洋段留给继承的原版河海；怪异度按绝对值切——正负两侧
 * 的地形与气候分布互为镜像，按符号切只会把同一张群系拆成两张。
 *
 * <h2>为什么切点取中位数</h2>
 *
 * <p>四条轴各自取边际中位数：每刀都把该轴切成两半，16 个正交象限就是各 1/16。不用逐节点的条件中位数，
 * 是因为深层条件中位数在有限区域内抖动很大（种子之间能差 0.05 以上），写死之后反而把格子拆得极不均匀。
 * 切点取三个种子实测的均值；单存档的丰度会像原版群系一样有几个百分点的浮动。
 *
 * <h2>格号</h2>
 *
 * <p>格号是四位二进制，依次对应大陆性、湿度、侵蚀、|怪异度| 是否大于各自切点（1 为大于）。极昼的
 * 10 号格留给白地，极夜的 8 号格留给蓝沙漠——两者都落在"干燥 × 内陆远 × 高侵蚀 × 低 |怪异度|"这一格，
 * 与它们最平坦的原型一致。
 *
 * <h2>谷地窄带</h2>
 *
 * <p>怪异度接近 0 的窄带是原版河流所在的谷地切片。16 格把这条窄带切出去（低 |怪异度| 的半边拆成
 * ±两片），免得与继承的 {@code river} 格子重叠——1.21.1 的选格是最近邻，重叠即平局，胜者由 RTree
 * 的遍历顺序决定。窄带里没有河的地方由最近邻落回低 |怪异度| 那一格。
 */
public final class PolarBandLayout {
    /** 极昼 / 极夜在表里的侧号 */
    public static final int DAWN = 0;

    public static final int DUSK = 1;

    /** 陆地段的起点：海岸带（-0.19 ~ -0.11）留给极带海滩与石岸 */
    public static final float COAST_END = -0.11F;

    public static final float FULL_LOW = -1.0F;
    public static final float FULL_HIGH = 1.0F;
    /** 谷地窄带的半宽，取原版谷地切片的边界 */
    public static final float VALLEY = 0.05F;

    /** 前序堆布局：0 大陆性，1~2 湿度，3~6 侵蚀，7~14 |怪异度|；切点是三颗种子合并样本上的条件中位数 */
    private static final double[] DAWN_CUTS = {
        0.15359, 0.00869, 0.00936, 0.07365, 0.12331, 0.09691, 0.08751, 0.29801, 0.28638, 0.29660, 0.27649, 0.27278,
        0.28223, 0.26323, 0.27725
    };

    private static final double[] DUSK_CUTS = {
        0.15724, 0.00032, -0.04172, -0.05761, 0.01441, -0.08748, -0.01931, 0.30795, 0.29851, 0.30992, 0.28632, 0.29019,
        0.27741, 0.26984, 0.28185
    };

    /** 格号 → 群系：位序为 大陆性、湿度、侵蚀、|怪异度|，id 后缀即这四位 */
    private static final String[] DAWN_BIOMES = {
        "polar_dawn_near_dry_low_valley",
        "polar_dawn_near_dry_low_ridge",
        "polar_dawn_near_dry_high_valley",
        "polar_dawn_near_dry_high_ridge",
        "polar_dawn_near_wet_low_valley",
        "polar_dawn_near_wet_low_ridge",
        "polar_dawn_near_wet_high_valley",
        "polar_dawn_near_wet_high_ridge",
        "polar_dawn_far_dry_low_valley",
        "polar_dawn_far_dry_low_ridge",
        "white_land",
        "polar_dawn_far_dry_high_ridge",
        "polar_dawn_far_wet_low_valley",
        "polar_dawn_far_wet_low_ridge",
        "polar_dawn_far_wet_high_valley",
        "polar_dawn_far_wet_high_ridge"
    };

    private static final String[] DUSK_BIOMES = {
        "polar_dusk_near_dry_low_valley",
        "polar_dusk_near_dry_low_ridge",
        "polar_dusk_near_dry_high_valley",
        "polar_dusk_near_dry_high_ridge",
        "polar_dusk_near_wet_low_valley",
        "polar_dusk_near_wet_low_ridge",
        "polar_dusk_near_wet_high_valley",
        "polar_dusk_near_wet_high_ridge",
        "blue_desert",
        "polar_dusk_far_dry_low_ridge",
        "polar_dusk_far_dry_high_valley",
        "polar_dusk_far_dry_high_ridge",
        "polar_dusk_far_wet_low_valley",
        "polar_dusk_far_wet_low_ridge",
        "polar_dusk_far_wet_high_valley",
        "polar_dusk_far_wet_high_ridge"
    };

    private PolarBandLayout() {}

    public static double[] cuts(int side) {
        return side == DAWN ? DAWN_CUTS.clone() : DUSK_CUTS.clone();
    }

    public static String biomePath(int side, int cell) {
        return (side == DAWN ? DAWN_BIOMES : DUSK_BIOMES)[cell];
    }

    /** 格号：四位二进制，1 表示该轴大于切点 */
    public static int cellOf(int side, double continentalness, double humidity, double erosion, double weirdness) {
        double[] cuts = side == DAWN ? DAWN_CUTS : DUSK_CUTS;
        double[] values = {continentalness, humidity, erosion, Math.abs(weirdness)};
        int node = 0;
        for (int depth = 0; depth < 4; depth++) {
            node = values[depth] > cuts[node] ? node * 2 + 2 : node * 2 + 1;
        }
        return node - 15;
    }

    /**
     * 一格覆盖的盒子
     *
     * <p>低 |怪异度| 的格子避开谷地窄带，因此每格都是 ± 两片；调用方按需逐条加入。
     */
    public static List<Climate.ParameterPoint> points(int side, int cell, Climate.Parameter temperature) {
        double[] cuts = side == DAWN ? DAWN_CUTS : DUSK_CUTS;
        boolean continentalHigh = (cell & 8) != 0;
        boolean humidityHigh = (cell & 4) != 0;
        boolean erosionHigh = (cell & 2) != 0;
        boolean weirdnessHigh = (cell & 1) != 0;

        int node = 0;
        float continentalCut = (float) cuts[node];
        node = continentalHigh ? node * 2 + 2 : node * 2 + 1;
        float humidityCut = (float) cuts[node];
        node = humidityHigh ? node * 2 + 2 : node * 2 + 1;
        float erosionCut = (float) cuts[node];
        node = erosionHigh ? node * 2 + 2 : node * 2 + 1;
        float weirdnessCut = (float) cuts[node];

        Climate.Parameter continental = Climate.Parameter.span(
                continentalHigh ? continentalCut : COAST_END, continentalHigh ? FULL_HIGH : continentalCut);
        Climate.Parameter humidity =
                Climate.Parameter.span(humidityHigh ? humidityCut : FULL_LOW, humidityHigh ? FULL_HIGH : humidityCut);
        Climate.Parameter erosion =
                Climate.Parameter.span(erosionHigh ? erosionCut : FULL_LOW, erosionHigh ? FULL_HIGH : erosionCut);
        Climate.Parameter depth = Climate.Parameter.point(0.0F);

        List<Climate.ParameterPoint> points = new ArrayList<>(2);
        if (weirdnessHigh) {
            points.add(new Climate.ParameterPoint(
                    temperature,
                    humidity,
                    continental,
                    erosion,
                    depth,
                    Climate.Parameter.span(FULL_LOW, -weirdnessCut),
                    0L));
            points.add(new Climate.ParameterPoint(
                    temperature,
                    humidity,
                    continental,
                    erosion,
                    depth,
                    Climate.Parameter.span(weirdnessCut, FULL_HIGH),
                    0L));
        } else {
            points.add(new Climate.ParameterPoint(
                    temperature,
                    humidity,
                    continental,
                    erosion,
                    depth,
                    Climate.Parameter.span(-weirdnessCut, -VALLEY),
                    0L));
            points.add(new Climate.ParameterPoint(
                    temperature,
                    humidity,
                    continental,
                    erosion,
                    depth,
                    Climate.Parameter.span(VALLEY, weirdnessCut),
                    0L));
        }
        return points;
    }

    /** 取该格在正怪异度一侧的那片盒子，供用例构造采样点 */
    public static Climate.ParameterPoint representative(int side, int cell, Climate.Parameter temperature) {
        List<Climate.ParameterPoint> points = points(side, cell, temperature);
        return points.get(points.size() - 1);
    }

    public static List<Pair<Climate.ParameterPoint, String>> all(int side, Climate.Parameter temperature) {
        List<Pair<Climate.ParameterPoint, String>> out = new ArrayList<>(32);
        for (int cell = 0; cell < 16; cell++) {
            String path = biomePath(side, cell);
            for (Climate.ParameterPoint point : points(side, cell, temperature)) {
                out.add(Pair.of(point, path));
            }
        }
        return out;
    }
}
