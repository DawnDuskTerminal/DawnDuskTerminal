package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.entity.RagdollScene;
import net.minecraft.world.phys.AABB;

import java.nio.file.Path;
import java.util.function.Consumer;

interface LocalRagdollScene extends RagdollScene {
    /** 客户端每次推进一游戏刻，包含三个 1/60 秒的子步。 */
    void step();

    @FunctionalInterface
    interface Terrain {
        void collect(AABB bounds, Consumer<AABB> output);
    }

    interface LocalPose extends Pose {
        boolean failed();
    }

    static LocalRagdollScene open(RagdollBackend backend, Terrain terrain, Path cache) {
        backend.checkPlatform(System.getProperty("os.name"), System.getProperty("os.arch"));
        return switch (backend) {
            case FROSTFLEEE -> new FrostfleeeScene(terrain);
            case RAPIER -> new RapierScene(terrain, cache);
            case JOLT -> throw new IllegalStateException("Jolt has no client adapter");
        };
    }

    LocalPose add(RagdollRig rig);

    boolean empty();
}
