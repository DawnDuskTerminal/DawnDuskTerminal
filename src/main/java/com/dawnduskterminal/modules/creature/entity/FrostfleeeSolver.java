package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.frostfleee.physics.Body;
import com.dawnduskterminal.frostfleee.physics.BoxCollision;
import com.dawnduskterminal.frostfleee.physics.Island;
import com.dawnduskterminal.frostfleee.physics.Joint;
import com.dawnduskterminal.frostfleee.physics.PhysicsWorld;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 每个服务端世界独占一个 Java 场景。外层每刻调用三次 step，每次推进 1/60 秒。 */
public final class FrostfleeeSolver implements RagdollSolver {
    public static final double WAKE_MARGIN = .02;
    private final Thread owner = Thread.currentThread();
    private final PhysicsWorld world = new PhysicsWorld();
    private final Set<FrostRig> rigs = new LinkedHashSet<>();
    private final List<AABB> blocks = new ArrayList<>();
    private final BoxCollision query = new BoxCollision();
    private boolean closed;

    public FrostfleeeSolver() {
        world.substeps = 9;
        world.contactHertz = 135;
        world.colliders = (x, y, z, a, b, c, out) -> {
            for (AABB box : blocks) {
                if (box.intersects(x, y, z, a, b, c))
                    out.add(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, .8, 0);
            }
        };
    }

    private void check() {
        if (closed || Thread.currentThread() != owner) throw new IllegalStateException("invalid Frostfleee scene");
    }

    @Override
    public Rig create(RagdollSkeleton skeleton, Vec3 center, Quaternionf facing, Vec3 velocity, Vec3 spin) {
        check();
        Body[] bodies = new Body[skeleton.size()];
        Vector3d pivot = new Vector3d();
        double mass = 0;
        for (int i = 0; i < bodies.length; i++) {
            var bone = skeleton.bone(i);
            Body body = switch (bone.shape()) {
                case RagdollSkeleton.Box b -> new Body().box(b.width() / 2, b.height() / 2, b.depth() / 2, b.mass());
                case RagdollSkeleton.Capsule c -> new Body().capsule(c.radius(), c.length(), c.roll(), c.mass());
            };
            bodies[i] = body.position(bone.x(), bone.y(), bone.z());
            pivot.add(body.mass * body.x, body.mass * body.y, body.mass * body.z);
            mass += body.mass;
            body.gravityScale = skeleton.floating() ? RagdollSkeleton.FLOATING_GRAVITY_SCALE : 1;
            body.linearDrag = skeleton.floating() ? RagdollSkeleton.FLOATING_LINEAR_DRAG : 0;
            body.angularDrag = skeleton.floating() ? RagdollSkeleton.FLOATING_ANGULAR_DRAG : 1.5;
        }
        // 先在绑定空间建立所有关节，再整体转向。恢复弯曲姿态时不改变零角与限位。
        Joint[] joints = new Joint[skeleton.joints().size()];
        for (int i = 0; i < joints.length; i++) {
            var j = skeleton.joints().get(i);
            Body a = bodies[skeleton.index(j.parent())], b = bodies[skeleton.index(j.child())];
            var axes = j.axes();
            joints[i] = switch (j.kind()) {
                case HINGE ->
                    Joint.hinge(a, b, j.x(), j.y(), j.z(), axes.firstX, axes.firstY, axes.firstZ)
                            .limits(-j.limit2(), -j.limit1());
                case UNIVERSAL ->
                    Joint.universal(
                            a,
                            b,
                            j.x(),
                            j.y(),
                            j.z(),
                            axes.firstX,
                            axes.firstY,
                            axes.firstZ,
                            axes.secondX,
                            axes.secondY,
                            axes.secondZ,
                            j.limit1(),
                            j.limit2());
                case BALL -> Joint.pyramid(a, b, j.x(), j.y(), j.z(), 0, 1, 0, 0, 0, 1, j.limit1(), j.limit2());
                case RING -> Joint.ring(a, b, j.x(), j.y(), j.z(), 0, 0, 1, j.limit1(), j.limit2());
            };
            joints[i].damping(4);
            double torque = jointFriction(skeleton, j, b);
            if (torque > 0) joints[i].friction(torque);
        }
        var q = new Quaterniond(facing).normalize();
        pivot.div(mass).rotate(q);
        for (Body b : bodies) {
            var p = new Vector3d(b.x, b.y, b.z).rotate(q);
            b.position(center.x + p.x, center.y + p.y, center.z + p.z).rotation(q.x, q.y, q.z, q.w);
            p.sub(pivot);
            Vec3 v = velocity.add(spin.cross(new Vec3(p.x, p.y, p.z)));
            b.velocity(v.x, v.y, v.z).spin(spin.x, spin.y, spin.z);
        }
        var island = new Island(bodies, joints);
        island.selfCollide = skeleton.selfCollision();
        // 模型本来就画在一起的部件（母体的四腿根部插在主躯干内）记下初始重叠深度，不因此被拆开。
        island.ignoreOverlaps(skeleton::embedded);
        var rig = new FrostRig(world.add(island));
        rigs.add(rig);
        return rig;
    }

    /** 各自由轴的干摩擦力矩上限，单位为千克·格²/秒²。冲击超过上限时，关节仍可在原限位内转动。 */
    private double jointFriction(RagdollSkeleton skeleton, RagdollSkeleton.Joint joint, Body child) {
        if (skeleton == RagdollSkeleton.FOREST_RANGER || skeleton == RagdollSkeleton.LIVING_ARMOR) {
            // 人形悬肢在低速下仅靠黏性阻尼难以停摆。干摩擦上限取子段最大重力矩的四分之一，保留受力屈伸。
            double x = child.x - joint.x(), y = child.y - joint.y(), z = child.z - joint.z();
            return 0.25 * child.mass * Math.abs(world.gravity) * Math.sqrt(x * x + y * y + z * z);
        }
        if (skeleton == RagdollSkeleton.GHAST_ELITE) {
            // 水平触手与下垂长腿的力臂均逐节缩短。长腿须耗散自转甩起后回摆的能量。
            int link = (skeleton.index(joint.child()) - 1) % 3;
            return joint.axes() == RagdollSkeleton.JointAxes.Z_THEN_Y
                    ? (link == 0 ? 300 : link == 1 ? 120 : 25)
                    : (link == 0 ? 20 : link == 1 ? 10 : 2);
        }
        if (skeleton == RagdollSkeleton.GHAYELLIUPITER) {
            // 中柱与中央长腿经六个关节传递头部载荷。侧腿分担支撑，悬臂只需耗散自身摆动。
            if (joint.x() == 0 && joint.z() == 0) return 384;
            return joint.child().name().startsWith("arm_") ? 80 : 192;
        }
        if (skeleton == RagdollSkeleton.GHAST_FRUITY || skeleton == RagdollSkeleton.GHASBIGAIL) {
            // 前后两条中央飘带比四角低。先让它们弯曲，避免整具遗体仅由同一直线上的两点支撑。
            return joint.x() == 0 ? .1 : 5;
        }
        return skeleton == RagdollSkeleton.TOWER_GHAST ? .1 : 0;
    }

    @Override
    public void step() {
        check();
        world.step();
        for (var rig : rigs) {
            if (rig.island.failed) throw new IllegalStateException("Frostfleee island failed");
            rig.bounds = null;
        }
    }

    @Override
    public Runnable terrain(AABB box) {
        check();
        blocks.add(box);
        world.worldStamp++;
        wakeNear(box);
        return new Runnable() {
            private boolean removed;

            @Override
            public void run() {
                if (removed || closed) return;
                check();
                removed = true;
                blocks.remove(box);
                world.worldStamp++;
                wakeNear(box);
            }
        };
    }

    public static AABB islandBounds(Island island) {
        AABB bounds = null;
        for (Body b : island.bodies) {
            double x = b.extent(1, 0, 0), y = b.extent(0, 1, 0), z = b.extent(0, 0, 1);
            AABB part = new AABB(b.x - x, b.y - y, b.z - z, b.x + x, b.y + y, b.z + z);
            bounds = bounds == null ? part : bounds.minmax(part);
        }
        return bounds;
    }

    private void wakeNear(AABB box) {
        var area = box.inflate(WAKE_MARGIN);
        for (var rig : rigs) if (rig.sleeping() && rig.bounds().intersects(area)) rig.wake();
    }

    private void setBox(AABB box) {
        query.setB(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
    }

    private Vec3 normal() {
        return new Vec3(query.normalX(), query.normalY(), query.normalZ());
    }

    @Override
    public List<Contact> contacts(AABB box) {
        check();
        var result = new ArrayList<Contact>();
        setBox(box);
        for (var rig : rigs) {
            if (!rig.bounds().intersects(box)) continue;
            for (int i = 0; i < rig.island.bodies.length; i++) {
                Body b = rig.island.bodies[i];
                query.setA(b);
                if (!query.collide(0)) continue;
                // 同一分段的接触面只施力一次，以接触点的平均位置计算力矩及接触速度。
                double x = 0, y = 0, z = 0;
                for (int k = 0; k < query.count(); k++) {
                    x += query.pointAX(k);
                    y += query.pointAY(k);
                    z += query.pointAZ(k);
                }
                Vec3 point = new Vec3(x, y, z).scale(1.0 / query.count());
                Vec3 spin = new Vec3(b.wx, b.wy, b.wz);
                Vec3 speed = new Vec3(b.vx, b.vy, b.vz).add(spin.cross(point.subtract(b.x, b.y, b.z)));
                result.add(new Contact(rig, i, point, normal(), speed));
            }
        }
        return result;
    }

    @Override
    public void close() {
        if (closed) return;
        check();
        world.clear();
        rigs.clear();
        blocks.clear();
        closed = true;
    }

    private final class FrostRig implements Rig {
        private final Island island;
        private AABB bounds;

        FrostRig(Island island) {
            this.island = island;
        }

        private void requireLive() {
            check();
            if (!rigs.contains(this)) throw new IllegalStateException("removed Frostfleee rig");
        }

        @Override
        public Vec3 position(int index) {
            requireLive();
            Body b = island.bodies[index];
            return new Vec3(b.x, b.y, b.z);
        }

        @Override
        public Quaternionf rotation(int index) {
            requireLive();
            Body b = island.bodies[index];
            return new Quaternionf((float) b.qx, (float) b.qy, (float) b.qz, (float) b.qw);
        }

        @Override
        public void place(int index, Vec3 p, Quaternionf q) {
            requireLive();
            island.bodies[index].position(p.x, p.y, p.z).rotation(q.x, q.y, q.z, q.w);
            bounds = null;
            island.wake();
        }

        @Override
        public Object snapshot() {
            requireLive();
            return island.state();
        }

        @Override
        public void restore(Object state) {
            requireLive();
            if (!(state instanceof Island.State saved)) throw new IllegalArgumentException("invalid Frostfleee state");
            island.restore(saved);
            island.clearTerrainContacts();
            bounds = null;
        }

        @Override
        public boolean sleeping() {
            requireLive();
            return island.asleep;
        }

        @Override
        public void wake() {
            if (!rigs.contains(this)) return;
            check();
            island.wake();
        }

        @Override
        public Vec3 velocity(int index) {
            requireLive();
            Body b = island.bodies[index];
            return new Vec3(b.vx, b.vy, b.vz);
        }

        @Override
        public void setFriction(double friction) {
            requireLive();
            if (!Double.isFinite(friction) || friction < 0) throw new IllegalArgumentException("invalid friction");
            for (Body body : island.bodies) body.friction = friction;
        }

        @Override
        public void addVelocity(int index, Vec3 linear, Vec3 angular) {
            requireLive();
            Body b = island.bodies[index];
            b.velocity(b.vx + linear.x, b.vy + linear.y, b.vz + linear.z)
                    .spin(b.wx + angular.x, b.wy + angular.y, b.wz + angular.z);
            island.wake();
        }

        @Override
        public void pull(int index, Vec3 desired, double maxDelta) {
            requireLive();
            if (!Double.isFinite(maxDelta) || maxDelta < 0) throw new IllegalArgumentException("invalid drag");
            Body b = island.bodies[index];
            Vec3 delta = desired.subtract(b.vx, b.vy, b.vz);
            if (delta.length() > maxDelta) delta = delta.scale(maxDelta / delta.length());
            addVelocity(index, delta, Vec3.ZERO);
        }

        @Override
        public void push(Contact contact, double speed, double share) {
            requireLive();
            double delta = speed - contact.velocity().dot(contact.normal());
            if (delta <= 0) return;
            Body b = island.bodies[contact.part()];
            Vec3 impulse = contact.normal().scale(delta * b.mass * share), p = contact.point();
            b.applyImpulse(impulse.x, impulse.y, impulse.z, p.x, p.y, p.z);
            world.notePush(b);
        }

        @Override
        public void load(Contact contact, double weight) {
            if (sleeping()) return;
            Vec3 p = contact.point();
            island.bodies[contact.part()].applyImpulse(0, -weight * PhysicsWorld.STEP, 0, p.x, p.y, p.z, false);
        }

        private double penetration(FrostRig other, AABB block, List<Obstacle> hits) {
            if (!query.collide(0)) return 0;
            double depth = 0;
            for (int k = 0; k < query.count(); k++) depth = Math.max(depth, query.penetrationDepth(k));
            if (depth > 0 && hits != null) hits.add(new Obstacle(other, block, normal().reverse(), depth));
            return depth;
        }

        private double depth(boolean terrain, boolean corpses, boolean self, List<Obstacle> hits) {
            AABB area = bounds();
            double max = 0;
            for (int i = 0; i < island.bodies.length; i++) {
                Body a = island.bodies[i];
                query.setA(a);
                if (self && island.selfCollide) {
                    for (int j = i + 1; j < island.bodies.length; j++) {
                        if (a.linkedTo(j)) continue;
                        query.setB(island.bodies[j]);
                        double overlap = penetration(this, null, null) - Island.allowance(a, j);
                        max = Math.max(max, overlap);
                    }
                }
                if (corpses)
                    for (var other : rigs) {
                        if (other == this || !other.bounds().intersects(area)) continue;
                        for (Body b : other.island.bodies) {
                            query.setB(b);
                            max = Math.max(max, penetration(other, null, hits));
                        }
                    }
                if (terrain)
                    for (var box : blocks) {
                        if (!box.intersects(area)) continue;
                        setBox(box);
                        max = Math.max(max, penetration(null, box, hits));
                    }
            }
            return max;
        }

        @Override
        public boolean clearPlacement() {
            return depth(true, true, true, null) <= .003;
        }

        @Override
        public boolean canRestore() {
            return depth(true, true, true, null) < .02;
        }

        @Override
        public double overlap(boolean corpses) {
            return depth(!corpses, corpses, false, null);
        }

        @Override
        public List<Obstacle> obstacles() {
            var hits = new ArrayList<Obstacle>();
            depth(true, true, false, hits);
            return hits;
        }

        @Override
        public AABB bounds() {
            requireLive();
            if (bounds == null) bounds = islandBounds(island);
            return bounds;
        }

        @Override
        public void close() {
            if (!rigs.contains(this)) return;
            AABB old = bounds();
            world.remove(island);
            rigs.remove(this);
            wakeNear(old);
        }
    }
}
