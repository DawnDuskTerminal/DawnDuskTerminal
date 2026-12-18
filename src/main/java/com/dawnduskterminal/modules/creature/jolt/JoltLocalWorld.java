package com.dawnduskterminal.modules.creature.jolt;

import com.dawnduskterminal.modules.creature.entity.RagdollScene;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.List;

/** 私有加载器仅接收动态骨架的初值，不解析客户端类或服务端骨架表。 */
public interface JoltLocalWorld extends RagdollScene {
    record Part(Vec3 half, double mass, Vec3 position, Quaternionf rotation, Vec3 velocity, Vec3 spin) {}

    record Joint(
            int a,
            int b,
            Vec3 anchorA,
            Vec3 anchorB,
            Vec3 axis,
            Vec3 reference,
            double lo,
            double hi,
            double swing1Lo,
            double swing1Hi,
            double swing2Lo,
            double swing2Hi,
            double damping) {}

    interface BodyPose extends Pose {
        void wake();
    }

    BodyPose create(List<Part> parts, List<Joint> joints, double gravity, double linearDrag, double angularDrag);

    Runnable terrain(AABB box);

    void substep();
}
