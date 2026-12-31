package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.modules.terrain.world.LunarTree;
import com.dawnduskterminal.modules.terrain.world.LunarTreeRasterizer;

import java.util.*;

public final class LunarTreeTest {
    // 三轴各占十位，原点在每个分量上偏移 512，使负坐标也能直接叠加邻接偏移量。
    private static final int ORIGIN = 512 * 1049601;
    private static final int[] NEIGHBORS = neighborOffsets();

    private static int[] neighborOffsets() {
        int[] offsets = new int[26];
        int index = 0;
        for (int x = -1; x <= 1; x++)
            for (int y = -1; y <= 1; y++)
                for (int z = -1; z <= 1; z++)
                    if (x != 0 || y != 0 || z != 0) offsets[index++] = x * 1048576 + y * 1024 + z;
        return offsets;
    }

    public static void main(String[] args) {
        int count = args.length == 0 ? 32 : Integer.parseInt(args[0]);
        for (int sign : new int[] {-1, 1}) {
            checkSingleBlockPath(new LunarTree.Segment(
                    new LunarTree.Point(0, 0, 0), new LunarTree.Point(17, sign * 17, 17), 0.5, 0.5, 0));
        }
        int previous = 0;
        System.out.println("Diameter  Height  Depth  Span  BranchDepth  Tips  Blocks (P05/P50/P95)");
        for (int d = 5; d <= 9; d++) {
            int[][] stats = new int[6][count];
            int ascending = 0, descending = 0;
            for (int s = 0; s < count; s++) {
                var blocks = new HashSet<Integer>();
                var tree = LunarTree.grow(s, d);
                if (!tree.equals(LunarTree.grow(s, d))) throw new AssertionError("seed");
                var starts = new HashSet<LunarTree.Point>();
                int primaryLimbs = 0;
                double trunkHeight = 0;
                LunarTree.Point trunkEnd = null;
                for (var seg : tree) starts.add(seg.a());
                LunarTree.Segment trunk = null;
                for (var seg : tree) {
                    if (seg.depth() == 0) trunk = seg;
                    if (seg.depth() == 1) checkForkAngle(trunk, seg);
                    LunarTreeRasterizer.draw(seg, (i, j, k, axis) -> blocks.add(ORIGIN + i * 1048576 + j * 1024 + k));
                    if (seg.b().y() > 0 && seg.depth() == 0) {
                        trunkEnd = seg.b();
                        trunkHeight = seg.b().y();
                    }
                    if (seg.a().y() > 0 && seg.depth() > 1) {
                        if (seg.b().y() < seg.a().y()) descending++;
                        if (seg.b().y() > seg.a().y()) ascending++;
                    }
                    if (seg.depth() == 1 && seg.a().equals(trunkEnd)) primaryLimbs++;
                    stats[3][s] = Math.max(stats[3][s], seg.depth());
                    if (!starts.contains(seg.b())) {
                        if (seg.startRadius() != 0.5 || seg.endRadius() != 0.5) throw new AssertionError("tip width");
                        checkSingleBlockPath(seg);
                        if (seg.b().y() > 0) stats[4][s]++;
                    }
                }
                if (trunkHeight > 2.05 * d || primaryLimbs < 3 || primaryLimbs > 4)
                    throw new AssertionError("primary branching");
                if (stats[4][s] < 40) throw new AssertionError("canopy branching");
                stats[5][s] = blocks.size();
                int x = 0, X = 0, z = 0, Z = 0;
                for (int n : blocks) {
                    int i = (n >> 20) - 512, j = ((n >> 10) & 1023) - 512, k = (n & 1023) - 512;
                    stats[0][s] = Math.max(stats[0][s], j);
                    stats[1][s] = Math.max(stats[1][s], -j);
                    x = Math.min(x, i);
                    X = Math.max(X, i);
                    z = Math.min(z, k);
                    Z = Math.max(Z, k);
                }
                stats[2][s] = Math.max(X - x, Z - z) + 1;
                var queue = new ArrayDeque<Integer>();
                queue.add(ORIGIN);
                if (!blocks.remove(ORIGIN)) throw new AssertionError("origin");
                while (!queue.isEmpty()) {
                    int pos = queue.pop();
                    for (int off : NEIGHBORS) if (blocks.remove(pos + off)) queue.add(pos + off);
                }
                if (!blocks.isEmpty()) throw new AssertionError(d + " " + s + " " + blocks.size());
            }
            if (ascending == 0 || descending == 0) throw new AssertionError("branch pitch variation");
            System.out.print(d + " ");
            for (var a : stats) {
                Arrays.sort(a);
                System.out.printf("%d/%d/%d ", a[count / 20], a[count / 2], a[count * 19 / 20]);
            }
            System.out.println();
            if (d == 7 && Math.abs(stats[0][count / 2] - 100) > 10) throw new AssertionError("scale");
            if (stats[2][count / 2] <= stats[0][count / 2]) throw new AssertionError("spread");
            if (stats[0][count / 2] <= previous) throw new AssertionError("height");
            previous = stats[0][count / 2];
        }
    }

    private static void checkForkAngle(LunarTree.Segment trunk, LunarTree.Segment branch) {
        double ax = trunk.b().x() - trunk.a().x();
        double ay = trunk.b().y() - trunk.a().y();
        double az = trunk.b().z() - trunk.a().z();
        double bx = branch.b().x() - branch.a().x();
        double by = branch.b().y() - branch.a().y();
        double bz = branch.b().z() - branch.a().z();
        double cosine = (ax * bx + ay * by + az * bz)
                / Math.sqrt((ax * ax + ay * ay + az * az) * (bx * bx + by * by + bz * bz));
        double degrees = Math.toDegrees(Math.acos(Math.clamp(cosine, -1, 1)));
        if (degrees < 18 - 1e-9 || degrees > 75 + 1e-9 || ay * by <= 0) {
            throw new AssertionError("primary fork angle: " + degrees);
        }
    }

    private static void checkSingleBlockPath(LunarTree.Segment segment) {
        var a = segment.a();
        var b = segment.b();
        int[] current = {(int) Math.round(a.x()), (int) Math.round(a.y()), (int) Math.round(a.z())};
        int[] target = {(int) Math.round(b.x()), (int) Math.round(b.y()), (int) Math.round(b.z())};
        int[] visits = {0};
        LunarTreeRasterizer.draw(segment, (x, y, z, axis) -> {
            int distance =
                    Math.max(Math.abs(x - current[0]), Math.max(Math.abs(y - current[1]), Math.abs(z - current[2])));
            if (distance != (visits[0] == 0 ? 0 : 1)) throw new AssertionError("tip has extra blocks or gaps");
            current[0] = x;
            current[1] = y;
            current[2] = z;
            visits[0]++;
        });
        long required = 1
                + Math.max(
                        Math.abs(target[0] - Math.round(a.x())),
                        Math.max(Math.abs(target[1] - Math.round(a.y())), Math.abs(target[2] - Math.round(a.z()))));
        if (visits[0] != required || !Arrays.equals(current, target)) throw new AssertionError("tip length");
    }
}
