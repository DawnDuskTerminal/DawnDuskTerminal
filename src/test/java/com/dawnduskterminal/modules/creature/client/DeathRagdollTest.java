package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Converter;
import com.dawnduskterminal.geckolib3.geo.raw.tree.RawGeometryTree;
import com.dawnduskterminal.geckolib3.geo.render.GeoBuilder;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

public final class DeathRagdollTest {
    private static DeathRagdoll simulate(Vec3 v) {
        var world = new com.dawnduskterminal.frostfleee.physics.PhysicsWorld();
        world.colliders = (x, y, z, a, b, c, out) -> out.add(-100, -1, -100, 100, 0, 100, .8, 0);
        return new DeathRagdoll(world, RagdollRig.humanoid(1.8, true, true), 1.8, 0, Vec3.ZERO, v);
    }

    private static void checkPose(String asset, Vec3 velocity) throws Exception {
        var path = Path.of("src/main/resources/assets/dawnduskterminal/geo/" + asset + ".geo.json");
        var geometry = GeoBuilder.getGeoBuilder()
                .constructGeoModel(RawGeometryTree.parseHierarchy(Converter.fromJsonString(Files.readString(path))));
        var live = new AnimatedGeoModel(geometry);
        var body = simulate(velocity);
        float elbow = 0, knee = 0, spread = 0;
        Vector3f settled = null;
        for (int tick = 0; tick < 200; tick++) {
            live.bones().get("LeftArm").setPositionY(tick + 1);
            var model = body.skeleton(live);
            body.snapshot();
            DeathRagdoll.advance(body.world);
            if (body.expired() != (tick == 199)) throw new AssertionError("遗体持续时间异常");
            PoseStack stack = new PoseStack();
            body.transform(Vec3.ZERO, stack, 1);
            var up = stack.last().pose().transformDirection(new Vector3f(0, 1, 0));
            if (tick >= 60 && !(Math.abs(up.y) < .35)) throw new AssertionError("躯干未倒地 " + up);
            Runnable restore = body.apply(model);
            var arm = model.bones().get("LeftArm");
            if (arm.getPositionY() != 0) throw new AssertionError("生前姿势残留");
            elbow = Math.max(elbow, Math.abs(model.bones().get("LeftForeArm").getRotationX()));
            knee = Math.max(knee, Math.abs(model.bones().get("RightLowerLeg").getRotationX()));
            spread = Math.max(
                    spread,
                    Math.abs(arm.getRotationZ() - model.bones().get("RightArm").getRotationZ()));
            var current = new Vector3f(
                    arm.getRotationX(),
                    arm.getRotationZ(),
                    model.bones().get("RightLeg").getRotationZ());
            if (tick == 120) settled = current;
            if (tick > 120 && !(current.distance(settled) < .03))
                throw new AssertionError("落地后持续摆动 " + current + " " + settled);
            restore.run();
        }
        System.out.println(asset + " " + velocity + " " + elbow + " " + knee + " " + spread);
        if (!(spread > .5 && elbow > .15 && knee > .15)) throw new AssertionError("关节活动不足");
    }

    private static void checkRig(RagdollRig rig, int count, double height) {
        var velocity = new Vec3(.37, .18, -.08);
        var world = new com.dawnduskterminal.frostfleee.physics.PhysicsWorld();
        world.colliders = (x, y, z, a, b, c, out) -> {
            out.add(-100, -1, -100, 100, 0, 100, .8, 0);
            out.add(16, 0, -100, 17, 80, 100, .8, 0);
        };
        var body = new DeathRagdoll(world, rig, height, 73, new Vec3(0, count == 35 ? 25 : 12, 0), velocity);
        if (body.island.bodies.length != count || body.island.joints.length != (rig.ring ? count : count - 1))
            throw new AssertionError("骨架拓扑异常");
        double mass = 0;
        Vec3 momentum = Vec3.ZERO;
        for (var part : body.island.bodies) {
            mass += part.mass;
            momentum = momentum.add(new Vec3(part.vx, part.vy, part.vz).scale(part.mass));
        }
        if (momentum.scale(1 / (20 * mass)).distanceTo(velocity) > 1e-7) throw new AssertionError("初始速度与同步速度不一致");
        for (int tick = 0; tick < 200; tick++) {
            body.snapshot();
            DeathRagdoll.advance(world);
            for (var b : body.island.bodies) {
                if (body.island.failed || !(b.y >= -.03 && b.x < 16.03 && Double.isFinite(b.z)))
                    throw new AssertionError(count + " " + tick + " " + b.x + " " + b.y);
            }
        }
    }

    private static void checkDrift() {
        var world = new com.dawnduskterminal.frostfleee.physics.PhysicsWorld();
        world.colliders = (x, y, z, a, b, c, out) -> {};
        var body = new DeathRagdoll(world, RagdollRig.carrier(7), 7, 0, new Vec3(0, 60, 0), new Vec3(.3, 0, 0));
        double start = body.center().y;
        for (int tick = 0; tick < 100; tick++) DeathRagdoll.advance(world);
        double drop = start - body.center().y;
        if (body.island.failed || drop < 6 || drop > 20 || body.center().x < 2 || body.center().x > 12)
            throw new AssertionError("恶魂残骸应当保留惯性并缓慢坠落。" + body.center());
        System.out.println("Carrier drift: " + body.center() + ", drop=" + drop);
    }

    private static void checkFrameMotion() {
        var motion = new com.dawnduskterminal.client.animation.FrameMotion();
        for (int frame = 0; frame < 360; frame++) {
            motion.sample(frame / 3.0, new Vec3(frame * .08, 0, 0), frame == 0 ? 179 : -179);
            if (frame > 0 && (Math.abs(motion.delta().x - .08) > 1e-7 || Math.abs(motion.bodyYaw() - 181) > 1e-4))
                throw new AssertionError("相邻动画帧的位移和偏航应当连续。");
        }
        if (Math.abs(motion.groundSpeed() - 4.8) > 1e-5) throw new AssertionError("匀速飞行的速度采样错误。");
    }

    private static void checkInputGate() {
        if (DeathRagdoll.shouldSendInput(true, true))
            throw new AssertionError("riding must not send an extra input packet");
        if (DeathRagdoll.shouldSendInput(false, false))
            throw new AssertionError("no nearby corpse must not send an input packet");
        if (!DeathRagdoll.shouldSendInput(false, true))
            throw new AssertionError("nearby corpse must send an input packet");
    }

    private static void checkServerCorpseMatch() {
        UUID source = UUID.randomUUID();
        Frame pose = new Frame(RagdollSkeleton.LIVING_ARMOR, Vec3.ZERO, List.of(), source, 0, false);
        if (!DeathRagdoll.matchesCorpse(pose, source)) throw new AssertionError("matching source UUID was rejected");
        if (DeathRagdoll.matchesCorpse(pose, UUID.randomUUID()))
            throw new AssertionError("other source UUID was accepted");
        if (DeathRagdoll.matchesCorpse(null, source)) throw new AssertionError("missing pose was accepted");
    }

    public static void main(String[] args) throws Exception {
        checkFrameMotion();
        checkDrift();
        checkInputGate();
        checkServerCorpseMatch();
        checkRig(RagdollRig.humanoid(1.8, true, true), 10, 1.8);
        checkRig(RagdollRig.humanoid(1.8, false, true), 10, 1.8);
        checkRig(RagdollRig.humanoid(1.8, false, false), 6, 1.8);
        checkRig(RagdollRig.ghast(true, 8), 22, 8);
        checkRig(RagdollRig.carrier(7), 35, 7);
        checkRig(RagdollRig.ghast(false, 1.5), 19, 1.5);
        checkRig(RagdollRig.string(false, 1), 8, 1.8);
        checkRig(RagdollRig.string(true, 1), 12, 4.4);
        for (String asset : java.util.List.of("forest_ranger", "forest_ranger2", "forest_ranger3")) {
            checkPose(asset, Vec3.ZERO);
            checkPose(asset, new Vec3(.35, .25, 0));
            checkPose(asset, new Vec3(0, .3, .7));
        }
    }
}
