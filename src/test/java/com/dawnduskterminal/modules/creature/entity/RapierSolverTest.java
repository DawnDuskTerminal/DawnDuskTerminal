package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.nio.file.Path;
import java.util.ArrayList;

public final class RapierSolverTest {
    private static final RagdollSkeleton HEAD = RagdollSkeleton.GHASLIME;
    private static final Vec3 ORIGIN = new Vec3(29_999_000.173, 0, 0);
    private static final AABB FLOOR = new AABB(-8, -1, -8, 8, 0, 8).move(ORIGIN);

    public static void run(Path cache) {
        try (var solver = new RapierSolver(cache)) {
            for (var kind : RagdollBackend.Kind.values()) {
                var skeleton = kind.serverSkeleton();
                try (var rig = solver.create(skeleton, ORIGIN, new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
                    check(rig.clearPlacement(), "bind placement " + kind);
                    for (int i = 0; i < 24; i++) solver.step();
                    for (int i = 0; i < skeleton.size(); i++) {
                        check(rig.position(i).y < skeleton.bone(i).y(), "gravity " + kind);
                        check(Math.abs(1 - rig.rotation(i).lengthSquared()) < 1e-4, "rotation " + kind);
                    }
                    check(!solver.contacts(rig.bounds()).isEmpty(), "contact " + kind);
                }
            }
            var floor = solver.terrain(FLOOR);
            try (var body = solver.create(HEAD, ORIGIN.add(0, 1, 0), new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
                solver.step();
                double drop = 1.5 - body.position(0).y;
                check(drop > 0.001 && drop < 0.003, "one substep " + drop);
                for (int i = 0; i < 360; i++) solver.step();
                check(body.sleeping() && Math.abs(body.bounds().minY) < 0.02, "settled on terrain");
                floor.run();
                check(!body.sleeping(), "support removal did not wake");
                solver.step();
                check(body.bounds().minY < -0.001, "support removal did not drop");
                Runnable remove = solver.terrain(FLOOR);
                body.place(0, ORIGIN.add(0, 0.4, 0), new Quaternionf());
                check(!body.clearPlacement() && !body.canRestore() && body.overlap(false) > .09, "terrain penetration");
                var obstacle = body.obstacles().getFirst();
                check(obstacle.normal().y < -.99 && obstacle.terrain().equals(FLOOR), "terrain normal");
                remove.run();
                body.place(0, ORIGIN.add(0, 2, 0), new Quaternionf());
                check(body.canRestore(), "stale collision after reset");
                var probe = new AABB(-1, 1.8, -.2, -.45, 2.2, .2).move(ORIGIN);
                var hit = solver.contacts(probe).getFirst();
                check(hit.rig() == body && hit.normal().x > .99, "living contact normal");
                body.push(hit, 2, .5);
                body.load(hit, 80);
                var v = solver.contacts(probe).getFirst().velocity();
                check(v.x > 0 && v.y < hit.velocity().y, "push and load");
                body.pull(0, new Vec3(-5, 0, 0), .25);
                double delta = v.distanceTo(solver.contacts(probe).getFirst().velocity());
                check(Math.abs(delta - .25) < 1e-6, "bounded drag " + delta);
                body.addVelocity(0, new Vec3(1, 0, 0), new Vec3(0, 1, 0));
                var changed = solver.contacts(probe).getFirst().velocity();
                check(changed.x > v.x && changed.z > v.z, "linear and angular velocity");
            }
            try (var left = solver.create(HEAD, ORIGIN, new Quaternionf(), new Vec3(2, 0, 0), Vec3.ZERO);
                    var right = solver.create(HEAD, ORIGIN.add(1.5, 0, 0), new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
                right.place(0, ORIGIN.add(.95, .5, 0), new Quaternionf());
                check(left.hasCorpseContact() && right.obstacles().getFirst().other() == left, "inter-corpse obstacle");
                right.place(0, ORIGIN.add(1.5, .5, 0), new Quaternionf());
                for (int i = 0; i < 40; i++) solver.step();
                check(right.position(0).x > ORIGIN.x + 1.7 && left.overlap(true) < .02, "momentum transfer");
            }
            var ranger = RagdollSkeleton.FOREST_RANGER;
            try (var rig = solver.create(ranger, ORIGIN, new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
                var head = rig.position(1);
                check(
                        solver.contacts(AABB.ofSize(head.add(.12, .15, 0), .01, .01, .01))
                                .isEmpty(),
                        "capsule corner");
                check(
                        !solver.contacts(AABB.ofSize(head.add(0, .15, 0), .01, .01, .01))
                                .isEmpty(),
                        "capsule cap");
                rig.addVelocity(7, Vec3.ZERO, new Vec3(4, 12, 9));
                for (int i = 0; i < 60; i++) solver.step();
                var knee = rig.rotation(6).conjugate().mul(rig.rotation(7));
                check(Math.abs(knee.y) < .01 && Math.abs(knee.z) < .01, "hinge locked axes");
                var joint = ranger.joints().stream()
                        .filter(j -> ranger.index(j.child()) == 7)
                        .findFirst()
                        .orElseThrow();
                if (knee.w < 0) knee.mul(-1);
                double angle = -2 * Math.atan2(knee.x, knee.w);
                check(angle >= joint.limit1() - .012 && angle <= joint.limit2() + .012, "knee angle " + angle);
            }
        }
        // 初始朝向来自服务端首帧。用两刻后的朝向反推初始自转，并以整段下落轨迹核对。
        ghastEliteSleep(cache, new Quaternionf(0, .99912375f, 0, .041853566f), -1.6746336f);
        ghastEliteSleep(cache, new Quaternionf().rotationY((float) Math.PI / 4), 1.6746336f);
        ghastEliteSleep(cache, new Quaternionf(), 0);
        RapierLimbTest.run(cache);
        RapierMotherTest.run(cache);
        System.out.println(
                "Rapier server: 14 kinds, capsules, joint limits, substep, collisions, drag, load, sleep and wake passed");
    }

    private static void ghastEliteSleep(Path cache, Quaternionf facing, float yawRate) {
        var skeleton = RagdollSkeleton.GHAST_ELITE;
        var origin = new Vec3(.5, 112, .5);
        var spin = new Vec3(0, yawRate, 0);
        try (var solver = new RapierSolver(cache)) {
            var floor = new ArrayList<Runnable>();
            for (int z = -16; z <= 16; z++) {
                for (int x = -16; x <= 16; x++) floor.add(solver.terrain(new AABB(x, 99, z, x + 1, 100, z + 1)));
            }
            var offsets = new Vec3[skeleton.size()];
            var rotations = new Quaternionf[skeleton.size()];
            Vec3 root;
            try (var rig = solver.create(skeleton, origin, facing, Vec3.ZERO, spin)) {
                check(skeleton.size() == 22 && rig.clearPlacement(), "ghast elite placement");
                int sleep = 0;
                double peak = 0;
                for (int tick = 1; tick <= 280; tick++) {
                    for (int i = 0; i < 3; i++) solver.step();
                    if (tick == 70) check(rig.bounds().minY > 100 && !rig.sleeping(), "ghast elite slow fall");
                    for (var joint : skeleton.joints()) {
                        var parent = rig.rotation(skeleton.index(joint.parent()));
                        var child = rig.rotation(skeleton.index(joint.child()));
                        double angle = 2 * Math.acos(Math.min(1, Math.abs(parent.dot(child))));
                        check(angle <= joint.limit2() + .012, "ghast elite hinge limit " + angle);
                        peak = Math.max(peak, angle);
                    }
                    if (sleep != 0) check(rig.sleeping(), "ghast elite woke on unchanged terrain");
                    else if (rig.sleeping()) sleep = tick;
                }
                check(sleep > 0 && sleep <= 200, "ghast elite sleep tick " + sleep + ", yaw rate " + yawRate);
                check(yawRate == 0 || peak > .01, "ghast elite hinges locked");
                check(Math.abs(rig.bounds().minY - 100) < .02, "ghast elite ground contact");
                System.out.println("Rapier ghast elite: yaw rate=" + yawRate + ", sleep=" + sleep + ", peak=" + peak);
                root = rig.position(skeleton.root());
                for (int i = 0; i < skeleton.size(); i++) {
                    Vec3 p = rig.position(i).subtract(root);
                    offsets[i] = new Vec3((float) p.x, (float) p.y, (float) p.z);
                    rotations[i] = rig.rotation(i);
                }
            }
            // 与存档恢复相同，只恢复分段姿态，不继承死亡时的自转或休眠状态。
            try (var rig = solver.create(skeleton, root, new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
                for (int i = 0; i < skeleton.size(); i++) rig.place(i, root.add(offsets[i]), rotations[i]);
                check(rig.canRestore() && !rig.sleeping(), "ghast elite restore");
                for (int i = 0; i < 3 * 200 && !rig.sleeping(); i++) solver.step();
                check(rig.sleeping() && rig.position(0).distanceTo(root) < .04, "ghast elite restored sleep");
                floor.forEach(Runnable::run);
                check(!rig.sleeping(), "ghast elite support removal did not wake");
                for (int i = 0; i < 30; i++) solver.step();
                check(rig.bounds().minY < 99.95, "ghast elite support removal did not drop");
            }
        }
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
