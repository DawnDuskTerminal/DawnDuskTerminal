package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Matrix4x3d;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

import java.nio.DoubleBuffer;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;

final class RapierScene implements LocalRagdollScene {
    private final Terrain terrain;
    private final Set<RapierPose> poses = new LinkedHashSet<>();
    private long handle;

    RapierScene(Terrain terrain, Path cache) {
        this.terrain = terrain;
        RapierNative.load(cache);
        handle = RapierNative.open();
    }

    @Override
    public LocalPose add(RagdollRig rig) {
        var placement = new LocalPlacement(terrain);
        for (RapierPose pose : poses) pose.collect(placement);
        placement.prepare(rig);
        // 位置、四元数、线速度、角速度、半边长与质量均为双精度，位置不经过浮点向量。
        var parts = DoubleBuffer.allocate(18 * rig.parts.size());
        for (var part : rig.parts) {
            Vec3 p = part.position, h = part.half;
            var q = part.rotation;
            var v = part.velocity;
            var w = part.spin;
            parts.put(p.x)
                    .put(p.y)
                    .put(p.z)
                    .put(q.x)
                    .put(q.y)
                    .put(q.z)
                    .put(q.w)
                    .put(v.x)
                    .put(v.y)
                    .put(v.z)
                    .put(w.x)
                    .put(w.y)
                    .put(w.z)
                    .put(h.x)
                    .put(h.y)
                    .put(h.z)
                    .put(part.mass)
                    .put(0);
        }
        var joints = DoubleBuffer.allocate(19 * rig.joints.size());
        for (var j : rig.joints) {
            Vec3 a = j.anchor.subtract(j.a.bind), b = j.anchor.subtract(j.b.bind);
            Vec3 x = j.axis, y = j.reference, z = x.cross(y);
            var q = new Quaterniond().setFromNormalized(new Matrix3d(x.x, x.y, x.z, y.x, y.y, y.z, z.x, z.y, z.z));
            joints.put(j.a.index)
                    .put(j.b.index)
                    .put(a.x)
                    .put(a.y)
                    .put(a.z)
                    .put(b.x)
                    .put(b.y)
                    .put(b.z)
                    .put(q.x)
                    .put(q.y)
                    .put(q.z)
                    .put(q.w)
                    .put(j.lo)
                    .put(j.hi)
                    .put(j.swing1Lo)
                    .put(j.swing1Hi)
                    .put(j.swing2Lo)
                    .put(j.swing2Hi)
                    .put(j.hinge ? 1 : rig.carrier ? RapierNative.MOTHER_BALL : 0);
        }
        long id = RapierNative.create(
                handle,
                parts.array(),
                joints.array(),
                rig.floating ? RagdollSkeleton.FLOATING_GRAVITY_SCALE : 1,
                rig.floating ? RagdollSkeleton.FLOATING_LINEAR_DRAG : 0,
                rig.floating ? RagdollSkeleton.FLOATING_ANGULAR_DRAG : 1.5,
                true);
        var pose = new RapierPose(id, rig);
        try {
            pose.read();
            if (pose.failed()) throw new IllegalStateException("Invalid Rapier initial rotation");
            poses.add(pose);
            return pose;
        } catch (RuntimeException | LinkageError error) {
            RapierNative.remove(handle, id);
            throw error;
        }
    }

    @Override
    public void step() {
        var boxes = new LinkedHashSet<AABB>();
        for (RapierPose pose : poses) {
            // 每具遗体单独查询。远处的第二具遗体不得扩大第一具的方块采集范围。
            terrain.collect(pose.terrainBounds(), boxes::add);
        }
        var data = DoubleBuffer.allocate(6 * boxes.size());
        for (AABB box : boxes) {
            data.put(box.minX)
                    .put(box.minY)
                    .put(box.minZ)
                    .put(box.maxX)
                    .put(box.maxY)
                    .put(box.maxZ);
        }
        RapierNative.step(handle, data.array());
        poses.forEach(RapierPose::read);
    }

    @Override
    public boolean empty() {
        return poses.isEmpty();
    }

    @Override
    public void close() {
        if (handle == 0) return;
        RapierNative.close(handle);
        handle = 0;
        poses.clear();
    }

    private final class RapierPose implements LocalPose {
        private final long id;
        private final RagdollRig rig;
        private final double[] data;
        private boolean sleeping;

        RapierPose(long id, RagdollRig rig) {
            this.id = id;
            this.rig = rig;
            data = new double[rig.parts.size() * 7];
        }

        void collect(LocalPlacement placement) {
            for (var part : rig.parts) {
                int i = part.index * 7 + 3;
                var rotation = new Quaterniond(data[i], data[i + 1], data[i + 2], data[i + 3]);
                placement.obstacle(part.half, position(part.index), rotation);
            }
        }

        AABB terrainBounds() {
            var transform = new Matrix4x3d();
            var min = new Vector3d();
            var max = new Vector3d();
            var lower = new Vector3d(Double.POSITIVE_INFINITY);
            var upper = new Vector3d(Double.NEGATIVE_INFINITY);
            for (var part : rig.parts) {
                int i = part.index * 7;
                Vec3 h = part.half;
                transform
                        .translationRotate(
                                data[i], data[i + 1], data[i + 2], data[i + 3], data[i + 4], data[i + 5], data[i + 6])
                        .transformAab(-h.x, -h.y, -h.z, h.x, h.y, h.z, min, max);
                lower.min(min);
                upper.max(max);
            }
            return new AABB(lower.x, lower.y, lower.z, upper.x, upper.y, upper.z).inflate(3);
        }

        void read() {
            sleeping = RapierNative.read(handle, id, data) != 0;
        }

        @Override
        public Vec3 position(int index) {
            int at = index * 7;
            return new Vec3(data[at], data[at + 1], data[at + 2]);
        }

        @Override
        public Quaternionf rotation(int index) {
            int at = index * 7 + 3;
            return new Quaternionf((float) data[at], (float) data[at + 1], (float) data[at + 2], (float) data[at + 3]);
        }

        @Override
        public boolean sleeping() {
            return sleeping;
        }

        @Override
        public boolean failed() {
            // JNI 已拒绝非有限分量。这里还要拒绝无法用于球面插值的非单位四元数。
            for (int i = 3; i < data.length; i += 7) {
                double norm = 0;
                for (int j = i; j < i + 4; j++) norm += data[j] * data[j];
                if (Math.abs(norm - 1) > 1e-5) return true;
            }
            return false;
        }

        @Override
        public void close() {
            if (poses.remove(this)) RapierNative.remove(handle, id);
        }
    }
}
