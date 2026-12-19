package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Converter;
import com.dawnduskterminal.geckolib3.geo.raw.tree.RawGeometryTree;
import com.dawnduskterminal.geckolib3.geo.render.GeoBuilder;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend.Kind;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.creature.network.RagdollClients.Finished;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

public final class DeathRagdollTest {
    private static DeathRagdoll simulate(Vec3 v) {
        var world = new FrostfleeeScene((bounds, out) -> out.accept(new AABB(-100, -1, -100, 100, 0, 100)));
        return new DeathRagdoll(world, RagdollRig.humanoid(1.8, true, true), 1.8, 0, Vec3.ZERO, v);
    }

    private static void checkPose(String asset, Vec3 velocity) throws Exception {
        var root = Path.of("src/main/resources/assets/dawnduskterminal");
        var path = asset.equals("tower_ghast")
                ? root.resolve("ysm/tower_ghast/models/main.json")
                : root.resolve("geo/" + asset + ".geo.json");
        var geometry = GeoBuilder.getGeoBuilder()
                .constructGeoModel(RawGeometryTree.parseHierarchy(Converter.fromJsonString(Files.readString(path))));
        var live = new AnimatedGeoModel(geometry);
        if (asset.equals("tower_ghast")) {
            var skeleton = RagdollSkeleton.TOWER_GHAST;
            var torso = live.bones().get("AllBody");
            torso.setScale(0, 0, 0);
            TowerGhastRenderer.bindCorpse(live);
            if (torso.getScaleY() != 1) throw new AssertionError("死亡动画隐藏了人形遗体。");
            for (var rootBone : live.topLevelBones()) {
                if (rootBone.isHidden() == rootBone.getName().equals("Root"))
                    throw new AssertionError("测试恶魂根节点的可见性错误：" + rootBone.getName());
            }
            for (int i = 0; i < skeleton.size(); i++) {
                String bone = skeleton.bone(i).bone();
                if (!live.bones().containsKey(bone.isEmpty() ? "UpperBody" : bone))
                    throw new AssertionError("测试恶魂缺少绑定骨骼：" + bone);
            }
        }
        var body = simulate(velocity);
        float elbow = 0, knee = 0, spread = 0;
        Vector3f settled = null;
        for (int tick = 0; tick < 200; tick++) {
            live.bones().get("LeftArm").setPositionY(tick + 1);
            var model = body.skeleton(live);
            body.snapshot();
            body.world.step();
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
        var world = new FrostfleeeScene((bounds, out) -> {
            out.accept(new AABB(-100, -1, -100, 100, 0, 100));
            out.accept(new AABB(16, 0, -100, 17, 80, 100));
        });
        var body = new DeathRagdoll(world, rig, height, 73, new Vec3(0, count == 35 ? 25 : 12, 0), velocity);
        var island = world.world.get(0);
        if (island.bodies.length != count || island.joints.length != (rig.ring ? count : count - 1))
            throw new AssertionError("骨架拓扑异常");
        double mass = 0;
        Vec3 momentum = Vec3.ZERO;
        for (var part : island.bodies) {
            mass += part.mass;
            momentum = momentum.add(new Vec3(part.vx, part.vy, part.vz).scale(part.mass));
        }
        if (momentum.scale(1 / (20 * mass)).distanceTo(velocity) > 1e-7) throw new AssertionError("初始速度与同步速度不一致");
        for (int tick = 0; tick < 200; tick++) {
            body.snapshot();
            world.step();
            for (var b : island.bodies) {
                if (island.failed || !(b.y >= -.03 && b.x < 16.03 && Double.isFinite(b.z)))
                    throw new AssertionError(count + " " + tick + " " + b.x + " " + b.y);
            }
        }
    }

    private static void checkDrift() {
        var world = new FrostfleeeScene((bounds, out) -> {});
        var body = new DeathRagdoll(world, RagdollRig.carrier(7), 7, 0, new Vec3(0, 60, 0), new Vec3(.3, 0, 0));
        double start = body.center().y;
        for (int tick = 0; tick < 100; tick++) {
            world.step();
            if (body.expired()) throw new AssertionError("飞行遗体过早消散。");
        }
        double drop = start - body.center().y;
        if (body.pose.failed() || drop < 60 || drop > 80 || body.center().x < 2 || body.center().x > 12)
            throw new AssertionError("恶魂残骸应当保留惯性并缓慢坠落。" + body.center());
        System.out.println("Carrier drift: " + body.center() + ", drop=" + drop);
        for (int tick = 101; tick <= 600; tick++) {
            world.step();
            if (body.pose.failed() || body.pose.sleeping() || body.expired() != (tick == 600))
                throw new AssertionError("空中缓降的寿命异常，刻数：" + tick);
        }
        body.pose.close();
        if (!world.empty()) throw new AssertionError("到期后母体未释放。");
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

    private static void checkGhastGrounding(RagdollRig rig, double height, double clearance, float yaw) {
        var world = new FrostfleeeScene((bounds, out) -> {
            // 按客户端的方块遍历顺序逐块提供碰撞盒，保留平台接缝处的接触点。
            for (int z = -16; z <= 16; z++) {
                for (int x = -16; x <= 16; x++) {
                    if (bounds.intersects(x, 99, z, x + 1, 100, z + 1)) {
                        out.accept(new AABB(x, 99, z, x + 1, 100, z + 1));
                    }
                }
            }
        });
        var origin = new Vec3(.5, 100 + clearance, .5);
        var body = new DeathRagdoll(world, rig, height, yaw, origin, Vec3.ZERO);
        boolean landed = false;
        for (int tick = 0; tick <= 600; tick++) {
            if (tick > 0) world.step();
            double bottom = Double.POSITIVE_INFINITY;
            for (var part : rig.parts) {
                var rotation = body.pose.rotation(part.index);
                var up = rotation.invert().transform(new Vector3f(0, 1, 0)).absolute();
                var h = part.half;
                double low = body.pose.position(part.index).y - up.x * h.x - up.y * h.y - up.z * h.z;
                bottom = Math.min(bottom, low);
            }
            if (body.pose.failed() || !Double.isFinite(bottom)) throw new AssertionError("恶魂姿态无效，刻数：" + tick);
            if (tick == 0 && !(bottom > 100)) throw new AssertionError("恶魂未从空中下落。");
            boolean grounded = Math.abs(bottom - 100) < .02;
            if (tick >= 80 && tick < 180 && grounded) landed = true;
            boolean expired = tick > 0 && body.expired();
            if (expired != (tick >= 200 && (body.pose.sleeping() || tick == 600)))
                throw new AssertionError("飞行遗体未按休眠状态到期，刻数：" + tick);
            if ((tick == 200 || expired) && !(landed && grounded))
                throw new AssertionError("恶魂接地异常：高度=" + height + "，朝向=" + yaw + "，最低点=" + bottom + "，曾接地=" + landed);
            if (expired) break;
        }
        body.pose.close();
        if (!world.empty()) throw new AssertionError("飞行遗体到期后未释放。");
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

    private static void checkLocalTicket() {
        UUID session = UUID.randomUUID(), ticket = UUID.randomUUID(), other = UUID.randomUUID();
        var active = new Finished(session, ticket, false);
        // 原实体移除或编号被复用时，仅凭遗体持有的回执即可识别重复包。
        if (DeathRagdoll.acceptsLocal(session, session, ticket, Stream.of(active)))
            throw new AssertionError("活动遗体的重复包不得提前结算。");
        if (!DeathRagdoll.acceptsLocal(session, session, other, Stream.of(active))
                || !DeathRagdoll.acceptsLocal(other, other, ticket, Stream.of(active))
                || !DeathRagdoll.acceptsLocal(session, session, ticket, Stream.empty()))
            throw new AssertionError("没有对应遗体的有效票据仍须处理。");
        if (DeathRagdoll.acceptsLocal(null, session, ticket, Stream.empty())
                || DeathRagdoll.acceptsLocal(other, session, ticket, Stream.empty()))
            throw new AssertionError("清场后不得处理失效会话的票据。");
    }

    private static void checkHeadItemPose() {
        var head = new ModelPart(List.of(), Map.of());
        head.setPos(8, 16, -4);
        head.zRot = (float) Math.PI / 2;
        var stack = new PoseStack();
        LivingArmorCorpseRenderer.transformHeadItem(head, stack);
        var origin = stack.last().pose().transformPosition(new Vector3f());
        if (origin.distance(.75f, 1, -.25f) > 1e-5f) throw new AssertionError("头饰未随头部旋转和平移。");
    }

    public static void main(String[] args) throws Exception {
        checkLocalTicket();
        checkHeadItemPose();
        checkFrameMotion();
        checkDrift();
        checkInputGate();
        checkServerCorpseMatch();
        if (LivingArmorCorpseRenderer.zombieTint(Kind.ZOMBIE) != -1
                || LivingArmorCorpseRenderer.zombieTint(Kind.LOYAL_ZOMBIE) != 0xff3fff3f)
            throw new AssertionError("两种成年僵尸的遗体着色不符。");
        checkRig(RagdollRig.humanoid(1.8, true, true), 10, 1.8);
        checkRig(RagdollRig.humanoid(1.8, false, true), 10, 1.8);
        checkRig(RagdollRig.humanoid(1.8, false, false), 6, 1.8);
        checkRig(RagdollRig.ghast(true, 8), 22, 8);
        checkRig(RagdollRig.carrier(7), 35, 7);
        checkRig(RagdollRig.drone(2.5), 19, 2.5);
        checkRig(RagdollRig.slime(1, false), 1, 1);
        checkRig(RagdollRig.slime(2, false), 1, 2);
        checkRig(RagdollRig.slime(.5, true), 1, .5);
        checkRig(RagdollRig.ghast(false, 1.5), 19, 1.5);
        checkRig(RagdollRig.string(false, 1), 8, 1.8);
        checkRig(RagdollRig.string(true, 1), 12, 4.4);
        // 除正向外，覆盖现场躯干朝向偏离两个网络角度单位的情况。
        for (float yaw : new float[] {0, 2 * 360f / 256}) {
            checkGhastGrounding(RagdollRig.ghast(true, 8), 8, 12, yaw);
            checkGhastGrounding(RagdollRig.ghast(false, 1.5), 1.5, 2, yaw);
            checkGhastGrounding(RagdollRig.humanoid(1.8, true, true).floating(), 1.8, 2, yaw);
            checkGhastGrounding(RagdollRig.carrier(7), 7, 24, yaw);
            checkGhastGrounding(RagdollRig.drone(2.5), 2.5, 4, yaw);
            checkGhastGrounding(RagdollRig.slime(.5, true), .5, 2, yaw);
        }
        for (String asset : List.of("forest_ranger", "forest_ranger2", "forest_ranger3", "tower_ghast")) {
            checkPose(asset, Vec3.ZERO);
            checkPose(asset, new Vec3(.35, .25, 0));
            checkPose(asset, new Vec3(0, .3, .7));
        }
    }
}
