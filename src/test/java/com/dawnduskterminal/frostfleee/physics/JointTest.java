package com.dawnduskterminal.frostfleee.physics;

import java.util.Arrays;

/** 仅使用物理内核，以归档采用的相对四元数独立校验角度。 */
public final class JointTest {
    private static final V3 X = new V3().set(1, 0, 0);
    private static final V3 Y = new V3().set(0, 1, 0);
    private static final V3 Z = new V3().set(0, 0, 1);

    public static void main(String[] args) {
        universal(X, Y);
        universal(X, Z);
        universal(Y, Z);
        universal(Z, Y);
        zeroLimits();
        hingeFriction();
        swingFriction();
        rotatedBindFrame();
        pyramid();
        ring(8, 1);
        ring(12, 2.5);
        legacy();
        System.out.println("JointTest passed");
    }

    private static void universal(V3 first, V3 second) {
        for (int sign : new int[] {-1, 1}) {
            var a = new Body().fixed();
            var b = new Body();
            var joint =
                    Joint.universal(a, b, 0, 0, 0, first.x, first.y, first.z, second.x, second.y, second.z, 0.85, 0.45);
            var world = world(new Body[] {a, b}, new Joint[] {joint});
            pose(b, second, first, sign * 0.44, -sign * 0.84, 0);
            world.step();
            checkAngles(joint, second, first, sign * 0.44, -sign * 0.84, 0, 1e-10);

            pose(b, second, first, sign * 0.9, -sign * 1.1, sign * 0.25);
            step(world, 8);
            var angles = angles(joint, second, first);
            check(
                    Math.abs(angles.twist) <= 0.457 && Math.abs(angles.y) <= 0.857 && Math.abs(angles.z) <= 0.018,
                    "universal limits: " + angles);
            check(sign * angles.twist > 0 && sign * angles.y < 0, "reversed universal stops: " + sign + " " + angles);
        }

        var a = new Body().fixed();
        var b = new Body();
        var joint = Joint.universal(a, b, 0, 0, 0, first.x, first.y, first.z, second.x, second.y, second.z, 1.4, 1.4);
        var world = world(new Body[] {a, b}, new Joint[] {joint});
        var locked = cross(second, first);
        b.spin(12 * locked.x, 12 * locked.y, 12 * locked.z);
        world.step();
        checkAngles(joint, second, first, 0, 0, 0, 0.018);
        pose(b, second, first, 1.3, 1.3, 0);
        b.spin(0, 0, 0);
        step(world, 10);
        checkAngles(joint, second, first, 1.3, 1.3, 0, 1e-8);
        pose(b, second, first, -1.65, 1.3, 0);
        step(world, 30);
        checkAngles(joint, second, first, -1.4, 1.3, 0, 0.007);
    }

    private static void hingeFriction() {
        var a = new Body().fixed();
        var b = new Body().box(.5, .5, .5, 1);
        var hinge = Joint.hinge(a, b, 0, 0, 0, 1, 0, 0);
        hinge.hingeFriction = 1;
        var world = world(new Body[] {a, b}, new Joint[] {hinge});
        b.spin(.03, 0, 0);
        world.step();
        check(Math.abs(b.wx) < 1e-9, "small hinge torque must be resisted");
        b.spin(-2, 0, 0);
        world.step();
        check(
                Math.abs(b.wx + 2 - b.invIx * hinge.hingeFriction * PhysicsWorld.STEP) < 1e-9,
                "hinge friction must be bounded: " + b.wx);
    }

    private static void swingFriction() {
        for (boolean universal : new boolean[] {true, false}) {
            var a = new Body().box(.5, .5, .5, 1);
            var b = new Body().box(.5, .5, .5, 1);
            var joint = universal
                    ? Joint.universal(a, b, 0, 0, 0, 0, 0, 1, 1, 0, 0, 1.4, 1.4)
                    : Joint.pyramid(a, b, 0, 0, 0, 0, 1, 0, 0, 0, 1, .6, 1.3);
            joint.friction(1);
            var world = world(new Body[] {a, b}, new Joint[] {joint});
            b.spin(2, 0, 0);
            world.step();
            double delta = b.invIx * PhysicsWorld.STEP;
            check(Math.abs(a.wx - delta) < 1e-9 && Math.abs(b.wx - (2 - delta)) < 1e-9, "bounded " + joint.type);
            step(world, 15);
            check(Math.abs(a.wx - 1) < 1e-9 && Math.abs(b.wx - 1) < 1e-9, "shared spin " + joint.type);
        }
    }

    private static void zeroLimits() {
        for (int sign : new int[] {1, -1}) {
            var a = new Body().fixed();
            var b = new Body();
            var joint = Joint.universal(a, b, 0, 0, 0, 0, 1, 0, 1, 0, 0, 1.4, 0);
            var world = world(new Body[] {a, b}, new Joint[] {joint});
            world.substeps = 1;
            for (int direction : new int[] {sign, -sign, 0}) {
                b.spin(12 * direction, 0, 0);
                world.step();
                checkAngles(joint, X, Y, 0, 0, 0, .018);
                check(Math.abs(b.wx) < 1e-9, "residual locked twist " + b.wx);
            }
        }
    }

    private static void rotatedBindFrame() {
        // 绑定时绕 Z 轴转过九十度，恢复时不再旋转。世界轴 Y、-X 应还原为局部轴 X、Y。
        var parent = new Body().position(3, 3, 5).rotation(0, 0, 1, 1);
        var child = new Body().position(3, 5, 5).rotation(0, 0, 1, 1);
        var bind = Joint.universal(parent, child, 3, 4, 5, 0, 1, 0, -1, 0, 0, 0.85, 0.45);
        var a = new Body().fixed().position(-1, 0, 0);
        var b = new Body().position(1, 0, 0);
        var joint = Joint.restore(bind.type, a, b, bind.localFrame())
                .swing(-0.85, 0.85, 0, 0)
                .twist(-0.45, 0.45);
        pose(b, Y, X, 0, 1.1, 0);
        check(joint.separation() < 1e-12, "rotated anchor");
        step(world(new Body[] {a, b}, new Joint[] {joint}), 30);
        checkAngles(joint, Y, X, 0, 0.85, 0, 0.007);
    }

    private static void pyramid() {
        var a = new Body().fixed();
        var b = new Body();
        var joint = Joint.pyramid(a, b, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0.4, 0.62);
        var world = world(new Body[] {a, b}, new Joint[] {joint});
        // 两项摆动同时接近各自的上限，此姿态位于圆锥以外，但仍在金字塔内。
        pose(b, X, Y, -0.39, 0.6, -0.6);
        step(world, 5);
        checkAngles(joint, X, Y, -0.39, 0.6, -0.6, 1e-10);
        pose(b, X, Y, 0.8, -0.95, 1.1);
        step(world, 12);
        var corner = angles(joint, X, Y);
        check(
                corner.twist > 0
                        && corner.twist <= 0.407
                        && corner.y < 0
                        && corner.y >= -0.627
                        && corner.z > 0
                        && corner.z <= 0.627,
                "pyramid limits: " + corner);

        // 两轴反向时扭转不可分解，不得热启动上一步的冲量。
        joint.axis1.acc = joint.limit2.acc = 1;
        b.rotation(0, 1, 0, 0).spin(0, 0, 0);
        b.island.wake();
        world.substeps = 1;
        world.step();
        check(
                !joint.axis1.active && !joint.limit2.active && joint.axis1.acc == 0 && joint.limit2.acc == 0,
                "stale angular impulse");
        step(world, 60);
        checkAngles(joint, X, Y, 0, 0.62, 0, 0.007);
    }

    private static void ring(int count, double radius) {
        var bodies = new Body[count];
        var joints = new Joint[count];
        double step = 2 * Math.PI / count;
        double apothem = radius * Math.cos(step / 2);
        for (int i = 0; i < count; i++) {
            double angle = (i + 0.5) * step;
            bodies[i] = new Body()
                    .box(0.3, 0.12, 0.12, 1)
                    .position(apothem * Math.sin(angle), apothem * Math.cos(angle), 0);
            // 无地面接触时由阻尼耗散整环的平动与转动，最后半秒逐帧检查归档容差。
            bodies[i].linearDrag = bodies[i].angularDrag = 2;
        }
        for (int i = 0; i < count; i++) {
            int next = (i + 1) % count;
            double x = radius * Math.sin(next * step), y = radius * Math.cos(next * step);
            joints[i] = Joint.ring(bodies[i], bodies[next], x, y, 0, 0, 0, 1, 0.4, 0.62)
                    .damping(5);
            check(joints[i].separation() < 1e-12, "initial gap");
            check(
                    Math.abs(joints[i].tax - Math.cos(next * step)) < 1e-12
                            && Math.abs(joints[i].tay + Math.sin(next * step)) < 1e-12,
                    "incorrect ring tangent");
        }
        var world = world(bodies, joints);
        bodies[0].velocity(1, -2, 3).spin(12, -8, 4);
        double maxGap = 0, peak = 0, finalError = 0;
        for (int frame = 0; frame < 180; frame++) {
            world.step();
            check(!bodies[0].island.failed, "unstable ring");
            for (Joint j : joints) {
                maxGap = Math.max(maxGap, j.separation());
                var angles = angles(j, new V3().set(j.tax, j.tay, j.taz), Z);
                double error =
                        Math.max(Math.abs(angles.twist) - 0.4, Math.max(Math.abs(angles.y), Math.abs(angles.z)) - 0.62);
                peak = Math.max(peak, error);
                if (frame >= 150) finalError = Math.max(finalError, error);
            }
        }
        check(maxGap < 0.1, "ring separation: " + maxGap);
        System.out.println("ring " + count + ": max gap = " + maxGap + ", peak = " + peak + ", final = " + finalError);
        check(finalError <= 1e-5, "ring archive limits");
    }

    private static void legacy() {
        var a = new Body().fixed();
        var b = new Body();
        var ball = Joint.ball(a, b, 0, 0, 0, 1, 0, 0, 0, 1, 0).swing(-0.62, 0.62, -0.62, 0.62);
        pose(b, X, Y, 0, 0.6, -0.6);
        step(world(new Body[] {a, b}, new Joint[] {ball}), 45);
        check(Math.abs(ball.swingAngle() - 0.62) < 1e-5, "legacy ellipse");
        var c = new Body().fixed();
        var d = new Body();
        var hinge = Joint.hinge(c, d, 0, 0, 0, 0, 0, 1).limits(-0.08, 1.7);
        var frame = hinge.localFrame();
        check(
                frame.length == 18
                        && Arrays.equals(
                                frame, Joint.restore(hinge.type, c, d, frame).localFrame()),
                "frame");
        pose(d, Z, Y, -0.5, 0, 0);
        step(world(new Body[] {c, d}, new Joint[] {hinge}), 45);
        check(Math.abs(hinge.hingeAngle() + 0.08) < 1e-5, "legacy hinge");
    }

    private static PhysicsWorld world(Body[] bodies, Joint[] joints) {
        var world = new PhysicsWorld();
        world.gravity = 0;
        world.sleepDelay = Double.POSITIVE_INFINITY;
        world.add(new Island(bodies, joints)).selfCollide = false;
        return world;
    }

    private static void step(PhysicsWorld world, int count) {
        for (int i = 0; i < count; i++) world.step();
    }

    private static V3 cross(V3 a, V3 b) {
        return new V3().set(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x);
    }

    private static void pose(Body b, V3 axis, V3 ref, double twist, double swingY, double swingZ) {
        V3 third = cross(axis, ref);
        double x = Math.tan(twist / 2), y = Math.tan(swingY / 2), z = Math.tan(swingZ / 2);
        double sy = y + x * z, sz = z - x * y;
        b.rotation(
                axis.x * x + ref.x * sy + third.x * sz,
                axis.y * x + ref.y * sy + third.y * sz,
                axis.z * x + ref.z * sy + third.z * sz,
                1);
    }

    private record Angles(double twist, double y, double z) {}

    private static Angles angles(Joint joint, V3 axis, V3 ref) {
        Body a = joint.a, b = joint.b;
        V3 third = cross(axis, ref);
        double rx = a.qw * b.qx - a.qx * b.qw - a.qy * b.qz + a.qz * b.qy;
        double ry = a.qw * b.qy - a.qy * b.qw - a.qz * b.qx + a.qx * b.qz;
        double rz = a.qw * b.qz - a.qz * b.qw - a.qx * b.qy + a.qy * b.qx;
        double w = a.qw * b.qw + a.qx * b.qx + a.qy * b.qy + a.qz * b.qz;
        double x = rx * axis.x + ry * axis.y + rz * axis.z;
        double y = rx * ref.x + ry * ref.y + rz * ref.z;
        double z = rx * third.x + ry * third.y + rz * third.z;
        double norm = w * w + x * x;
        return new Angles(
                2 * Math.atan2(w < 0 ? -x : x, Math.abs(w)),
                2 * Math.atan2(w * y - x * z, norm),
                2 * Math.atan2(w * z + x * y, norm));
    }

    private static void checkAngles(Joint joint, V3 axis, V3 ref, double twist, double y, double z, double tolerance) {
        var angles = angles(joint, axis, ref);
        check(
                !joint.b.island.failed
                        && Math.abs(angles.twist - twist) < tolerance
                        && Math.abs(angles.y - y) < tolerance
                        && Math.abs(angles.z - z) < tolerance,
                "unexpected angles: " + angles);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
