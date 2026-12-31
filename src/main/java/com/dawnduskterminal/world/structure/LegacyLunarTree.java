package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.modules.terrain.world.LunarTree.Point;
import com.dawnduskterminal.modules.terrain.world.LunarTree.Segment;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 为旧版结构起点保留原有树形，使相邻区块继续生成时能够接合。 */
final class LegacyLunarTree {
    private final Random random;
    private final List<Segment> segments = new ArrayList<>();

    private LegacyLunarTree(long seed) {
        random = new Random(seed);
    }

    static List<Segment> grow(long seed, int diameter) {
        LegacyLunarTree tree = new LegacyLunarTree(seed);
        double center = diameter % 2 == 0 ? 0.5 : 0;
        Point base = new Point(center, 0, center);
        for (int sign : new int[] {1, -1}) {
            tree.branch(
                    base, diameter, sign, tree.random.nextDouble(0.03, 0.21), tree.random.nextDouble(2 * Math.PI), 0);
        }
        return List.copyOf(tree.segments);
    }

    private void branch(Point p, double d, int sign, double tilt, double azimuth, int depth) {
        boolean tip = d < 1.5;
        double length = 3.83 * Math.pow(d, 1.04) * random.nextDouble(0.83, 1.17);
        double end = tip ? 1 : d * random.nextDouble(0.94, 0.99);
        int steps = (int) Math.ceil(length / 4);
        double step = length / steps;
        for (int i = 0; i < steps; i++) {
            tilt = Math.clamp(tilt * 0.975 + random.nextDouble(-0.105, 0.105), 0.01, 1.49);
            azimuth += random.nextDouble(-0.17, 0.17);
            double radial = step * Math.sin(tilt);
            Point q = new Point(
                    p.x() + radial * Math.cos(azimuth),
                    p.y() + sign * step * Math.cos(tilt),
                    p.z() + radial * Math.sin(azimuth));
            segments.add(
                    new Segment(p, q, (d + (end - d) * i / steps) / 2, (d + (end - d) * (i + 1) / steps) / 2, depth));
            p = q;
        }
        if (tip) return;
        double share = random.nextDouble(0.55, 0.76);
        double turn = random.nextBoolean() ? 1 : -1;
        double heading = azimuth + turn * random.nextDouble(0.18, 0.78);
        branch(
                p,
                Math.max(1, end * Math.sqrt(share)),
                sign,
                tilt * 0.83 + random.nextDouble(0.07, 0.32),
                heading,
                depth + 1);
        branch(
                p,
                Math.max(1, end * Math.sqrt(1 - share)),
                sign,
                tilt * 0.52 + random.nextDouble(0.53, 1.06),
                azimuth - turn * random.nextDouble(1.15, 2.95),
                depth + 1);
    }
}
