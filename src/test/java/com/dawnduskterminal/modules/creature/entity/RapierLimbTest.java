package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import com.dawnduskterminal.modules.creature.entity.RagdollSolver.Rig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;

final class RapierLimbTest {
    static void run(Path cache) {
        // 前四例保留服务端首帧外观、朝向和由后续帧核对的自转。其余各例覆盖高速自转。
        fall(cache, RagdollSkeleton.GHAST_FRUITY, 0, new Quaternionf(0, .99987715f, 0, .015674513f), -.62693965f);
        fall(cache, RagdollSkeleton.GHAST_FRUITY, 2, new Quaternionf(0, .99961144f, 0, .02787376f), -1.1151059f);
        fall(cache, RagdollSkeleton.TOWER_GHAST, 0, new Quaternionf(0, .9999502f, 0, .009982933f), -.39941967f);
        fall(cache, RagdollSkeleton.GHASBIGAIL, 0, new Quaternionf(0, .99990034f, 0, .014118f), -.56473005f);
        fall(cache, RagdollSkeleton.FOREST_RANGER, 0, new Quaternionf().rotationY((float) Math.PI), -2.4f);
        for (float rate : new float[] {-6, 6}) {
            var facing = new Quaternionf().rotationY((float) Math.PI);
            fall(cache, RagdollSkeleton.GHAST_FRUITY, 0, facing, rate);
            fall(cache, RagdollSkeleton.GHASBIGAIL, 0, facing, rate);
            fall(cache, RagdollSkeleton.STRING_LARGE, Float.floatToRawIntBits(1), facing, rate);
        }
    }

    private static void fall(Path cache, RagdollSkeleton base, int appearance, Quaternionf facing, float rate) {
        var skeleton = base.forAppearance(appearance);
        String label = skeleton.id() + " rate=" + rate;
        var origin = new Vec3(.5, skeleton == RagdollSkeleton.GHASBIGAIL ? 104 : 102, .5);
        var tilt = new Vector3f(skeleton.fallSpin(), 0, 0).rotate(facing);
        try (var solver = new RapierSolver(cache)) {
            var floor = new HashMap<BlockPos, Runnable>();
            refresh(solver, floor, origin, skeleton.spawn());
            Frame frame;
            try (var rig = solver.create(skeleton, origin, facing, Vec3.ZERO, new Vec3(tilt.x, tilt.y, tilt.z))) {
                inheritMotion(rig, skeleton, origin, facing, new Vec3(0, rate, 0));
                int sleep = -1;
                for (int age = 0; age < 280; age++) {
                    refresh(solver, floor, rig.position(skeleton.root()), skeleton.terrain());
                    for (int i = 0; i < 3; i++) solver.step();
                    if (age == 8 && skeleton.floating()) check(rig.bounds().minY > 100.02, label + " slow fall");
                    if (sleep >= 0) check(rig.sleeping(), label + " woke without disturbance");
                    else if (rig.sleeping()) sleep = age;
                }
                check(sleep >= 0 && sleep + 100 < 280, label + " sleep age " + sleep);
                check(Math.abs(rig.bounds().minY - 100) < .02, label + " ground contact");
                var parts = new ArrayList<Part>();
                Vec3 root = rig.position(skeleton.root());
                for (int i = 0; i < skeleton.size(); i++) {
                    Vec3 p = rig.position(i).subtract(root);
                    parts.add(new Part((float) p.x, (float) p.y, (float) p.z, rig.rotation(i)));
                }
                var saved = new Frame(skeleton, root, parts, new UUID(0, 1), appearance, true);
                frame = Frame.decode(saved.encode(), base);
                check(frame != null && frame.still() && frame.appearance() == appearance, label + " saved frame");

                // 垂直缓降时肢体可能几乎不偏转。牵引末端，以父子相对转角检验关节确实可以活动。
                var joint = skeleton.joints().getLast();
                int a = skeleton.index(joint.parent()), b = skeleton.index(joint.child());
                var before = rig.rotation(a).conjugate().mul(rig.rotation(b));
                rig.pull(b, new Vec3(0, 2, 3), 3.2);
                check(!rig.sleeping(), label + " pull did not wake");
                double peak = 0;
                for (int i = 0; i < 30; i++) {
                    solver.step();
                    var relative = rig.rotation(a).conjugate().mul(rig.rotation(b));
                    peak = Math.max(peak, 2 * Math.acos(Math.min(1, Math.abs(before.dot(relative)))));
                }
                System.out.println("Rapier " + label + " sleep=" + sleep + " pull=" + peak);
                check(peak > .01, label + " locked joints");
            }
            try (var rig = solver.create(skeleton, frame.root(), new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
                for (int i = 0; i < skeleton.size(); i++) {
                    var p = frame.parts().get(i);
                    rig.place(i, frame.root().add(p.x(), p.y(), p.z()), new Quaternionf(p.rotation()));
                }
                check(rig.canRestore() && !rig.sleeping(), label + " restore");
                for (int i = 0; i < 600 && !rig.sleeping(); i++) solver.step();
                check(rig.sleeping() && Math.abs(rig.bounds().minY - 100) < .02, label + " restored sleep");
                floor.values().forEach(Runnable::run);
                check(!rig.sleeping(), label + " support removal did not wake");
                for (int i = 0; i < 30; i++) solver.step();
                check(rig.bounds().minY < 99.95, label + " support removal did not drop");
            }
        }
    }

    // 服务端地形窗口随根段移动。高速旋转时，静止的初始窗口不足以覆盖落点。
    private static void refresh(
            RapierSolver solver, Map<BlockPos, Runnable> floor, Vec3 root, RagdollSkeleton.TerrainWindow window) {
        var near = new HashSet<BlockPos>();
        if (root.y - window.below() < 100 && root.y + window.above() >= 99) {
            int r = window.radius();
            for (int z = (int) Math.floor(root.z - r); z <= Math.floor(root.z + r); z++) {
                for (int x = (int) Math.floor(root.x - r); x <= Math.floor(root.x + r); x++) {
                    if (Math.abs(x) > 16 || Math.abs(z) > 16) continue;
                    var pos = new BlockPos(x, 99, z);
                    near.add(pos);
                    if (!floor.containsKey(pos)) floor.put(pos, solver.terrain(new AABB(pos)));
                }
            }
        }
        floor.entrySet().removeIf(entry -> {
            if (near.contains(entry.getKey())) return false;
            entry.getValue().run();
            return true;
        });
    }

    // 绑定姿态使用单精度。沿父子链传递自转产生的轨道速度，闭环的末节不再回写根段。
    private static void inheritMotion(Rig rig, RagdollSkeleton skeleton, Vec3 origin, Quaternionf facing, Vec3 spin) {
        for (int i = 0; i < skeleton.size(); i++) {
            var bone = skeleton.bone(i);
            var offset = new Vector3f(bone.x(), bone.y(), bone.z()).rotate(facing);
            rig.place(i, origin.add(offset.x, offset.y, offset.z), facing);
        }
        check(rig.clearPlacement(), skeleton.id() + " placement");
        var linear = new Vec3[skeleton.size()];
        linear[skeleton.root()] = Vec3.ZERO;
        for (var joint : skeleton.joints()) {
            int parent = skeleton.index(joint.parent()), child = skeleton.index(joint.child());
            if (child == skeleton.root()) continue;
            linear[child] = linear[parent].add(spin.cross(rig.position(child).subtract(rig.position(parent))));
        }
        double mass = 0;
        Vec3 sum = Vec3.ZERO;
        for (int i = 0; i < linear.length; i++) {
            double m = skeleton.bone(i).shape().mass();
            sum = sum.add(linear[i].scale(m));
            mass += m;
        }
        Vec3 mean = sum.scale(1 / mass);
        for (int i = 0; i < linear.length; i++) rig.addVelocity(i, linear[i].subtract(mean), spin);
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
