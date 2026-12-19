package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.jolt.JoltRuntime;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Path;
import java.util.ArrayList;

public final class LocalPlacementTest {
    private static final Path CACHE = Path.of("native-cache");

    public static void main(String[] args) {
        checkScene(RagdollBackend.FROSTFLEEE);
        checkScene(RagdollBackend.RAPIER);
        checkScene(RagdollBackend.JOLT);
        checkJoltLeases();
    }

    private static void checkJoltLeases() {
        var floor = new ArrayList<AABB>();
        floor.add(new AABB(-10, -1, -10, 10, 0, 10));
        try (var client = LocalRagdollScene.open(RagdollBackend.JOLT, (bounds, out) -> floor.forEach(out), CACHE)) {
            var rig = RagdollRig.slime(1, false);
            rig.spawn(new Vec3(0, 2, 0), Vec3.ZERO, 180);
            rig.parts.getFirst().spin.zero();
            try (var pose = client.add(rig)) {
                try (var server = JoltRuntime.openWorld(CACHE)) {
                    server.terrain(new AABB(-10, 1, -10, 10, 2, 10));
                    server.step();
                    if (pose.position(0).y != 2.5) throw new AssertionError("Server advanced client");
                    client.step();
                    double drop = 2.5 - pose.position(0).y;
                    if (Math.abs(drop - 9.81 * 6 / 3600) > .00001) throw new AssertionError("Substeps: " + drop);
                    for (int i = 0; i < 150 && !pose.sleeping(); i++) client.step();
                    if (!pose.sleeping() || Math.abs(pose.position(0).y - .5) > .02)
                        throw new AssertionError("Jolt sleep or world isolation");
                }
                floor.clear();
                for (int i = 0; i < 12; i++) client.step();
                if (pose.sleeping() || pose.position(0).y >= 0) throw new AssertionError("Jolt support removal");
            }
            if (!client.empty()) throw new AssertionError("Jolt body leak");
        }
    }

    private static RagdollRig ranger(Vec3 origin) {
        var rig = RagdollRig.humanoid(1.8, true, true);
        rig.spawn(origin, Vec3.ZERO, 135);
        return rig;
    }

    private static void rejected(Runnable spawn) {
        try {
            spawn.run();
            throw new AssertionError("Unsafe local pose accepted");
        } catch (LocalPlacement.Occupied expected) {
            // 其他异常必须使测试失败，不能作为试放拒绝处理。
        }
    }

    private static void checkScene(RagdollBackend backend) {
        var terrain = new ArrayList<AABB>();
        terrain.add(new AABB(-20, -1, -20, 20, 0, 20));
        terrain.add(new AABB(-2, 0, -2, 2, 4, 2));
        try (var scene = LocalRagdollScene.open(
                backend,
                (bounds, out) -> terrain.stream().filter(bounds::intersects).forEach(out),
                CACHE)) {
            rejected(() -> new DeathRagdoll(scene, ranger(Vec3.ZERO), 1.8, 135, Vec3.ZERO, Vec3.ZERO));
            if (!scene.empty()) throw new AssertionError("Solid enclosure left a registered pose");
            terrain.removeLast();
            // 此方块角落在旋转头部的包围盒内，但在其定向盒外。
            terrain.add(new AABB(.24, 1.62, .24, .27, 1.7, .27));
            try (var first = scene.add(ranger(Vec3.ZERO))) {
                var start = first.position(0);
                rejected(() -> scene.add(ranger(Vec3.ZERO)));
                if (scene.empty() || !first.position(0).equals(start)) throw new AssertionError("First pose disturbed");
                // 正方向会撞到方块，负方向仅有两个头部的包围盒相交。
                rejected(() -> scene.add(ranger(new Vec3(.31, 0, .31))));
                try (var next = scene.add(ranger(new Vec3(-.31, 0, -.31)))) {
                    scene.step();
                    if (first.failed() || next.failed()) throw new AssertionError("Scene failed after rejection");
                }
            }
            if (!scene.empty()) throw new AssertionError("Rejected pose leaked");
            terrain.removeLast();
            checkBind(scene);
            checkMovedPose(scene);
            checkExtremity(scene, terrain, RagdollRig.carrier(7), "legm4", 35);
            checkExtremity(scene, terrain, RagdollRig.drone(2.5), "ribbon24", 19);
            if (!scene.empty()) throw new AssertionError("Scene did not release all poses");
            System.out.println(
                    backend + " enclosure, ground, rotated boxes, duplicate, retry, bind and live pose verified");
        }
    }

    private static void checkExtremity(
            LocalRagdollScene scene, ArrayList<AABB> terrain, RagdollRig rig, String tip, int count) {
        if (rig.parts.size() != count || rig.joints.size() != count - 1) throw new AssertionError(tip);
        rig.spawn(new Vec3(29_999_000.173, 32, -29_999_000.173), Vec3.ZERO, 73);
        int index = rig.names.get(tip);
        Vec3 center = rig.parts.get(index).position;
        terrain.add(new AABB(center, center).inflate(.1));
        rejected(() -> scene.add(rig));
        terrain.removeLast();
        if (!scene.empty()) throw new AssertionError("Occupied tip leaked: " + tip);
        try (var pose = scene.add(rig)) {
            if (pose.position(index).distanceTo(center) > 1e-8) throw new AssertionError("Misplaced tip: " + tip);
            scene.step();
            if (pose.failed()) throw new AssertionError("Invalid pose: " + tip);
        }
    }

    private static void checkBind(LocalRagdollScene scene) {
        var rig = ranger(Vec3.ZERO);
        var forearm = rig.parts.get(rig.names.get("leftforearm"));
        var bind = forearm.position;
        forearm.position = rig.parts.get(rig.names.get("head")).position;
        forearm.rotation.identity();
        try (var pose = scene.add(rig)) {
            if (pose.position(forearm.index).distanceTo(bind) > 1e-8
                    || Math.abs(pose.rotation(forearm.index).z()) < .1) {
                throw new AssertionError("Non-adjacent collision did not restore the full bind pose");
            }
        }
        // 即使绑定姿态自身发生非相邻穿透，也不能通过忽略初始重叠来登记。
        forearm.x = forearm.z = 0;
        forearm.y = rig.parts.getFirst().y;
        rig.restoreBind();
        rejected(() -> scene.add(rig));
    }

    private static void checkMovedPose(LocalRagdollScene scene) {
        var origin = new Vec3(0, 8, 0);
        try (var falling = scene.add(ranger(origin))) {
            Vec3 moved = origin;
            for (int i = 0; i < 18 && moved.y > 5; i++) {
                scene.step();
                moved = falling.position(0).subtract(0, 1.195, 0);
            }
            if (moved.y > 5 || moved.y < 0) throw new AssertionError("Falling pose outside test window: " + moved);
            Vec3 current = moved;
            rejected(() -> scene.add(ranger(current)));
            try (var replacement = scene.add(ranger(origin))) {
                if (replacement.failed()) throw new AssertionError("Spawn position remained occupied");
            }
        }
    }
}
