package com.dawnduskterminal.modules.creature.jolt;

import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.creature.entity.RagdollSolver;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.nio.file.Path;
import java.util.ArrayList;

final class JoltTerrainTest {
    static void check() {
        for (var origin : new Vec3[] {
            new Vec3(0, -58, 0),
            new Vec3(-4_221_226, -58, -2_232_818),
            new Vec3(-1_964_859, -58, -8_713_629),
            new Vec3(29_999_000, -58, -29_999_000)
        }) {
            checkShaft(origin, false);
            checkShaft(origin, true);
        }
        for (int x : new int[] {-16, 29_999_008}) {
            try (var world = JoltRuntime.openWorld(Path.of("cache"))) {
                var left = new ArrayList<Runnable>();
                var right = new ArrayList<Runnable>();
                for (int z = -4; z < 4; z++) {
                    for (int i = -4; i < 12; i++) {
                        var remove = world.terrain(block(x + i, z));
                        (i < 0 ? left : right).add(remove);
                    }
                }
                var a = world.create(
                        RagdollSkeleton.FOREST_RANGER,
                        new Vec3(x - 2, 1, 0),
                        new Quaternionf(),
                        Vec3.ZERO,
                        new Vec3(0.6, 0, 0));
                var b = world.create(
                        RagdollSkeleton.FOREST_RANGER,
                        new Vec3(x + 8, 1, 0),
                        new Quaternionf(),
                        Vec3.ZERO,
                        new Vec3(0.6, 0, 0));
                for (int i = 0; i < 600; i++) world.step();
                require(a.sleeping() && b.sleeping(), "平面上的两具尸体未休眠。");
                var start = b.position(0);
                var plane = new AABB(x - 4, -1, -4, x + 12, 0, 4);
                require(touches(a, plane) && touches(b, plane), "完整平面未跨区块合并。");
                var duplicate = world.terrain(block(x - 2, 0));
                duplicate.run();
                world.step();
                require(a.sleeping() && b.sleeping(), "重复登记或移除重叠引用导致误唤醒。");
                int hole = 4 * 12;
                right.get(hole).run();
                world.step();
                require(!touches(a, plane) && !touches(b, plane), "局部删除后仍有旧平面。");
                var patch = world.terrain(new AABB(x, -1, 0, x + 1, -0.5, 1));
                world.step();
                require(!touches(a, plane), "半砖被误合并。");
                patch.run();
                right.set(hole, world.terrain(block(x, 0)));
                world.step();
                require(touches(a, plane) && touches(b, plane) && a.sleeping() && b.sleeping(), "重组改变了无关的休眠状态。");
                left.forEach(Runnable::run);
                for (int i = 0; i < 24; i++) world.step();
                require(!a.sleeping() && a.bounds().minY < -0.5, "整块区域撤去后仍有支撑。");
                require(b.sleeping() && b.position(0).equals(start), "另一侧无关的尸体被错误唤醒。");
                right.forEach(Runnable::run);
                for (int i = 0; i < 24; i++) world.step();
                require(!b.sleeping() && b.bounds().minY < -0.5, "清除地形后存在残留支撑。");
                System.out.println("JOLT_TERRAIN x=" + x + " split=true rejoined=true selectiveWake=true");
            }
        }
    }

    // 两个中间位置分别复现过窄井与宽面净空不足。独立检查实际承重，另由 GameTest 验证自然到期。
    private static void checkShaft(Vec3 origin, boolean wide) {
        var skeleton = RagdollSkeleton.FOREST_RANGER;
        try (var world = JoltRuntime.openWorld(Path.of("cache"))) {
            for (int z = -2; z <= 2; z++) {
                for (int y = -1; y <= 2; y++) {
                    for (int x = -2; x <= 2; x++) {
                        if (y == -1 || Math.max(Math.abs(x), Math.abs(z)) == 1) {
                            world.terrain(new AABB(x, y, z, x + 1, y + 1, z + 1).move(origin));
                        } else if (x == 0 && y == 0 && z == 0) {
                            var support =
                                    wide ? new AABB(0, 0, 0, 1, 0.625, 1) : new AABB(0.375, 0.375, 0, 0.625, 0.625, 1);
                            world.terrain(support.move(origin));
                        }
                    }
                }
            }
            var spin = new Vec3(skeleton.fallSpin(), 0, 0);
            var lower = world.create(skeleton, origin.add(0.5, 0.67, 0.30), new Quaternionf(), Vec3.ZERO, spin);
            require(lower.clearPlacement(), "下层投放位置重叠。");
            for (int i = 0; i < 100 * 3 && !lower.sleeping(); i++) world.step();
            require(lower.sleeping(), "上层投放前下层未休眠。");
            var facing = new Quaternionf().rotationY((float) Math.PI);
            var tilt = facing.transform(skeleton.fallSpin(), 0, 0, new Vector3f());
            var upper = world.create(
                    skeleton, origin.add(0.5, 1.60, 0.5), facing, Vec3.ZERO, new Vec3(tilt.x, tilt.y, tilt.z));
            require(upper.clearPlacement(), "上层投放位置重叠。");
            boolean woke = false;
            for (int i = 0; i < 300 * 3 && (!lower.sleeping() || !upper.sleeping()); i++) {
                world.step();
                woke |= !lower.sleeping();
            }
            var box = upper.bounds().move(origin.reverse());
            require(woke && lower.sleeping() && upper.sleeping() && upper.overlap(true) > 0, "两具未形成休眠承重接触。");
            require(box.minY > 1.125 && box.maxY < 2.98, "上层水平净空不足：" + origin + "，" + box);
            require((box.minX > 0.02 || box.maxX < 0.98) && (box.minZ > 0.02 || box.maxZ < 0.98), "上层受相对井壁夹持。");
            double before = upper.position(0).y;
            require(before - lower.position(0).y >= 0.5, "堆叠高差不足。");
            lower.close();
            require(!upper.sleeping(), "撤除下层后上层未唤醒。");
            for (int i = 0; i < 25 * 3; i++) world.step();
            double drop = before - upper.position(0).y;
            require(drop >= 0.5, "撤除下层后下降不足：" + drop);
            for (int i = 25 * 3; i < 200 * 3 && !upper.sleeping(); i++) world.step();
            require(upper.sleeping() && upper.overlap(false) < 0.02, "撤载后未在 200 刻内接地休眠。");
            System.out.println("JOLT_SHAFT " + origin + " wide=" + wide + " minY=" + box.minY + " drop=" + drop);
        }
    }

    private static boolean touches(RagdollSolver.Rig rig, AABB plane) {
        return rig.obstacles().stream().anyMatch(hit -> plane.equals(hit.terrain()) && hit.normal().y < -0.99);
    }

    private static AABB block(int x, int z) {
        return new AABB(x, -1, z, x + 1, 0, z + 1);
    }

    private static void require(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }
}
