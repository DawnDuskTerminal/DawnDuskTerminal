package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** 每个所属世界及后端共用一个场景。姿态以世界坐标和格为单位。 */
public interface RagdollScene extends AutoCloseable {

    interface Pose extends AutoCloseable {
        Vec3 position(int index);

        Quaternionf rotation(int index);

        boolean sleeping();

        @Override
        void close();
    }

    @Override
    void close();
}
