package com.dawnduskterminal.modules.terrain.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 坐标相对于地表。根系与树冠独立抽取随机数，共用分枝规律。 */
public final class LunarTree {
    public record Point(double x, double y, double z) {}

    public record Segment(Point a, Point b, double startRadius, double endRadius, int depth) {}

    private enum Fork {
        FAN,
        INDEPENDENT_PITCH,
        RELATIVE_TO_TRUNK
    }

    // 树冠与根系依次从同一随机序列取值。重建已保存的结构时，改变树冠的取值次数也会改变根系。
    private final Random random;
    private final List<Segment> segments = new ArrayList<>();

    private LunarTree(long seed) {
        random = new Random(seed);
    }

    public static List<Segment> grow(long seed, int diameter) {
        return grow(seed, diameter, Fork.RELATIVE_TO_TRUNK);
    }

    /** 重现上一版已保存的结构起点。 */
    public static List<Segment> growWithFan(long seed, int diameter) {
        return grow(seed, diameter, Fork.FAN);
    }

    /** 重现采用独立仰角的旧版结构起点。 */
    public static List<Segment> growWithIndependentPitch(long seed, int diameter) {
        return grow(seed, diameter, Fork.INDEPENDENT_PITCH);
    }

    private static List<Segment> grow(long seed, int diameter, Fork fork) {
        if (diameter < 5 || diameter > 9) throw new IllegalArgumentException("diameter");
        LunarTree tree = new LunarTree(seed);
        double center = diameter % 2 == 0 ? 0.5 : 0;
        Point base = new Point(center, 0, center);
        for (int sign : new int[] {1, -1}) {
            tree.growHalf(base, diameter, sign, fork);
        }
        return List.copyOf(tree.segments);
    }

    private void growHalf(Point base, int diameter, int sign, Fork forkStyle) {
        double scale = diameter / 7.0;
        double bearing = random.nextDouble(2 * Math.PI);
        double trunkLength = diameter * random.nextDouble(1.5, 1.95);
        double trunkPitch = random.nextDouble(1.32, 1.52);
        Point fork = extend(base, diameter, diameter * 0.88, sign, bearing, trunkPitch, trunkLength, 0);
        int limbs = random.nextInt(3, 5);
        if (forkStyle == Fork.RELATIVE_TO_TRUNK) {
            for (int i = 0; i < limbs; i++) {
                double width = diameter * 0.88 / Math.sqrt(limbs) * random.nextDouble(0.82, 1.18);
                growPrimaryLimb(fork, width, scale, sign, bearing, trunkPitch);
            }
            return;
        }
        boolean fan = forkStyle == Fork.FAN;
        double firstBearing = fan ? random.nextDouble(2 * Math.PI) : bearing;
        for (int i = 0; i < limbs; i++) {
            double heading = fan
                    ? firstBearing + 2 * Math.PI * i / limbs + random.nextDouble(-0.25, 0.25)
                    : firstBearing + random.nextDouble(-Math.PI, Math.PI);
            double width = diameter * 0.88 / Math.sqrt(limbs) * random.nextDouble(0.82, 1.18);
            double pitch = fan
                    ? random.nextDouble(0.40, 0.83)
                    : random.nextDouble(trunkPitch - 1.83, Math.min(1.43, trunkPitch + 0.13));
            scaffold(fork, width, scale, sign, heading, pitch, 1);
        }
    }

    /** 首叉从树干轴线偏转，方位独立抽取。 */
    private void growPrimaryLimb(Point fork, double width, double scale, int sign, double bearing, double trunkPitch) {
        double angle = Math.toRadians(18 + 57 * Math.sqrt(random.nextDouble()));
        double around = random.nextDouble(2 * Math.PI);
        double sinPitch = Math.sin(trunkPitch);
        double cosPitch = Math.cos(trunkPitch);
        double along = Math.cos(angle);
        double across = Math.sin(angle);
        double radial = along * cosPitch - across * Math.cos(around) * sinPitch;
        double tangential = across * Math.sin(around);
        double vertical = along * sinPitch + across * Math.cos(around) * cosPitch;
        double heading = bearing + Math.atan2(tangential, radial);
        double pitch = Math.atan2(vertical, Math.hypot(radial, tangential));
        scaffold(fork, width, scale, sign, heading, pitch, 1);
    }

    private void scaffold(Point base, double width, double scale, int sign, double bearing, double pitch, int depth) {
        if (depth == 4) {
            tip(base, scale, sign, bearing, pitch, depth);
            return;
        }
        double endWidth = Math.max(1.0, width * 0.74);
        double length = (50 - 8 * depth) * scale * random.nextDouble(0.86, 1.14);
        Point end = extend(base, width, endWidth, sign, bearing, pitch, length, depth);
        int sides = random.nextInt(3, 6);
        double side = random.nextBoolean() ? 1 : -1;
        for (int i = 0; i < sides; i++) {
            double along = (i + random.nextDouble(0.55, 0.95)) / (sides + 0.35);
            double sideWidth = Math.max(1, (width + (endWidth - width) * along) * random.nextDouble(0.46, 0.68));
            double sidePitch = Math.clamp(pitch + random.nextDouble(-1.35, 0.54), -0.75, 1.12);
            lateral(
                    interpolate(base, end, along),
                    sideWidth,
                    scale,
                    sign,
                    bearing + side * random.nextDouble(0.53, 1.5),
                    sidePitch,
                    depth + 1,
                    depth == 1 ? 2 : 1);
            side = -side;
        }
        scaffold(
                end,
                endWidth,
                scale,
                sign,
                bearing + random.nextDouble(-0.49, 0.49),
                random.nextDouble(0.63, 1.12),
                depth + 1);
    }

    private void lateral(
            Point base, double width, double scale, int sign, double bearing, double pitch, int depth, int forks) {
        if (forks == 0 || width <= 1.0) {
            tip(base, scale, sign, bearing, pitch, depth);
            return;
        }
        double endWidth = Math.max(1, width * 0.72);
        Point end = extend(
                base,
                width,
                endWidth,
                sign,
                bearing,
                pitch,
                (12 * scale + 5 * width) * random.nextDouble(0.8, 1.2),
                depth);
        double side = random.nextBoolean() ? 1 : -1;
        int branches = random.nextInt(2, 4);
        for (int i = 0; i < branches; i++) {
            double along = (i + random.nextDouble(0.65, 0.98)) / branches;
            lateral(
                    interpolate(base, end, along),
                    Math.max(1, width * 0.62),
                    scale,
                    sign,
                    bearing + side * random.nextDouble(0.43, 1.12),
                    Math.clamp(pitch + random.nextDouble(-0.58, 0.58), -0.75, 1.05),
                    depth + 1,
                    forks - 1);
            side = -side;
        }
        tip(end, scale, sign, bearing + random.nextDouble(-0.29, 0.29), pitch, depth + 1);
    }

    private void tip(Point base, double scale, int sign, double bearing, double pitch, int depth) {
        extend(base, 1, 1, sign, bearing, pitch, scale * random.nextDouble(13, 23), depth);
    }

    private Point extend(
            Point base,
            double width,
            double endWidth,
            int sign,
            double bearing,
            double pitch,
            double length,
            int depth) {
        double horizontal = length * Math.cos(pitch);
        double rise = length * Math.sin(pitch);
        // 下垂的枝梢仍留在所属的地上或地下部分。
        if (rise < 0) rise = Math.max(rise, 1 - base.y() * sign);
        Point end = new Point(
                base.x() + horizontal * Math.cos(bearing),
                base.y() + sign * rise,
                base.z() + horizontal * Math.sin(bearing));
        segments.add(new Segment(base, end, width / 2, endWidth / 2, depth));
        return end;
    }

    private static Point interpolate(Point a, Point b, double fraction) {
        // 侧枝从母枝轴线已穿过的方块起步，避免栅格化后在接点断开。
        return new Point(
                Math.round(a.x() + (b.x() - a.x()) * fraction),
                Math.round(a.y() + (b.y() - a.y()) * fraction),
                Math.round(a.z() + (b.z() - a.z()) * fraction));
    }
}
