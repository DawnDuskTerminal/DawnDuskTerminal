package com.dawnduskterminal.modules.terrain.world;

import com.dawnduskterminal.modules.terrain.world.LunarTree.Segment;

/** 对每段渐细的枝干按方块中心到轴线的距离取样。 */
public final class LunarTreeRasterizer {
    private LunarTreeRasterizer() {}

    public enum Axis {
        X,
        Y,
        Z
    }

    public interface Sink {
        void put(int x, int y, int z, Axis axis);
    }

    public static void draw(Segment segment, Sink sink) {
        draw(segment, sink, true);
    }

    public static void draw(Segment segment, Sink sink, boolean thinTips) {
        var a = segment.a();
        var b = segment.b();
        double dx = b.x() - a.x(), dy = b.y() - a.y(), dz = b.z() - a.z();
        Axis axis = Math.abs(dy) >= Math.max(Math.abs(dx), Math.abs(dz))
                ? Axis.Y
                : Math.abs(dx) > Math.abs(dz) ? Axis.X : Axis.Z;
        boolean singleBlock = segment.startRadius() <= 0.5 && segment.endRadius() <= 0.5;
        // 粗枝保留面连接，单格细枝可以沿棱或角相接。
        int x = (int) Math.round(a.x()), y = (int) Math.round(a.y()), z = (int) Math.round(a.z());
        int u = (int) Math.round(b.x()), v = (int) Math.round(b.y()), w = (int) Math.round(b.z());
        if (singleBlock && thinTips) {
            int steps = Math.max(Math.abs(u - x), Math.max(Math.abs(v - y), Math.abs(w - z)));
            sink.put(x, y, z, axis);
            for (int i = 1; i <= steps; i++) {
                double fraction = (double) i / steps;
                sink.put(
                        x + (int) Math.round((u - x) * fraction),
                        y + (int) Math.round((v - y) * fraction),
                        z + (int) Math.round((w - z) * fraction),
                        axis);
            }
            return;
        }
        sink.put(x, y, z, axis);
        while (x != u || y != v || z != w) {
            double tx = crossing(x, u, a.x(), dx), ty = crossing(y, v, a.y(), dy), tz = crossing(z, w, a.z(), dz);
            if (tx <= ty && tx <= tz) x += Integer.compare(u, x);
            else if (ty <= tz) y += Integer.compare(v, y);
            else z += Integer.compare(w, z);
            sink.put(x, y, z, axis);
        }
        if (singleBlock) return;
        // 沿位移最大的轴逐层取样，每层仅检查轴线附近。
        double radius = Math.max(segment.startRadius(), segment.endRadius());
        switch (axis) {
            case X -> fill(a.x(), a.y(), a.z(), dx, dy, dz, radius, segment, sink, axis);
            case Y ->
                fill(
                        a.y(),
                        a.z(),
                        a.x(),
                        dy,
                        dz,
                        dx,
                        radius,
                        segment,
                        (i, j, k, direction) -> sink.put(k, i, j, direction),
                        axis);
            case Z ->
                fill(
                        a.z(),
                        a.x(),
                        a.y(),
                        dz,
                        dx,
                        dy,
                        radius,
                        segment,
                        (i, j, k, direction) -> sink.put(j, k, i, direction),
                        axis);
        }
    }

    private static void fill(
            double a,
            double b,
            double c,
            double da,
            double db,
            double dc,
            double radius,
            Segment segment,
            Sink sink,
            Axis axis) {
        double square = da * da + db * db + dc * dc;
        double reach = 2 * radius;
        int first = (int) Math.ceil(Math.min(a, a + da) - radius);
        int last = (int) Math.floor(Math.max(a, a + da) + radius);
        for (int i = first; i <= last; i++) {
            double offset = i - a;
            double along = Math.clamp(offset / da, 0, 1);
            double centerB = b + along * db;
            double centerC = c + along * dc;
            for (int j = (int) Math.ceil(centerB - reach); j <= centerB + reach; j++) {
                for (int k = (int) Math.ceil(centerC - reach); k <= centerC + reach; k++) {
                    double pb = j - b, pc = k - c;
                    double t = Math.clamp((offset * da + pb * db + pc * dc) / square, 0, 1);
                    double thickness = segment.startRadius() + t * (segment.endRadius() - segment.startRadius());
                    double pa = offset - t * da;
                    pb -= t * db;
                    pc -= t * dc;
                    if (pa * pa + pb * pb + pc * pc < thickness * thickness) sink.put(i, j, k, axis);
                }
            }
        }
    }

    private static double crossing(int cell, int target, double start, double delta) {
        return cell == target ? Double.POSITIVE_INFINITY : (cell + 0.5 * Integer.compare(target, cell) - start) / delta;
    }
}
