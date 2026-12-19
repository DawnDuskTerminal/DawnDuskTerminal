package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.frostfleee.physics.CapsuleCollisionTest;
import com.dawnduskterminal.frostfleee.physics.JointTest;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.nio.file.Path;

public final class FrostfleeeSolverTest {
    private static final RagdollSkeleton HEAD = RagdollSkeleton.GHASLIME;
    private static final Vec3 ORIGIN = new Vec3(29_999_000.173, 0, 0);
    private static final AABB FLOOR = new AABB(-8, -1, -8, 8, 0, 8).move(ORIGIN);

    public static void main(String[] args) {
        CapsuleCollisionTest.main(args);
        JointTest.main(args);
        lifecycle();
        try (var solver = RagdollBackend.FROSTFLEEE.openServer(Path.of("."))) {
            check(solver.getClass() == FrostfleeeSolver.class, "wrong solver");
            for (var kind : RagdollBackend.Kind.values()) {
                var skeleton = kind.serverSkeleton();
                try (var rig =
                        solver.create(skeleton, ORIGIN, new Quaternionf().rotationY(.61f), Vec3.ZERO, Vec3.ZERO)) {
                    check(rig.clearPlacement(), "bind placement " + kind);
                    for (int i = 0; i < 24; i++) solver.step();
                    for (int i = 0; i < skeleton.size(); i++) {
                        check(rig.position(i).y < skeleton.bone(i).y(), "gravity " + kind);
                        check(Math.abs(1 - rig.rotation(i).lengthSquared()) < 1e-4, "rotation " + kind);
                    }
                    check(!solver.contacts(rig.bounds()).isEmpty(), "contact " + kind);
                }
            }
            spinningLanding(solver, RagdollSkeleton.GHAYELLIUPITER, 24, 1.5162835f, -.5292828f);
            spinningLanding(solver, RagdollSkeleton.GHAST_FRUITY, 2, 2.7f, -.9424778f);
            spinningLanding(solver, RagdollSkeleton.GHASBIGAIL, 4, 1.6178323f, -.56473005f);
            spinningLanding(solver, RagdollSkeleton.TOWER_GHAST, 2, 2.7f, -.9424778f);
            spinningLanding(solver, RagdollSkeleton.GHAST_ELITE, 12, 0, -6);
            eliteSupport(solver);
            supportAndDrag(solver);
            dragFriction(solver);
            collisions(solver);
            capsuleAndJoint(solver);
            check(solver.contacts(FLOOR.inflate(10)).isEmpty(), "stale rig");
        }
        System.out.println(
                "Frostfleee server: 14 kinds, terrain, collisions, joint frames, drag, load and release passed");
    }

    private static void lifecycle() {
        var solver = new FrostfleeeSolver();
        var floor = solver.terrain(FLOOR);
        var rig = solver.create(HEAD, ORIGIN, new Quaternionf(), Vec3.ZERO, Vec3.ZERO);
        rig.close();
        rig.wake();
        rig.close();
        try {
            rig.position(0);
            throw new AssertionError("removed rig still live");
        } catch (IllegalStateException expected) {
            check(expected.getMessage().contains("removed"), expected.toString());
        }
        var live = solver.create(HEAD, ORIGIN, new Quaternionf(), Vec3.ZERO, Vec3.ZERO);
        solver.close();
        floor.run();
        live.close();
        solver.close();
        try {
            solver.step();
            throw new AssertionError("closed scene advanced");
        } catch (IllegalStateException expected) {
            check(expected.getMessage().contains("invalid Frostfleee scene"), expected.toString());
        }
    }

    private static void spinningLanding(
            RagdollSolver solver, RagdollSkeleton skeleton, int height, float yaw, float rate) {
        var remove = solver.terrain(new AABB(-16, 99, -16, 17, 100, 17));
        var center = new Vec3(.5, 100 + height, .5);
        var facing = new Quaternionf().rotationY((180 - yaw) * Mth.DEG_TO_RAD);
        // 整体绕质心自转，各段同时继承切向速度。寿命末尾须为重连留出一百刻以上。
        try (var rig = solver.create(skeleton, center, facing, Vec3.ZERO, new Vec3(0, rate, 0))) {
            int ticks = skeleton == RagdollSkeleton.GHAYELLIUPITER
                    ? 500
                    : skeleton == RagdollSkeleton.GHAST_ELITE ? 600 : 180;
            double bend = 0;
            for (int i = 0; i < ticks * 3 && !rig.sleeping(); i++) {
                solver.step();
                for (var joint : skeleton.joints()) {
                    var parent = rig.rotation(skeleton.index(joint.parent()));
                    var child = rig.rotation(skeleton.index(joint.child()));
                    bend = Math.max(bend, parent.difference(child).normalize().angle());
                }
            }
            check(bend > .001, "rigid landing " + skeleton.id());
            check(rig.sleeping() && Math.abs(rig.bounds().minY - 100) < .02, "spinning landing " + skeleton.id());
            remove.run();
            check(!rig.sleeping(), "lost support " + skeleton.id());
            double y = rig.position(0).y;
            for (int i = 0; i < 15; i++) solver.step();
            check(rig.position(0).y < y - .05, "unsupported " + skeleton.id());
        }
    }

    private static void eliteSupport(RagdollSolver solver) {
        var floor = solver.terrain(FLOOR.inflate(8, 0, 8));
        try (var rig = solver.create(
                RagdollSkeleton.GHAST_ELITE,
                ORIGIN.add(0, 18, 0),
                new Quaternionf().rotationY((float) Math.PI),
                Vec3.ZERO,
                Vec3.ZERO)) {
            for (int i = 1; i <= 720; i++) solver.step();
            check(rig.sleeping() && Math.abs(rig.bounds().minY) < .02, "elite terrain support");
            rig.wake();
            for (int i = 1; i <= 600; i++) {
                var box = AABB.ofSize(rig.position(0).add(0, 4, 0), .9, .016, .9);
                var hit = solver.contacts(box).getFirst();
                rig.load(hit, 9.81 * 22.5);
                solver.step();
            }
            check(rig.sleeping(), "elite sustained load");
        }
        floor.run();
    }

    private static void supportAndDrag(RagdollSolver solver) {
        var floor = solver.terrain(FLOOR);
        try (var body = solver.create(HEAD, ORIGIN.add(0, 1, 0), new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
            solver.step();
            double drop = 1.5 - body.position(0).y;
            check(Math.abs(drop - 32.0 * 5 / (9 * 60 * 60)) < 1e-8, "one 1/60 step " + drop);
            for (int i = 0; i < 360; i++) solver.step();
            check(body.sleeping() && Math.abs(body.bounds().minY) < .02, "settled on terrain");
            floor.run();
            check(!body.sleeping(), "support removal did not wake");
            solver.step();
            check(body.bounds().minY < -.001, "support removal did not drop");
            Runnable remove = solver.terrain(FLOOR);
            floor.run();
            body.place(0, ORIGIN.add(0, .4, 0), new Quaternionf());
            check(!body.clearPlacement() && !body.canRestore() && body.overlap(false) > .09, "terrain penetration");
            var obstacle = body.obstacles().getFirst();
            check(obstacle.normal().y < -.99 && obstacle.terrain().equals(FLOOR), "terrain normal");
            remove.run();
            body.place(0, ORIGIN.add(0, 2, 0), new Quaternionf());
            check(body.canRestore(), "stale terrain");
            var probe = new AABB(-1, 1.8, -.2, -.45, 2.2, .2).move(ORIGIN);
            var hit = solver.contacts(probe).getFirst();
            check(hit.rig() == body && hit.normal().x > .99, "living contact normal");
            body.push(hit, 2, .5);
            body.load(hit, 80);
            var v = solver.contacts(probe).getFirst().velocity();
            check(Math.abs(v.x - 1) < 1e-6 && v.y < hit.velocity().y, "shared push and load");
            body.pull(0, new Vec3(-5, 0, 0), .25);
            double delta = v.distanceTo(solver.contacts(probe).getFirst().velocity());
            check(Math.abs(delta - .25) < 1e-6, "bounded drag " + delta);
            body.addVelocity(0, new Vec3(1, 0, 0), new Vec3(0, 1, 0));
            var changed = solver.contacts(probe).getFirst().velocity();
            check(changed.x > v.x && changed.z > v.z, "linear and angular point velocity");
        }
    }

    private static void dragFriction(RagdollSolver solver) {
        var floor = solver.terrain(FLOOR);
        try {
            double normal = slide(solver, 0.8);
            double lowered = slide(solver, 0.15);
            double restored = slide(solver, -1);
            check(lowered > normal * 1.5, "drag friction " + lowered + " vs " + normal);
            check(Math.abs(restored - normal) < 1e-6, "restored friction " + restored + " vs " + normal);
            try (var rig = solver.create(HEAD, ORIGIN.add(0, .5, 0), new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
                try {
                    rig.setFriction(-1);
                    throw new AssertionError("negative friction accepted");
                } catch (IllegalArgumentException expected) {
                    check(true, "negative friction rejected");
                }
                rig.setFriction(.8);
            }
        } finally {
            floor.run();
        }
    }

    private static double slide(RagdollSolver solver, double friction) {
        try (var rig = solver.create(HEAD, ORIGIN.add(0, .5, 0), new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
            for (int i = 0; i < 30; i++) solver.step();
            if (friction == -1) {
                rig.setFriction(.15);
                rig.setFriction(.8);
            } else {
                rig.setFriction(friction);
            }
            rig.addVelocity(0, new Vec3(3, 0, 0), Vec3.ZERO);
            check(
                    Math.abs(rig.velocity(0).x - 3) < 0.01 && Math.abs(rig.velocity(0).y) < 0.01,
                    "velocity getter " + rig.velocity(0));
            for (int i = 0; i < 60; i++) solver.step();
            return rig.position(0).x - ORIGIN.x;
        }
    }

    private static void collisions(RagdollSolver solver) {
        try (var left = solver.create(HEAD, ORIGIN, new Quaternionf(), new Vec3(2, 0, 0), Vec3.ZERO);
                var right = solver.create(HEAD, ORIGIN.add(1.5, 0, 0), new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
            right.place(0, ORIGIN.add(.95, .5, 0), new Quaternionf());
            var hit = right.obstacles().getFirst();
            check(left.hasCorpseContact() && hit.other() == left && hit.normal().x < -.99, "inter-corpse obstacle");
            check(!right.canRestore() && !left.clearPlacement(), "overlapping placement");
            right.place(0, ORIGIN.add(1.5, .5, 0), new Quaternionf());
            for (int i = 0; i < 40; i++) solver.step();
            check(right.position(0).x > ORIGIN.x + 1.7 && left.overlap(true) < .02, "momentum transfer");
        }
    }

    private static void capsuleAndJoint(RagdollSolver solver) {
        var ranger = RagdollSkeleton.FOREST_RANGER;
        try (var rig = solver.create(ranger, ORIGIN, new Quaternionf(), Vec3.ZERO, Vec3.ZERO)) {
            var head = rig.position(1);
            var corner = AABB.ofSize(head.add(.12, .15, 0), .01, .01, .01);
            var cap = AABB.ofSize(head.add(0, .15, 0), .01, .01, .01);
            check(
                    solver.contacts(corner).isEmpty()
                            && solver.contacts(cap).getFirst().part() == 1,
                    "capsule cap");
            var removeCorner = solver.terrain(corner);
            check(rig.clearPlacement(), "capsule corner");
            var removeCap = solver.terrain(cap);
            check(!rig.canRestore() && rig.obstacles().getFirst().terrain().equals(cap), "capsule terrain");
            removeCorner.run();
            removeCap.run();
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

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
