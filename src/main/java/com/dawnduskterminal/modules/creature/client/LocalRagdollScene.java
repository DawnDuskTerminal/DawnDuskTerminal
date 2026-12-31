package com.dawnduskterminal.modules.creature.client;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

import java.util.function.Consumer;

interface LocalRagdollScene extends AutoCloseable {
    /** 客户端每次推进一游戏刻，包含三个 1/60 秒的子步。 */
    void step();

    @FunctionalInterface
    interface Terrain {
        void collect(AABB bounds, Consumer<AABB> output);
    }

    interface LocalPose extends AutoCloseable {
        Vec3 position(int index);

        Quaternionf rotation(int index);

        AABB renderBounds(Vec3 center, double margin);

        boolean sleeping();

        boolean failed();

        @Override
        void close();
    }

    @Override
    void close();

    LocalPose add(RagdollRig rig);

    boolean empty();
}
