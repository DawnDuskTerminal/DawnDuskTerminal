package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.frostfleee.physics.Body;
import com.dawnduskterminal.frostfleee.physics.Island;
import com.dawnduskterminal.frostfleee.physics.Joint;
import com.dawnduskterminal.frostfleee.physics.PhysicsWorld;
import com.dawnduskterminal.modules.creature.entity.FrostfleeeSolver;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

final class FrostfleeeScene implements LocalRagdollScene {
    final PhysicsWorld world = new PhysicsWorld();
    private final Terrain terrain;

    FrostfleeeScene(Terrain terrain) {
        this.terrain = terrain;
        // 求解器将约束频率限制在子步频率的四分之一。提高接触刚度，避免重躯干将多段肢体压入地面。
        world.substeps = 9;
        world.contactHertz = 135;
        world.jointHertz = 45; // 保持原有三个子步时的实际关节频率。
        world.colliders = (x, y, z, a, b, c, out) -> terrain.collect(
                new AABB(x, y, z, a, b, c),
                box -> out.add(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, .8, 0));
    }

    @Override
    public LocalPose add(RagdollRig rig) {
        var placement = new LocalPlacement(terrain);
        for (int i = 0; i < world.size(); i++) {
            for (Body part : world.get(i).bodies) placement.obstacle(part);
        }
        placement.prepare(rig);
        Body[] parts = new Body[rig.parts.size()];
        for (var part : rig.parts) {
            Vec3 h = part.half, p = part.bind;
            Body body = new Body().box(h.x, h.y, h.z, part.mass).position(p.x, p.y, p.z);
            if (rig.floating) {
                body.gravityScale = RagdollSkeleton.FLOATING_GRAVITY_SCALE;
                body.linearDrag = RagdollSkeleton.FLOATING_LINEAR_DRAG;
                body.angularDrag = RagdollSkeleton.FLOATING_ANGULAR_DRAG;
            }
            parts[part.index] = body;
        }
        Joint[] joints = new Joint[rig.joints.size()];
        for (int i = 0; i < joints.length; i++) {
            var j = rig.joints.get(i);
            Body a = parts[j.a.index], b = parts[j.b.index];
            Vec3 p = j.anchor, t = j.axis, r = j.reference;
            joints[i] = (j.hinge
                            ? Joint.hinge(a, b, p.x, p.y, p.z, t.x, t.y, t.z).limits(j.lo, j.hi)
                            : Joint.ball(a, b, p.x, p.y, p.z, t.x, t.y, t.z, r.x, r.y, r.z)
                                    .swing(j.swing1Lo, j.swing1Hi, j.swing2Lo, j.swing2Hi)
                                    .twist(j.lo, j.hi))
                    .damping(j.damping);
        }
        var island = new Island(parts, joints);
        // 与服务端一致：绑定姿态下就已经重叠的声明段对记下允许深度，不因模型画法而被拆开。
        island.ignoreOverlaps(rig::embedded);
        for (var part : rig.parts) {
            var p = part.position;
            var q = part.rotation;
            var v = part.velocity;
            var w = part.spin;
            parts[part.index]
                    .position(p.x, p.y, p.z)
                    .rotation(q.x, q.y, q.z, q.w)
                    .velocity(v.x, v.y, v.z)
                    .spin(w.x, w.y, w.z);
        }
        world.add(island);
        return new FrostPose(island);
    }

    @Override
    public void step() {
        world.worldStamp++;
        boolean active = false;
        for (int i = 0; i < world.size(); i++) {
            Island island = world.get(i);
            if (island.failed) continue;
            if (island.asleep && world.worldStamp % 5 == 0 && world.worldChanged(island)) island.wake();
            if (!island.asleep) active = true;
        }
        if (!active) return;
        for (int i = 0; i < 3; i++) world.step();
    }

    @Override
    public boolean empty() {
        return world.size() == 0;
    }

    @Override
    public void close() {
        world.clear();
    }

    private final class FrostPose implements LocalPose {
        private final Island island;

        FrostPose(Island island) {
            this.island = island;
        }

        @Override
        public Vec3 position(int index) {
            Body b = island.bodies[index];
            return new Vec3(b.x, b.y, b.z);
        }

        @Override
        public Quaternionf rotation(int index) {
            Body b = island.bodies[index];
            return new Quaternionf((float) b.qx, (float) b.qy, (float) b.qz, (float) b.qw);
        }

        @Override
        public boolean sleeping() {
            return island.asleep;
        }

        @Override
        public boolean failed() {
            return island.failed;
        }

        @Override
        public void close() {
            int count = world.size();
            world.remove(island);
            if (world.size() == count) return;
            var area = FrostfleeeSolver.islandBounds(island).inflate(FrostfleeeSolver.WAKE_MARGIN);
            for (int i = 0; i < world.size(); i++) {
                Island other = world.get(i);
                if (other.failed || !other.asleep) continue;
                if (FrostfleeeSolver.islandBounds(other).intersects(area)) other.wake();
            }
        }
    }
}
