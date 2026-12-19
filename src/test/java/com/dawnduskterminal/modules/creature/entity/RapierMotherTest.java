package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import com.dawnduskterminal.modules.creature.entity.RagdollSolver.Rig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntFunction;

public final class RapierMotherTest {
    private static final RagdollSkeleton MOTHER = RagdollSkeleton.GHAYELLIUPITER;
    private static final Vec3 ORIGIN = new Vec3(.5, 124, .5);
    private static final RagdollSkeleton.TerrainWindow LIMB = new RagdollSkeleton.TerrainWindow(4, 4, 4);

    static void run(Path cache) {
        // 保留现场朝向的浮点位型，另测死亡动量继承允许的两个角速度端点。
        fall(
                cache,
                new Quaternionf(0, Float.intBitsToFloat(1065347817), 0, Float.intBitsToFloat(1020251839)),
                -1.0148106f);
        // 身体朝向由 0° 变为 5.15662° 时，中央足端首次触地曾导致承重链屈曲。
        fall(
                cache,
                new Quaternionf(0, Float.intBitsToFloat(1065336232), 0, Float.intBitsToFloat(1027097098)),
                Float.intBitsToFloat(-1075419546));
        for (float rate : new float[] {-6, 6})
            fall(cache, new Quaternionf().rotationY(135 * (float) (Math.PI / 180)), rate);
    }

    private static void fall(Path cache, Quaternionf facing, float rate) {
        var arm = new Quaterniond[30];
        var foot = new Quaterniond[30];
        Frame frame;
        try (var solver = new RapierSolver(cache);
                var rig = settle(solver, facing, rate)) {
            Vec3 root = rig.position(0);
            var parts = new ArrayList<Part>();
            for (int i = 0; i < MOTHER.size(); i++) {
                Vec3 p = rig.position(i).subtract(root);
                parts.add(new Part((float) p.x, (float) p.y, (float) p.z, rig.rotation(i)));
            }
            var saved = new Frame(MOTHER, root, parts, new UUID(0, 1), 0, true);
            frame = Frame.decode(saved.encode(), MOTHER);
            check(frame != null && frame.still(), "mother frame");
            // 与仅唤醒的同龄分支逐步比较父子相对姿态，排除整体转动和重力引起的偏移。
            rig.wake();
            for (int i = 0; i < arm.length; i++) {
                advance(solver, rig);
                arm[i] = relative(rig, 2, 3);
                foot[i] = relative(rig, 33, 34);
            }
        }
        pull(cache, facing, rate, 3, arm);
        pull(cache, facing, rate, 34, foot);
        restore(cache, frame);
    }

    private static Rig settle(RapierSolver solver, Quaternionf facing, float rate) {
        var floor = new Floor(solver);
        floor.collect(ORIGIN, MOTHER.spawn());
        var rig = solver.create(MOTHER, ORIGIN, facing, Vec3.ZERO, Vec3.ZERO);
        inheritMotion(rig, facing, new Vec3(0, rate, 0));
        int sleep = -1;
        double peak = 0;
        for (int step = 0; step < 600; step++) {
            if (step % 3 == 0) floor.refresh(rig::position);
            solver.step();
            peak = Math.max(peak, limitRatio(rig));
            if (sleep >= 0) check(rig.sleeping(), "mother woke without disturbance");
            else if (rig.sleeping()) sleep = step;
        }
        double bottom = rig.bounds().minY;
        System.out.printf(
                "Rapier mother: rate=%s sleep=%s bottom=%.8f peak=%.8f%n",
                rate, sleep < 0 ? "none" : sleep / 3 + ":" + sleep % 3, bottom, peak);
        check(sleep >= 0 && Math.abs(bottom - 100) < .02, "mother did not settle in 200 ticks");
        check(peak <= 1, "mother joint limit " + peak);
        return rig;
    }

    private static void pull(Path cache, Quaternionf facing, float rate, int child, Quaterniond[] control) {
        try (var solver = new RapierSolver(cache);
                var rig = settle(solver, facing, rate)) {
            var before = relative(rig, child - 1, child);
            rig.pull(child, new Vec3(5.0, 0, 0), 5.0);
            check(!rig.sleeping(), "mother pull did not wake");
            double peak = 0, net = 0;
            for (var reference : control) {
                advance(solver, rig);
                net = reference.difference(relative(rig, child - 1, child)).angle();
                peak = Math.max(peak, net);
            }
            double motion = before.difference(relative(rig, child - 1, child)).angle();
            System.out.printf(
                    "Rapier mother pull: child=%d relative=%.8f net=%.8f peak=%.8f%n", child, motion, net, peak);
            check(peak > .001, "mother pull response " + child + ": " + peak);
            if (child == 3) check(motion > .001 && net > .001, "mother arm response at step 30");
            for (int i = control.length; i < 600 && !rig.sleeping(); i++) advance(solver, rig);
            check(rig.sleeping(), "mother did not settle after pull");
        }
    }

    // 重载时先按存档姿态采集地形，再创建刚体。速度、关节与休眠标志均不入档。
    private static void restore(Path cache, Frame frame) {
        try (var solver = new RapierSolver(cache)) {
            var floor = new Floor(solver);
            IntFunction<Vec3> position = i -> {
                var part = frame.parts().get(i);
                return frame.root().add(part.x(), part.y(), part.z());
            };
            floor.refresh(position);
            try (var rig = solver.create(frame.skeleton(), frame.root(), new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
                for (int i = 0; i < MOTHER.size(); i++) {
                    rig.place(
                            i,
                            position.apply(i),
                            new Quaternionf(frame.parts().get(i).rotation()));
                }
                check(rig.canRestore() && !rig.sleeping(), "mother restore");
                int steps = 0;
                while (steps < 600 && !rig.sleeping()) {
                    if (steps % 3 == 0) floor.refresh(rig::position);
                    advance(solver, rig);
                    steps++;
                }
                check(rig.sleeping() && Math.abs(rig.bounds().minY - 100) < .02, "restored mother sleep");
                double height = rig.position(0).y;
                floor.blocks.values().forEach(Runnable::run);
                check(!rig.sleeping(), "mother support removal did not wake");
                for (int i = 0; i < 78; i++) {
                    advance(solver, rig);
                    check(!rig.sleeping(), "mother asleep without support");
                }
                double drop = height - rig.position(0).y;
                System.out.printf("Rapier restored mother: sleep after %d steps, drop=%.8f%n", steps, drop);
                check(drop > .5, "mother did not fall after support removal");
            }
        }
    }

    private static void advance(RapierSolver solver, Rig rig) {
        solver.step();
        check(limitRatio(rig) <= 1, "mother joint limit after disturbance");
    }

    // 与服务端死亡交接一致：先以单精度绑定姿态试放，再逐段传播轨道速度，最后消除质心平移。
    private static void inheritMotion(Rig rig, Quaternionf facing, Vec3 spin) {
        for (int i = 0; i < MOTHER.size(); i++) {
            var b = MOTHER.bone(i);
            var p = new Vector3f(b.x(), b.y(), b.z()).rotate(facing);
            rig.place(i, ORIGIN.add(p.x, p.y, p.z), facing);
        }
        check(rig.clearPlacement(), "mother placement");
        Vec3[] linear = new Vec3[MOTHER.size()];
        linear[0] = Vec3.ZERO;
        for (var j : MOTHER.joints()) {
            int parent = MOTHER.index(j.parent()), child = MOTHER.index(j.child());
            linear[child] = linear[parent].add(spin.cross(rig.position(child).subtract(rig.position(parent))));
        }
        double mass = 0;
        Vec3 sum = Vec3.ZERO;
        for (int i = 0; i < linear.length; i++) {
            double m = MOTHER.bone(i).shape().mass();
            sum = sum.add(linear[i].scale(m));
            mass += m;
        }
        Vec3 mean = sum.scale(1 / mass);
        for (int i = 0; i < linear.length; i++) rig.addVelocity(i, linear[i].subtract(mean), spin);
    }

    private static Quaterniond relative(RagdollScene.Pose pose, int parent, int child) {
        return new Quaterniond(pose.rotation(parent))
                .conjugate()
                .mul(new Quaterniond(pose.rotation(child)))
                .normalize();
    }

    // 服务端的轴序为 Y、Z、X，客户端为负 Y、X、Z。扭转限位对称，两个摆动限位相同。
    public static double limitRatio(RagdollScene.Pose pose) {
        double peak = 0;
        for (var j : MOTHER.joints()) {
            var q = relative(pose, MOTHER.index(j.parent()), MOTHER.index(j.child()));
            double twist = 2 * Math.atan2(Math.abs(q.y), Math.abs(q.w));
            double swing = 2 * Math.atan2(Math.max(Math.abs(q.x), Math.abs(q.z)), Math.abs(q.w));
            peak = Math.max(peak, Math.max(twist / j.limit1(), swing / j.limit2()));
        }
        return peak;
    }

    private static final class Floor {
        final RapierSolver solver;
        final Map<BlockPos, Runnable> blocks = new HashMap<>();
        final Set<BlockPos> nearby = new HashSet<>();

        Floor(RapierSolver solver) {
            this.solver = solver;
        }

        void refresh(IntFunction<Vec3> position) {
            nearby.clear();
            collect(position.apply(0), MOTHER.terrain());
            for (int i = 1; i < MOTHER.size(); i++) collect(position.apply(i), LIMB);
            blocks.entrySet().removeIf(entry -> {
                if (nearby.contains(entry.getKey())) return false;
                entry.getValue().run();
                return true;
            });
        }

        void collect(Vec3 p, RagdollSkeleton.TerrainWindow window) {
            if (p.y - window.below() >= 100 || p.y + window.above() < 99) return;
            int r = window.radius();
            for (int z = (int) Math.floor(p.z - r); z <= Math.floor(p.z + r); z++) {
                for (int x = (int) Math.floor(p.x - r); x <= Math.floor(p.x + r); x++) {
                    if (Math.abs(x) > 16 || Math.abs(z) > 16) continue;
                    var pos = new BlockPos(x, 99, z);
                    if (nearby.add(pos)) blocks.computeIfAbsent(pos, key -> solver.terrain(new AABB(key)));
                }
            }
        }
    }

    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }
}
