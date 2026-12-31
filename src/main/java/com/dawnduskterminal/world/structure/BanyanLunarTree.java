package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.modules.terrain.world.LunarTree.Point;
import com.dawnduskterminal.modules.terrain.world.LunarTree.Segment;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 为已入存档的榕树式结构件保留原有几何。 */
final class BanyanLunarTree {
    private final Random random;
    private final List<Segment> segments = new ArrayList<>();

    private BanyanLunarTree(long seed) {
        random = new Random(seed);
    }

    static List<Segment> grow(long seed, int diameter) {
        if (diameter < 5 || diameter > 9) throw new IllegalArgumentException("diameter");
        BanyanLunarTree tree = new BanyanLunarTree(seed);
        double center = diameter % 2 == 0 ? 0.5 : 0;
        Point base = new Point(center, 0, center);
        for (int sign : new int[] {1, -1}) {
            tree.growHalf(base, diameter, sign);
        }
        return List.copyOf(tree.segments);
    }

    private void growHalf(Point base, int diameter, int sign) {
        double scale = diameter / 7.0;
        double lean = random.nextDouble(0.06, 0.23);
        double bearing = random.nextDouble(2 * Math.PI);
        Point fork = extend(
                base, diameter, diameter * 0.9, sign, bearing, lean, lean, diameter * random.nextDouble(1.55, 2.05), 0);
        int limbs = random.nextInt(3, 5);
        double firstBearing = random.nextDouble(2 * Math.PI);
        double[] weights = new double[limbs];
        double total = 0;
        for (int i = 0; i < limbs; i++) {
            weights[i] = random.nextDouble(0.72, 1.34);
            total += weights[i];
        }
        for (int i = 0; i < limbs; i++) {
            double width = diameter * 0.9 * Math.sqrt(weights[i] / total);
            double heading = firstBearing + 2 * Math.PI * i / limbs + random.nextDouble(-0.23, 0.23);
            branch(fork, width, scale, sign, heading, random.nextDouble(0.9, 1.32), 1);
        }
    }

    private void branch(Point base, double width, double scale, int sign, double bearing, double tilt, int depth) {
        boolean terminal = width < 1.55;
        double length = (12.0 * scale + 6.4 * width) * random.nextDouble(0.81, 1.19);
        double endWidth = terminal ? 1 : width * random.nextDouble(0.91, 0.97);
        // 枝条由向外延伸逐渐转向竖直方向，树枝上扬，树根下探。
        double endTilt = Math.clamp(tilt - random.nextDouble(0.16, 0.52), 0.18, 1.24);
        Point fork = extend(base, width, endWidth, sign, bearing, tilt, endTilt, length, depth);
        if (terminal) return;

        double share = random.nextDouble(0.54, 0.69);
        double turn = random.nextBoolean() ? 1 : -1;
        branch(
                fork,
                Math.max(1, endWidth * Math.sqrt(share)),
                scale,
                sign,
                bearing + turn * random.nextDouble(0.19, 0.52),
                Math.clamp(endTilt + random.nextDouble(-0.18, 0.32), 0.24, 1.36),
                depth + 1);
        branch(
                fork,
                Math.max(1, endWidth * Math.sqrt(1 - share)),
                scale,
                sign,
                bearing - turn * random.nextDouble(0.7, 1.54),
                Math.clamp(endTilt + random.nextDouble(0.14, 0.65), 0.55, 1.48),
                depth + 1);
    }

    private Point extend(
            Point point,
            double width,
            double endWidth,
            int sign,
            double bearing,
            double startTilt,
            double endTilt,
            double length,
            int depth) {
        int steps = (int) Math.ceil(length / 4);
        double step = length / steps;
        double bend = random.nextDouble(-0.43, 0.43);
        for (int i = 0; i < steps; i++) {
            double t = (i + 0.5) / steps;
            double tilt =
                    Math.clamp(startTilt + (endTilt - startTilt) * t + random.nextDouble(-0.045, 0.045), 0.01, 1.55);
            double heading = bearing + bend * t + random.nextDouble(-0.055, 0.055);
            double radial = step * Math.sin(tilt);
            Point next = new Point(
                    point.x() + radial * Math.cos(heading),
                    point.y() + sign * step * Math.cos(tilt),
                    point.z() + radial * Math.sin(heading));
            segments.add(new Segment(
                    point,
                    next,
                    (width + (endWidth - width) * i / steps) / 2,
                    (width + (endWidth - width) * (i + 1) / steps) / 2,
                    depth));
            point = next;
        }
        return point;
    }
}
