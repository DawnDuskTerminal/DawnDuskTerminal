package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.creature.jolt.JoltLocalWorld;
import com.dawnduskterminal.modules.creature.jolt.JoltRuntime;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

final class JoltLocalScene implements LocalRagdollScene {
    private final Terrain terrain;
    private final JoltLocalWorld world;
    private final Set<JoltPose> poses = new LinkedHashSet<>();
    private final Map<AABB, Runnable> blocks = new LinkedHashMap<>();
    private boolean closed;

    JoltLocalScene(Terrain terrain, Path cache) {
        this.terrain = terrain;
        world = JoltRuntime.openLocalWorld(cache);
    }

    private static Vec3 vector(Vector3d v) {
        if (!v.isFinite()) throw new IllegalArgumentException("Invalid Jolt initial velocity");
        return new Vec3(v.x, v.y, v.z);
    }

    @Override
    public LocalPose add(RagdollRig rig) {
        if (closed) throw new IllegalStateException("Closed Jolt scene");
        var placement = new LocalPlacement(terrain);
        for (var pose : poses) {
            for (var part : pose.rig.parts) {
                placement.obstacle(part.half, pose.position(part.index), new Quaterniond(pose.rotation(part.index)));
            }
        }
        placement.prepare(rig);
        var parts = new ArrayList<JoltLocalWorld.Part>();
        for (var part : rig.parts) {
            parts.add(new JoltLocalWorld.Part(
                    part.half,
                    part.mass,
                    part.position,
                    new Quaternionf(part.rotation),
                    vector(part.velocity),
                    vector(part.spin)));
        }
        var joints = new ArrayList<JoltLocalWorld.Joint>();
        for (var j : rig.joints) {
            joints.add(new JoltLocalWorld.Joint(
                    j.a.index,
                    j.b.index,
                    j.anchor.subtract(j.a.bind),
                    j.anchor.subtract(j.b.bind),
                    j.axis,
                    j.reference,
                    j.lo,
                    j.hi,
                    j.swing1Lo,
                    j.swing1Hi,
                    j.swing2Lo,
                    j.swing2Hi,
                    j.damping));
        }
        var body = world.create(
                parts,
                joints,
                rig.floating ? RagdollSkeleton.FLOATING_GRAVITY_SCALE : 1,
                rig.floating ? RagdollSkeleton.FLOATING_LINEAR_DRAG : 0,
                rig.floating ? RagdollSkeleton.FLOATING_ANGULAR_DRAG : 1.5);
        try {
            var pose = new JoltPose(rig, body);
            pose.read();
            if (pose.failed()) throw new IllegalStateException("Invalid initial Jolt pose");
            poses.add(pose);
            return pose;
        } catch (RuntimeException | Error failure) {
            body.close();
            throw failure;
        }
    }

    private void wake(AABB changed) {
        for (var pose : poses) {
            if (pose.sleeping && pose.bounds.intersects(changed)) pose.body.wake();
        }
    }

    @Override
    public void step() {
        if (closed) throw new IllegalStateException("Closed Jolt scene");
        var boxes = new LinkedHashSet<AABB>();
        for (var pose : poses) terrain.collect(pose.bounds.inflate(3), boxes::add);
        blocks.entrySet().removeIf(entry -> {
            if (boxes.contains(entry.getKey())) return false;
            entry.getValue().run();
            wake(entry.getKey());
            return true;
        });
        for (var box : boxes) {
            if (blocks.containsKey(box)) continue;
            blocks.put(box, world.terrain(box));
            wake(box);
        }
        for (int i = 0; i < 3; i++) world.substep();
        poses.forEach(JoltPose::read);
    }

    @Override
    public boolean empty() {
        return poses.isEmpty();
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        poses.clear();
        blocks.clear();
        world.close();
    }

    private final class JoltPose implements LocalPose {
        private final RagdollRig rig;
        private final JoltLocalWorld.BodyPose body;
        private final Vec3[] positions;
        private final Quaternionf[] rotations;
        private AABB bounds;
        private boolean sleeping;
        private boolean failed;

        JoltPose(RagdollRig rig, JoltLocalWorld.BodyPose body) {
            this.rig = rig;
            this.body = body;
            positions = new Vec3[rig.parts.size()];
            rotations = new Quaternionf[positions.length];
        }

        void read() {
            AABB region = null;
            for (var part : rig.parts) {
                int i = part.index;
                Vec3 p = body.position(i);
                var q = body.rotation(i);
                if (!Double.isFinite(p.lengthSqr()) || !(Math.abs(q.lengthSquared() - 1) < 1e-5)) {
                    failed = true;
                    return;
                }
                positions[i] = p;
                rotations[i] = q;
                var box = new AABB(p, p).inflate(part.half.length() + .02);
                region = region == null ? box : region.minmax(box);
            }
            bounds = region;
            sleeping = body.sleeping();
        }

        @Override
        public Vec3 position(int index) {
            return positions[index];
        }

        @Override
        public Quaternionf rotation(int index) {
            return new Quaternionf(rotations[index]);
        }

        @Override
        public boolean sleeping() {
            return sleeping;
        }

        @Override
        public boolean failed() {
            return failed;
        }

        @Override
        public void close() {
            if (!poses.remove(this)) return;
            body.close();
            wake(bounds);
        }
    }
}
