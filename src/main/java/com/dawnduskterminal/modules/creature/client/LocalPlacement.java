package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.frostfleee.physics.Body;
import com.dawnduskterminal.frostfleee.physics.BoxCollision;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;

import java.util.ArrayList;
import java.util.List;

/** 本地后端均使用定向盒。试放只查询分离轴，不向求解器登记临时刚体。 */
final class LocalPlacement {
    private static final double EPSILON = 1e-7;
    private final LocalRagdollScene.Terrain terrain;
    private final List<Body> existing = new ArrayList<>();
    private final BoxCollision test = new BoxCollision();

    LocalPlacement(LocalRagdollScene.Terrain terrain) {
        this.terrain = terrain;
    }

    void obstacle(Body body) {
        existing.add(body);
    }

    void obstacle(Vec3 half, Vec3 position, Quaterniond rotation) {
        existing.add(box(half, position, rotation));
    }

    private static Body box(Vec3 half, Vec3 position, Quaterniond rotation) {
        if (!Double.isFinite(position.lengthSqr())
                || !rotation.isFinite()
                || Math.abs(rotation.lengthSquared() - 1) > 1e-5) {
            throw new IllegalStateException("Invalid local ragdoll pose");
        }
        return new Body()
                .box(half.x, half.y, half.z, 1)
                .position(position.x, position.y, position.z)
                .rotation(rotation.x, rotation.y, rotation.z, rotation.w);
    }

    static final class Occupied extends RuntimeException {}

    void prepare(RagdollRig rig) {
        if (fits(rig) || (rig.restoreBind() && fits(rig))) return;
        throw new Occupied();
    }

    private boolean fits(RagdollRig rig) {
        Body[] parts = new Body[rig.parts.size()];
        List<AABB> blocks = new ArrayList<>();
        boolean[][] bindOverlaps = embeddedPairs(rig);
        for (var part : rig.parts) {
            Body body = box(part.half, part.position, part.rotation);
            parts[part.index] = body;
            test.setA(body);
            for (int i = 0; i < part.index; i++) {
                if (linked(rig, rig.parts.get(i), part) || bindOverlaps[i][part.index]) continue;
                test.setB(parts[i]);
                if (test.overlaps(EPSILON)) return false;
            }
            for (Body other : existing) {
                test.setB(other);
                if (test.overlaps(EPSILON)) return false;
            }
            blocks.clear();
            terrain.collect(new AABB(part.position, part.position).inflate(part.half.length()), blocks::add);
            for (AABB block : blocks) {
                test.setB(block.minX, block.minY, block.minZ, block.maxX, block.maxY, block.maxZ);
                if (test.overlaps(EPSILON)) return false;
            }
        }
        return true;
    }

    /** 绑定姿态下本来就重叠的部件对：模型画法如此，与服务端 ignoreOverlaps 的判据一致。 */
    private boolean[][] embeddedPairs(RagdollRig rig) {
        boolean[][] pairs = new boolean[rig.parts.size()][rig.parts.size()];
        for (int i = 0; i < pairs.length; i++) {
            for (int j = i + 1; j < pairs.length; j++) {
                pairs[i][j] = pairs[j][i] = rig.embedded(i, j);
            }
        }
        return pairs;
    }

    // 与各后端的关节过滤一致，闭环的首尾段同样相邻。
    private static boolean linked(RagdollRig rig, RagdollRig.Body a, RagdollRig.Body b) {
        for (var joint : rig.joints) {
            if ((joint.a == a && joint.b == b) || (joint.a == b && joint.b == a)) return true;
        }
        return false;
    }
}
