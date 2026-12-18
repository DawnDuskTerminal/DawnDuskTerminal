package com.dawnduskterminal.modules.creature.jolt.isolated;

import com.github.stephengold.joltjni.Body;
import com.github.stephengold.joltjni.BodyCreationSettings;
import com.github.stephengold.joltjni.BoxShape;
import com.github.stephengold.joltjni.BroadPhaseLayerInterfaceTable;
import com.github.stephengold.joltjni.JobSystemSingleThreaded;
import com.github.stephengold.joltjni.Jolt;
import com.github.stephengold.joltjni.ObjectLayerPairFilterTable;
import com.github.stephengold.joltjni.ObjectVsBroadPhaseLayerFilterTable;
import com.github.stephengold.joltjni.PhysicsSystem;
import com.github.stephengold.joltjni.PointConstraintSettings;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.TempAllocatorMalloc;
import com.github.stephengold.joltjni.enumerate.EActivation;
import com.github.stephengold.joltjni.enumerate.EMotionType;

/** 两个分段仅通过点约束传递初速度，落地前不相互接触。 */
public final class JoltScene implements Runnable {
    private static final double X = 29_999_000.173;

    /** 此检查在两次真实场景之间执行，此时上一个世界已归还最后一份租约。 */
    public static final class RegistrationFailure implements Runnable {
        @Override
        public void run() {
            var fault = new IllegalStateException("注册后中断");
            try {
                new JoltBinding().initialize(() -> {
                    Jolt.registerTypes();
                    throw fault;
                });
                throw new AssertionError("Jolt 未报告初始化失败。");
            } catch (IllegalStateException expected) {
                if (expected != fault || fault.getSuppressed().length != 0) {
                    throw expected;
                }
                System.out.println("PASS Jolt failure after native type registration");
            }
        }
    }

    @Override
    public void run() {
        if (Jolt.class.getClassLoader() != getClass().getClassLoader()) {
            throw new AssertionError("Jolt 绑定未隔离。");
        }
        try (var layers = new BroadPhaseLayerInterfaceTable(1, 1);
                var pairs = new ObjectLayerPairFilterTable(1);
                var jobs = new JobSystemSingleThreaded(Jolt.cMaxPhysicsJobs);
                var allocator = new TempAllocatorMalloc()) {
            layers.mapObjectToBroadPhaseLayer(0, 0);
            pairs.enableCollision(0, 0);
            try (var broad = new ObjectVsBroadPhaseLayerFilterTable(layers, 1, pairs, 1);
                    var world = new PhysicsSystem()) {
                world.init(16, 0, 32, 32, layers, broad, pairs);
                try {
                    simulate(world, jobs, allocator);
                } finally {
                    world.removeAllConstraints();
                    world.destroyAllBodies();
                }
                if (world.getNumBodies() != 0) {
                    throw new AssertionError("Jolt 刚体未释放。");
                }
            }
        }
    }

    private static void simulate(PhysicsSystem world, JobSystemSingleThreaded jobs, TempAllocatorMalloc allocator) {
        try (var floor = new BoxShape(8, 0.5f, 8);
                var segment = new BoxShape(0.2f);
                var ground = add(world, floor, -0.5, 0, EMotionType.Static);
                var first = add(world, segment, 2, -0.25, EMotionType.Dynamic);
                var second = add(world, segment, 2, 0.25, EMotionType.Dynamic);
                var settings = new PointConstraintSettings()) {
            if (first.getPosition().xx() != X || second.getPosition().zz() != -X + 0.25) {
                throw new AssertionError("远端分段的双精度位置读回不一致。");
            }
            settings.setPoint1(X, 2, -X);
            settings.setPoint2(X, 2, -X);
            try (var joint = settings.create(first, second)) {
                world.addConstraint(joint);
                first.setLinearVelocity(0, 0, -2);
                for (int i = 0; i < 120; i++) {
                    int error = world.update(1f / 60f, 1, allocator, jobs);
                    if (error != 0) {
                        throw new AssertionError("Jolt 步进失败：" + error);
                    }
                    if (i == 5
                            && !(second.getPosition().zz() < -X + 0.20
                                    && second.getPosition().yy() < 2)) {
                        throw new AssertionError("约束未传递运动，或分段未下落。");
                    }
                }
                double y1 = first.getPosition().yy();
                double y2 = second.getPosition().yy();
                if (!(Math.abs(y1 - 0.2) < 0.02 && Math.abs(y2 - 0.2) < 0.02)) {
                    throw new AssertionError("分段未受地面支撑：" + y1 + ", " + y2);
                }
                world.removeConstraint(joint);
                System.out.printf(
                        "PASS Jolt %s %s Dp x=%.3f y=(%.6f, %.6f)%n",
                        Jolt.versionString(), Jolt.buildType(), X, y1, y2);
            }
        }
    }

    private static Body add(PhysicsSystem world, BoxShape shape, double y, double z, EMotionType motion) {
        try (var settings = new BodyCreationSettings(shape, new RVec3(X, y, -X + z), new Quat(0, 0, 0, 1), motion, 0)) {
            var bodies = world.getBodyInterface();
            Body body = bodies.createBody(settings);
            bodies.addBody(body, motion == EMotionType.Dynamic ? EActivation.Activate : EActivation.DontActivate);
            return body;
        }
    }
}
