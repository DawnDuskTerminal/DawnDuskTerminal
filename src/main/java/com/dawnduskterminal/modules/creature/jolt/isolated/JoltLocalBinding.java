package com.dawnduskterminal.modules.creature.jolt.isolated;

import com.dawnduskterminal.modules.creature.jolt.JoltLocalWorld;
import com.github.stephengold.joltjni.Body;
import com.github.stephengold.joltjni.BodyCreationSettings;
import com.github.stephengold.joltjni.BoxShape;
import com.github.stephengold.joltjni.CollisionGroup;
import com.github.stephengold.joltjni.GroupFilterTable;
import com.github.stephengold.joltjni.MassProperties;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.SixDofConstraintSettings;
import com.github.stephengold.joltjni.TwoBodyConstraint;
import com.github.stephengold.joltjni.enumerate.EAxis;
import com.github.stephengold.joltjni.enumerate.EConstraintSpace;
import com.github.stephengold.joltjni.enumerate.EMotionQuality;
import com.github.stephengold.joltjni.enumerate.EMotionType;
import com.github.stephengold.joltjni.enumerate.EOverrideMassProperties;
import com.github.stephengold.joltjni.enumerate.ESwingType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class JoltLocalBinding implements JoltLocalWorld {
    private final JoltWorld world;
    private final Set<LocalBody> poses = new LinkedHashSet<>();
    private int nextGroup;

    JoltLocalBinding(Runnable release) {
        world = new JoltWorld(release);
    }

    @Override
    public BodyPose create(
            List<Part> parts, List<Joint> joints, double gravity, double linearDrag, double angularDrag) {
        var pose = new LocalBody();
        poses.add(pose);
        try (var filter = new GroupFilterTable(parts.size())) {
            for (var j : joints) filter.disableCollision(Math.min(j.a(), j.b()), Math.max(j.a(), j.b()));
            int group = ++nextGroup;
            for (var part : parts) {
                var h = part.half();
                var q = part.rotation();
                var v = part.velocity();
                var w = part.spin();
                try (var shape = new BoxShape((float) h.x, (float) h.y, (float) h.z, 2 * JoltWorld.SLOP);
                        var collision = new CollisionGroup(filter, group, pose.bodies.size());
                        var mass = new MassProperties();
                        var settings = new BodyCreationSettings(
                                shape,
                                world.localPosition(part.position()),
                                new Quat(q.x, q.y, q.z, q.w),
                                EMotionType.Dynamic,
                                JoltWorld.DYNAMIC)) {
                    settings.setCollisionGroup(collision);
                    settings.setOverrideMassProperties(EOverrideMassProperties.CalculateInertia);
                    settings.setMassPropertiesOverride(mass.setMass((float) part.mass()));
                    settings.setMotionQuality(EMotionQuality.LinearCast);
                    settings.setNumVelocityStepsOverride(32);
                    settings.setNumPositionStepsOverride(16);
                    settings.setGravityFactor((float) gravity);
                    settings.setLinearDamping((float) linearDrag);
                    settings.setAngularDamping((float) angularDrag);
                    settings.setFriction(.8f);
                    settings.setLinearVelocity((float) v.x, (float) v.y, (float) v.z);
                    settings.setAngularVelocity((float) w.x, (float) w.y, (float) w.z);
                    pose.bodies.add(world.add(settings, null));
                }
            }
            for (var joint : joints) pose.join(joint);
            return pose;
        } catch (RuntimeException | Error failure) {
            pose.close();
            throw failure;
        }
    }

    @Override
    public Runnable terrain(AABB box) {
        return world.terrain(box);
    }

    @Override
    public void substep() {
        world.step();
    }

    @Override
    public void close() {
        try {
            for (var pose : List.copyOf(poses)) pose.close();
        } finally {
            world.close();
        }
    }

    private final class LocalBody implements BodyPose {
        private final List<Body> bodies = new ArrayList<>();
        private final List<TwoBodyConstraint> constraints = new ArrayList<>();

        void join(Joint joint) {
            var a = joint.anchorA();
            var b = joint.anchorB();
            var x = joint.axis();
            var y = joint.reference();
            try (var settings = new SixDofConstraintSettings()) {
                settings.setSpace(EConstraintSpace.LocalToBodyCom);
                settings.setPosition1(a.x, a.y, a.z);
                settings.setPosition2(b.x, b.y, b.z);
                settings.setAxisX1((float) x.x, (float) x.y, (float) x.z);
                settings.setAxisX2((float) x.x, (float) x.y, (float) x.z);
                settings.setAxisY1((float) y.x, (float) y.y, (float) y.z);
                settings.setAxisY2((float) y.x, (float) y.y, (float) y.z);
                settings.setSwingType(ESwingType.Pyramid);
                // 铰链的两个摆动区间均为零，锁定这两轴。环的末段与首段也使用各自的局部锚点。
                for (int i = 0; i < 6; i++) settings.makeFixedAxis(i);
                limit(settings, EAxis.RotationX, joint.lo(), joint.hi(), joint.damping());
                limit(settings, EAxis.RotationY, joint.swing1Lo(), joint.swing1Hi(), joint.damping());
                limit(settings, EAxis.RotationZ, joint.swing2Lo(), joint.swing2Hi(), joint.damping());
                var constraint = settings.create(bodies.get(joint.a()), bodies.get(joint.b()));
                try {
                    world.system.addConstraint(constraint);
                } catch (RuntimeException | Error failure) {
                    constraint.close();
                    throw failure;
                }
                constraints.add(constraint);
            }
        }

        private static void limit(SixDofConstraintSettings settings, EAxis axis, double lo, double hi, double damping) {
            if (lo == hi) return;
            settings.setLimitedAxis(axis, (float) lo, (float) hi);
            settings.setMaxFriction(axis, (float) damping);
        }

        @Override
        public Vec3 position(int index) {
            return world.worldPosition(bodies.get(index).getPosition());
        }

        @Override
        public Quaternionf rotation(int index) {
            Quat q = bodies.get(index).getRotation();
            return new Quaternionf(q.getX(), q.getY(), q.getZ(), q.getW());
        }

        @Override
        public boolean sleeping() {
            for (var body : bodies) if (body.isActive()) return false;
            return true;
        }

        @Override
        public void wake() {
            for (var body : bodies) world.bodies.activateBody(body.getId());
        }

        @Override
        public void close() {
            if (!poses.remove(this)) return;
            for (var constraint : constraints) {
                world.system.removeConstraint(constraint);
                constraint.close();
            }
            for (var body : bodies) world.remove(body);
            bodies.clear();
            constraints.clear();
        }
    }
}
