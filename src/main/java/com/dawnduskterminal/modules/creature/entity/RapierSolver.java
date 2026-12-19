package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.client.RapierNative;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton.Box;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton.Capsule;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton.JointKind;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

import java.nio.DoubleBuffer;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 服务端每个世界独占一个 Rapier f64 场景。外层负责每刻推进三个子步。 */
public final class RapierSolver implements RagdollSolver {
    // 关节第 19 项的低两位保留原类型。服务端的附加标记不影响客户端同类关节。
    private static final int RIBBON_BALL = 8;
    private static final int RIBBON_UNIVERSAL = 8 | 2;
    private static final int LARGE_RING = 16;
    private static final int RANGER_HINGE = 32 | 1;
    private static final int ELITE_HINGE = 64 | 1;

    private final Thread owner = Thread.currentThread();
    private final Map<Long, Body> rigs = new HashMap<>();
    private final Map<Long, AABB> blocks = new HashMap<>();
    private long scene;

    public RapierSolver(Path cache) {
        RapierNative.load(cache);
        scene = RapierNative.open();
    }

    @Override
    public void step() {
        RapierNative.advance(scene);
        for (Body body : rigs.values()) body.read();
    }

    @Override
    public Rig create(RagdollSkeleton skeleton, Vec3 center, Quaternionf facing, Vec3 velocity, Vec3 spin) {
        var parts = DoubleBuffer.allocate(18 * skeleton.size());
        var pivot = new Vector3d();
        double mass = 0;
        for (int i = 0; i < skeleton.size(); i++) {
            var bone = skeleton.bone(i);
            double m = bone.shape().mass();
            pivot.add(m * bone.x(), m * bone.y(), m * bone.z());
            mass += m;
        }
        var orientation = new Quaterniond(facing).normalize();
        pivot.div(mass).rotate(orientation);
        for (int i = 0; i < skeleton.size(); i++) {
            var bone = skeleton.bone(i);
            var offset = new Vector3d(bone.x(), bone.y(), bone.z()).rotate(orientation);
            Vec3 p = center.add(offset.x, offset.y, offset.z);
            offset.sub(pivot);
            Vec3 v = velocity.add(spin.cross(new Vec3(offset.x, offset.y, offset.z)));
            parts.put(p.x)
                    .put(p.y)
                    .put(p.z)
                    .put(facing.x)
                    .put(facing.y)
                    .put(facing.z)
                    .put(facing.w);
            parts.put(v.x).put(v.y).put(v.z).put(spin.x).put(spin.y).put(spin.z);
            switch (bone.shape()) {
                case Box b ->
                    parts.put(b.width() / 2)
                            .put(b.height() / 2)
                            .put(b.depth() / 2)
                            .put(b.mass())
                            .put(0);
                case Capsule c ->
                    parts.put(c.radius())
                            .put(c.length() / 2)
                            .put(c.roll())
                            .put(c.mass())
                            .put(1);
            }
        }
        var joints = DoubleBuffer.allocate(19 * skeleton.joints().size());
        for (var j : skeleton.joints()) {
            var a = skeleton.bone(j.parent());
            var b = skeleton.bone(j.child());
            joints.put(skeleton.index(j.parent())).put(skeleton.index(j.child()));
            joints.put(j.x() - a.x()).put(j.y() - a.y()).put(j.z() - a.z());
            joints.put(j.x() - b.x()).put(j.y() - b.y()).put(j.z() - b.z());
            var axes = j.axes();
            var x = new Vector3d(axes.firstX, axes.firstY, axes.firstZ);
            var y = new Vector3d(axes.secondX, axes.secondY, axes.secondZ);
            if (j.kind() == JointKind.RING) {
                x.set(b.x() - a.x(), b.y() - a.y(), 0).normalize();
                y.set(0, 0, 1);
            }
            var q = new Quaterniond().setFromNormalized(new Matrix3d(x, y, x.cross(y, new Vector3d())));
            joints.put(q.x).put(q.y).put(q.z).put(q.w);
            // 骨架表的铰链角为父段相对子段，Rapier 则取相反方向。万向节锁定第三轴。
            switch (j.kind()) {
                case HINGE ->
                    joints.put(-j.limit2())
                            .put(-j.limit1())
                            .put(frictionTorque(skeleton, j))
                            .put(0)
                            .put(0)
                            .put(0)
                            .put(hingeKind(skeleton));
                case UNIVERSAL ->
                    joints.put(-j.limit1())
                            .put(j.limit1())
                            .put(-j.limit2())
                            .put(j.limit2())
                            .put(frictionTorque(skeleton, j))
                            .put(0)
                            .put(skeleton == RagdollSkeleton.GHAST_FRUITY ? RIBBON_UNIVERSAL : 2);
                case BALL, RING ->
                    joints.put(-j.limit1())
                            .put(j.limit1())
                            .put(-j.limit2())
                            .put(j.limit2())
                            .put(-j.limit2())
                            .put(j.limit2())
                            .put(ballKind(skeleton));
            }
        }
        long id = RapierNative.create(
                scene,
                parts.array(),
                joints.array(),
                skeleton.floating() ? RagdollSkeleton.FLOATING_GRAVITY_SCALE : 1,
                skeleton.floating() ? RagdollSkeleton.FLOATING_LINEAR_DRAG : 0,
                skeleton.floating() ? RagdollSkeleton.FLOATING_ANGULAR_DRAG : 1.5,
                skeleton.selfCollision());
        try {
            var body = new Body(id, skeleton);
            rigs.put(id, body);
            return body;
        } catch (RuntimeException | Error failure) {
            RapierNative.remove(scene, id);
            throw failure;
        }
    }

    private static int hingeKind(RagdollSkeleton skeleton) {
        if (skeleton == RagdollSkeleton.FOREST_RANGER) return RANGER_HINGE;
        if (skeleton == RagdollSkeleton.GHAST_ELITE) return ELITE_HINGE;
        return 1;
    }

    private static int ballKind(RagdollSkeleton skeleton) {
        if (skeleton == RagdollSkeleton.GHAYELLIUPITER) return RapierNative.MOTHER_BALL;
        if (skeleton == RagdollSkeleton.GHASBIGAIL) return RIBBON_BALL;
        return skeleton.id().equals(RagdollSkeleton.STRING_LARGE.id()) ? LARGE_RING : 0;
    }

    // 铰链和万向节均以限位后的首个空槽传递每轴摩擦力矩上限（牛·米）。零表示无摩擦。
    private static double frictionTorque(RagdollSkeleton skeleton, RagdollSkeleton.Joint joint) {
        boolean hinge = joint.kind() == JointKind.HINGE;
        if (skeleton == RagdollSkeleton.TOWER_GHAST) return hinge ? .16 : .1;
        // 游侠前臂和小腿水平时的重力矩约为 0.66 和 1.73 牛·米。肘膝须能在自重下屈曲。
        if (skeleton == RagdollSkeleton.FOREST_RANGER) return hinge ? .25 : 1;
        if (skeleton != RagdollSkeleton.GHAST_ELITE) return 0;
        // 与 Jolt 和 Frostfleee 一致，水平触手和下垂腿各有三段，力臂从根部向末端递减。
        int link = (skeleton.index(joint.child()) - 1) % 3;
        return joint.axes() == RagdollSkeleton.JointAxes.Z_THEN_Y
                ? (link == 0 ? 300 : link == 1 ? 120 : 25)
                : (link == 0 ? 10 : link == 1 ? 5 : 1);
    }

    private static double[] box(AABB b) {
        return new double[] {b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ};
    }

    @Override
    public Runnable terrain(AABB box) {
        long key = RapierNative.install(scene, box(box));
        blocks.put(key, box);
        wakeNear(box);
        return () -> {
            if (!blocks.containsKey(key)) return;
            RapierNative.uninstall(scene, key);
            blocks.remove(key);
            wakeNear(box);
        };
    }

    private void wakeNear(AABB changed) {
        AABB area = changed.inflate(0.02);
        for (var body : rigs.values()) if (body.sleeping() && body.bounds().intersects(area)) body.wake();
    }

    private static Vec3 vector(double[] data, int at) {
        return new Vec3(data[at], data[at + 1], data[at + 2]);
    }

    @Override
    public List<Contact> contacts(AABB box) {
        double[] data = RapierNative.contacts(scene, box(box));
        var result = new ArrayList<Contact>();
        for (int i = 0; i < data.length; i += 11) {
            var body = Objects.requireNonNull(rigs.get((long) data[i]));
            result.add(new Contact(
                    body, (int) data[i + 1], vector(data, i + 2), vector(data, i + 5), vector(data, i + 8)));
        }
        return result;
    }

    @Override
    public void close() {
        if (scene == 0) return;
        RapierNative.close(scene);
        scene = 0;
        rigs.clear();
        blocks.clear();
    }

    private final class Body implements Rig {
        private final long id;
        private final RagdollSkeleton skeleton;
        // 每段依次为质心、旋转、线速度、角速度和碰撞体的世界边界。
        private final double[] state;
        private boolean sleeping;

        Body(long id, RagdollSkeleton skeleton) {
            this.id = id;
            this.skeleton = skeleton;
            state = new double[19 * skeleton.size()];
            read();
        }

        void read() {
            sleeping = RapierNative.read(scene, id, state) != 0;
        }

        private void check() {
            if (owner != Thread.currentThread() || !rigs.containsKey(id))
                throw new IllegalStateException("invalid Rapier rig");
        }

        @Override
        public Vec3 position(int index) {
            check();
            return vector(state, 19 * index);
        }

        @Override
        public Quaternionf rotation(int index) {
            check();
            int i = 19 * index + 3;
            return new Quaternionf((float) state[i], (float) state[i + 1], (float) state[i + 2], (float) state[i + 3]);
        }

        @Override
        public boolean sleeping() {
            check();
            return sleeping;
        }

        @Override
        public void place(int index, Vec3 p, Quaternionf q) {
            RapierNative.place(scene, id, index, new double[] {p.x, p.y, p.z, q.x, q.y, q.z, q.w});
            read();
        }

        @Override
        public void addVelocity(int index, Vec3 linear, Vec3 angular) {
            check();
            Vec3 v = vector(state, 19 * index + 7).add(linear);
            Vec3 w = vector(state, 19 * index + 10).add(angular);
            RapierNative.velocity(scene, id, index, new double[] {v.x, v.y, v.z, w.x, w.y, w.z});
            read();
        }

        @Override
        public void pull(int index, Vec3 desired, double maxDelta) {
            Vec3 p = position(index);
            Vec3 delta = desired.subtract(vector(state, 19 * index + 7));
            if (!Double.isFinite(maxDelta) || maxDelta < 0) throw new IllegalArgumentException("invalid drag");
            if (delta.length() > maxDelta) delta = delta.scale(maxDelta / delta.length());
            impulse(index, p, delta.scale(skeleton.bone(index).shape().mass()), false);
        }

        @Override
        public void push(Contact contact, double speed, double share) {
            double delta = speed - contact.velocity().dot(contact.normal());
            if (delta <= 0) return;
            double mass = skeleton.bone(contact.part()).shape().mass();
            impulse(contact.part(), contact.point(), contact.normal().scale(delta * mass * share), false);
        }

        @Override
        public void load(Contact contact, double weight) {
            if (!sleeping()) impulse(contact.part(), contact.point(), new Vec3(0, -weight / 60, 0), true);
        }

        private void impulse(int index, Vec3 p, Vec3 v, boolean load) {
            if (v.lengthSqr() < 1e-16) return;
            if (sleeping()) wake();
            RapierNative.impulse(scene, id, index, new double[] {v.x, v.y, v.z, p.x, p.y, p.z}, load);
            read();
        }

        @Override
        public void wake() {
            // 移除遗体后的首刻仍会释放上一刻的承重接触。
            if (!rigs.containsKey(id)) return;
            RapierNative.wake(scene, id);
            sleeping = false;
        }

        private double depth(boolean placement, boolean corpses) {
            double[] hits = RapierNative.obstacles(scene, id, placement, corpses);
            double max = 0;
            for (int i = 0; i < hits.length; i += 5) {
                if (placement || (hits[i] > 0) == corpses) max = Math.max(max, hits[i + 1]);
            }
            return max;
        }

        @Override
        public boolean clearPlacement() {
            return depth(true, false) <= 0.003;
        }

        @Override
        public boolean canRestore() {
            return depth(true, false) < 0.02;
        }

        @Override
        public double overlap(boolean corpses) {
            return depth(false, corpses);
        }

        @Override
        public List<Obstacle> obstacles() {
            double[] hits = RapierNative.obstacles(scene, id, false, false);
            var result = new ArrayList<Obstacle>();
            for (int i = 0; i < hits.length; i += 5) {
                long key = (long) hits[i];
                result.add(new Obstacle(
                        key > 0 ? Objects.requireNonNull(rigs.get(key)) : null,
                        key < 0 ? Objects.requireNonNull(blocks.get(-key)) : null,
                        vector(hits, i + 2),
                        hits[i + 1]));
            }
            return result;
        }

        @Override
        public AABB bounds() {
            check();
            AABB result = null;
            for (int i = 13; i < state.length; i += 19) {
                var part = new AABB(vector(state, i), vector(state, i + 3));
                result = result == null ? part : result.minmax(part);
            }
            return result;
        }

        @Override
        public void close() {
            if (!rigs.containsKey(id)) return;
            AABB old = bounds();
            RapierNative.remove(scene, id);
            rigs.remove(id);
            wakeNear(old);
        }
    }
}
