package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.client.animation.YsmEntityRenderer;
import com.dawnduskterminal.client.animation.YsmEntityRendererTest;
import com.dawnduskterminal.client.animation.YsmPacksTest;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Converter;
import com.dawnduskterminal.geckolib3.geo.raw.tree.RawGeometryTree;
import com.dawnduskterminal.geckolib3.geo.render.GeoBuilder;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend.Kind;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.creature.network.RagdollClients.Finished;
import com.dawnduskterminal.modules.ysm.ForestRangerYsm;
import com.dawnduskterminal.modules.ysm.GhasbigailYsm;
import com.dawnduskterminal.modules.ysm.GhastEliteYsm;
import com.dawnduskterminal.modules.ysm.GhastFruityYsm;
import com.dawnduskterminal.modules.ysm.GhayelliupiterYsm;
import com.dawnduskterminal.modules.ysm.GoblinKnightYsm;
import com.dawnduskterminal.modules.ysm.TestGhast592Ysm;
import com.dawnduskterminal.modules.ysm.TowerGhastYsm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

public final class DeathRagdollTest {
    private static DeathRagdoll simulate(Vec3 v) {
        var world = new FrostfleeeScene((bounds, out) -> out.accept(new AABB(-100, -1, -100, 100, 0, 100)));
        return new DeathRagdoll(world, RagdollRig.humanoid(1.8, true, true), 1.8, 0, Vec3.ZERO, v);
    }

    private static YsmModel binding(String asset) {
        return switch (asset) {
            case "tower_ghast" -> TowerGhastYsm.MAIN;
            case "test_ghast_592" -> TestGhast592Ysm.MAIN;
            case "goblin_knight" -> GoblinKnightYsm.MAIN;
            case "forest_ranger" -> ForestRangerYsm.MAIN;
            case "forest_ranger2" -> ForestRangerYsm.appearance(1);
            case "forest_ranger3" -> ForestRangerYsm.appearance(2);
            default -> throw new IllegalArgumentException(asset);
        };
    }

    static AnimatedGeoModel model(String asset) throws Exception {
        return model(binding(asset).geometry());
    }

    private static AnimatedGeoModel model(ResourceLocation file) throws Exception {
        var path = Path.of("src/main/resources/assets/dawnduskterminal").resolve(file.getPath());
        var geometry = GeoBuilder.getGeoBuilder()
                .constructGeoModel(RawGeometryTree.parseHierarchy(Converter.fromJsonString(Files.readString(path))));
        return new AnimatedGeoModel(geometry);
    }

    private static void checkCorpseFaces() throws Exception {
        var visible = new ArrayList<String>();
        for (var binding :
                List.of(GhastFruityYsm.MAIN, GhastEliteYsm.MAIN, GhasbigailYsm.MAIN, GhayelliupiterYsm.MAIN)) {
            var files = binding == GhastFruityYsm.MAIN
                    ? List.of(binding.geometry(), GhastFruityYsm.HELD_BLOCK)
                    : List.of(binding.geometry());
            for (var file : files) {
                for (boolean attacking : new boolean[] {false, true}) {
                    var live = model(file);
                    // 换包后首次载入的默认几何未执行表情控制。旧模型则可能仍在攻击。
                    var annoyed = live.bones().get("annoyed");
                    if (annoyed != null) annoyed.setHidden(attacking);
                    var root = live.topLevelBones().getFirst();
                    root.setHidden(true, false);
                    root.setCubesHidden(true);
                    root.setScaleY(.6f);
                    var body = simulate(Vec3.ZERO);
                    var corpse = body.skeleton(live, binding);
                    for (var name : binding.hiddenBones()) {
                        if (!corpse.bones().get(name).isHidden()) visible.add(file + ":" + attacking + ":" + name);
                        if (live.bones().get(name).isHidden() != (attacking && name.equals("annoyed")))
                            throw new AssertionError("遗体改写了活体表情：" + name);
                    }
                    var copy = corpse.bones().get(root.getName());
                    if (!copy.isHidden()
                            || copy.childBonesAreHiddenToo()
                            || !copy.cubesAreHidden()
                            || copy.getScaleY() != .6f) throw new AssertionError("遗体丢失了其他骨骼的显隐或缩放：" + file);
                    body.pose.close();
                }
            }
        }
        if (!visible.isEmpty()) throw new AssertionError("本地遗体未隐藏默认表情或特效：" + visible);
    }

    private static void checkPose(String asset, Vec3 velocity) throws Exception {
        var binding = binding(asset);
        var live = model(binding.geometry());
        var body = simulate(velocity);
        if (binding == TestGhast592Ysm.MAIN) {
            var corpse = body.skeleton(live, binding);
            var bones = corpse.bones();
            if (bones.get("Allbody").getScaleY() != 1
                    || bones.get("LeftEyelid").getScaleY() != 0
                    || bones.get("RightEyelid").getScaleY() != 0
                    || bones.get("ear3").getScaleY() != 1.5F
                    || bones.get("sleeveL3").getRotationX() < .7F
                    || bones.get("sleeveR3").getRotationX() < .7F) throw new AssertionError("测试恶魂592遗体应保持原尺寸、闭眼和袖带下垂。");
        }
        if (binding == TowerGhastYsm.MAIN) {
            var skeleton = RagdollSkeleton.TOWER_GHAST;
            live.bones().get("AllBody").setScale(0, 0, 0);
            var corpse = body.skeleton(live, binding);
            if (corpse.bones().get("AllBody").getScaleY() != 1) throw new AssertionError("死亡动画隐藏了人形遗体。");
            for (var rootBone : corpse.topLevelBones()) {
                if (rootBone.isHidden() == rootBone.getName().equals("Root"))
                    throw new AssertionError("测试恶魂根节点的可见性错误：" + rootBone.getName());
            }
            for (int i = 0; i < skeleton.size(); i++) {
                String bone = skeleton.bone(i).bone();
                if (!live.bones().containsKey(bone.isEmpty() ? "UpperBody" : bone))
                    throw new AssertionError("测试恶魂缺少绑定骨骼：" + bone);
            }
        }
        float elbow = 0, knee = 0, spread = 0;
        Vector3f settled = null;
        for (int tick = 0; tick < 200; tick++) {
            live.bones().get("LeftArm").setPositionY(tick + 1);
            var model = body.skeleton(live, binding);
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
        if (island.bodies.length != count || island.joints.length != count - 1) throw new AssertionError("骨架拓扑异常");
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

    private static void checkSleepingSupportRemoval(boolean terrainSupport) {
        var floor = new AABB(-4, -1, -4, 12, 0, 4);
        var support = new AABB(-.5, 0, -.5, .5, 1, .5);
        var blocks = new ArrayList<>(List.of(floor));
        if (terrainSupport) blocks.add(support);
        try (var scene = new FrostfleeeScene((bounds, out) -> {
            for (var block : blocks) if (bounds.intersects(block)) out.accept(block);
        })) {
            var lower = terrainSupport
                    ? null
                    : new DeathRagdoll(scene, RagdollRig.slime(1, false), 1, 0, Vec3.ZERO, Vec3.ZERO);
            var upper = new DeathRagdoll(scene, RagdollRig.slime(1, false), 1, 0, new Vec3(0, 1.01, 0), Vec3.ZERO);
            var distant = new DeathRagdoll(scene, RagdollRig.slime(1, false), 1, 0, new Vec3(8, 0, 0), Vec3.ZERO);
            for (int tick = 0; tick < 60; tick++) scene.step();
            double y = upper.pose.position(0).y;
            if (!distant.pose.sleeping()
                    || !upper.pose.sleeping()
                    || (lower != null && !lower.pose.sleeping())
                    || !(Math.abs(y - 1.5) < .02)) {
                throw new AssertionError("移除支撑前所有遗体均应休眠，上层中心高度为：" + y);
            }

            if (lower == null) blocks.remove(support);
            else lower.pose.close();
            // 覆盖一次完整的地形探测周期，并为唤醒后的下落留出三个游戏刻。
            for (int tick = 0; tick < 8; tick++) {
                scene.step();
                if (!distant.pose.sleeping()) throw new AssertionError("移除支撑不应唤醒远处的遗体。");
            }
            double after = upper.pose.position(0).y;
            if (upper.pose.failed() || upper.pose.sleeping() || !(after < y - .1)) {
                String removed = terrainSupport ? "地形" : "下层遗体";
                throw new AssertionError("移除" + removed + "后，上层遗体未恢复下落：" + y + " → " + after);
            }
        }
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

    private static double rotationError(Quaternionf rotation) {
        Vector3f angles = DeathRagdoll.localAngles(rotation);
        Quaternionf rendered = new Quaternionf().rotateZYX(angles.z, angles.y, angles.x);
        Quaternionf delta = new Quaternionf(rotation).invert().mul(rendered);
        return Math.toDegrees(2 * Math.atan2(Math.hypot(delta.x, Math.hypot(delta.y, delta.z)), Math.abs(delta.w)));
    }

    private static void checkLocalHandoff() {
        // 实机记录的是子段相对于父段的旋转，不能直接比较回绕前后的欧拉角。
        double sword = rotationError(new Quaternionf(.7842356f, -.61179996f, -.044996683f, .09300933f));
        double turn = rotationError(new Quaternionf(-.14999214f, -.40121692f, -.066780806f, .901148f));
        double wrap = rotationError(new Quaternionf(.18958244f, -.11112337f, .02160019f, .9753171f));
        double rootY = RagdollRig.humanoid(1.8, true, true).parts.getFirst().y;
        float bindY = RagdollSkeleton.FOREST_RANGER.bone(0).y();
        var center = new Vector3f(0, bindY + .01f, 0);
        double height = RangerDeathPose.localRoot(center, new Quaternionf(), rootY).y - rootY;
        if (!(sword < .0001 && turn < .0001 && wrap < .0001 && Math.abs(height) < 1e-6))
            throw new AssertionError("交接误差：挥剑=" + sword + "，转身=" + turn + "，跨界=" + wrap + "，高度=" + height);

        for (float pitch : new float[] {0, 1.5707963f, -1.5707963f, 1.5708f, -1.5708f, 2.4f}) {
            var rotation = new Quaternionf().rotateZYX(-3.13f, pitch, 3.16f);
            if (!(rotationError(rotation) < .0001 && rotationError(rotation.mul(-1)) < .0001))
                throw new AssertionError("俯仰角回写错误：" + pitch);
        }
        if (!DeathRagdoll.localAngles(new Quaternionf(0, 0, 0, 0)).isFinite()
                || !DeathRagdoll.localAngles(new Quaternionf(Float.NaN, 0, 0, 1))
                        .isFinite()) {
            throw new AssertionError("无效旋转产生了非有限角度。");
        }

        // 倾斜时，绑定中心和渲染偏移均须沿躯干的局部轴换算，不能沿世界竖轴补偿。
        var tilt = new Quaternionf().rotateZYX(.5f, -.1f, .4f);
        var origin = new Vector3f(.2f, -.3f, .1f);
        var tiltedCenter = new Vector3f(0, bindY, 0).rotate(tilt).add(origin);
        var root = RangerDeathPose.localRoot(tiltedCenter, tilt, rootY);
        var rendered = root.add(new Vec3(new Vector3f(0, .01f - (float) rootY, 0).rotate(tilt)));
        if (!(rendered.distanceTo(new Vec3(origin)) < 1e-6)) throw new AssertionError("倾斜躯干的根位置错误。");
    }

    private static void checkServerHandoff() throws Exception {
        var live = model("forest_ranger");
        var other = new AnimatedGeoModel(live.geoModel());
        live.head().setRotationY(.5f);
        var history = new RangerDeathPose(live, RagdollSkeleton.FOREST_RANGER);
        var origin = new Vec3(4, -60, 7);
        var position = origin.add(.2, 0, .1);
        var stack = new PoseStack();
        if (history.hold(live, position, 0, 0, stack)) throw new AssertionError("无样本时不应保留姿态。");
        if (!history.sample(origin, 90, 0, 0)) throw new AssertionError("未能采样游侠活体姿态。");
        history.observeDeath(101, 0);
        if (history.hold(live, position, 0, 101, stack)) throw new AssertionError("过期样本不应进入等待。");
        if (!history.sample(origin, 90, 0, 200)) throw new AssertionError("未能更新活体姿态。");
        history.observeDeath(300, 0);
        if (history.hold(other, position, 0, 300, stack)
                || history.hold(live, position, 1, 300, stack)
                || history.hold(live, origin.add(3.01, 0, 0), 0, 300, stack))
            throw new AssertionError("等待姿态与当前模型、外观或位置不符。");
        for (long now : new long[] {300, 350, 450}) {
            history.observeDeath(now, 0);
            stack.pushPose();
            if (!history.hold(live, position, 0, now, stack)) throw new AssertionError("等待期间未保留活体姿态。");
            var point = stack.last().pose().transformPosition(new Vector3f(0, 1, 1));
            if (!(point.distance(.8f, 1, -.1f) < 1e-6 && live.head().getRotationY() == .5f))
                throw new AssertionError("等待期间的根变换或头部姿态错误。");
            stack.popPose();
        }
        var skeleton = RagdollSkeleton.FOREST_RANGER;
        var parts = Collections.nCopies(skeleton.size(), new Part(0, 0, 0, new Quaternionf()));
        var physics = new Frame(skeleton, origin, parts, UUID.randomUUID(), 0, false);
        history.beginBlend(physics, 450);
        var start = history.blend(physics, 0);
        var head = start.part(Segment.HEAD).rotation().transform(new Vector3f(0, 0, 1));
        if (!(head.distance((float) Math.cos(.5), 0, (float) -Math.sin(.5)) < 1e-6))
            throw new AssertionError("等待期间丢失了头部交接样本。");
        var middle = history.blend(physics, .5f);
        if (!(Math.abs(middle.part(Segment.TORSO).y() - (skeleton.bone(0).y() + .01f) / 2) < 1e-6))
            throw new AssertionError("交接后躯干未向物理姿态过渡。");
        if (history.hold(live, position, 0, 451, stack)) throw new AssertionError("重复观察死亡延长了等待时间。");
    }

    private static Quaternionf turn(float degrees) {
        return new Quaternionf().rotationZ((float) Math.toRadians(degrees));
    }

    private static void checkTurn(Quaternionfc actual, float degrees) {
        var delta = turn(degrees).invert().mul(actual);
        if (!(Math.abs(Math.abs(delta.w) - 1) < 1e-5f && new Vector3f(delta.x, delta.y, delta.z).length() < 1e-5f))
            throw new AssertionError("交接旋转与预期不符：" + degrees + "°，实际值为 " + actual);
    }

    private static void checkLocalArc() {
        var body = simulate(Vec3.ZERO);
        var torso = ((FrostfleeeScene) body.world).world.get(0).bodies[0];
        var before = turn(179);
        var after = turn(181);
        torso.rotation(0, 0, before.z, before.w);
        body.snapshot();
        torso.rotation(0, 0, after.z, after.w);
        // 首次绘制时物理刻已跨过半周。取样分数不同，选取的方向也应不同。
        body.transform(Vec3.ZERO, new PoseStack(), .25f);
        var forward = body.rotationArc(0, new Quaternionf());
        body.transform(Vec3.ZERO, new PoseStack(), .75f);
        var reverse = body.rotationArc(0, new Quaternionf());
        checkTurn(forward.blend(after, 0), 0);
        checkTurn(forward.blend(after, .75f), 135.75f);
        checkTurn(reverse.blend(before, .5f), -90.5f);
        checkTurn(forward.blend(before, .5f), 89.5f);
        checkTurn(forward.blend(new Quaternionf(after).mul(-1), .75f), 135.75f);
        checkTurn(forward.blend(turn(184), 1), 184);
        for (int sign : new int[] {-1, 1}) {
            var half = new Quaternionf(0, 0, sign, 0);
            var arc = new RangerDeathPose.RotationArc(new Quaternionf().mul(-sign), half);
            checkTurn(arc.blend(half, .5f), 90);
            checkTurn(arc.blend(after, .5f), 90.5f);
        }
        var same = new RangerDeathPose.RotationArc(before, before);
        checkTurn(same.blend(new Quaternionf(before).mul(-1), .5f), 179);
        checkTurn(same.blend(turn(179.001f), .5f), 179.0005f);
    }

    private static void checkServerArc() throws Exception {
        var history = new RangerDeathPose(model("forest_ranger"), RagdollSkeleton.FOREST_RANGER);
        if (!history.sample(Vec3.ZERO, 180, 0, 0)) throw new AssertionError("未能采样游侠活体姿态。");
        var skeleton = RagdollSkeleton.FOREST_RANGER;
        var target = turn(179);
        var parts = new ArrayList<>(Collections.nCopies(skeleton.size(), new Part(0, 0, 0, target)));
        var left = turn(-179);
        parts.set(skeleton.index(Segment.LEFT_ARM), new Part(0, 0, 0, left));
        var physics = new Frame(skeleton, Vec3.ZERO, parts, UUID.randomUUID(), 0, false);
        history.beginBlend(physics, 0);
        checkTurn(history.blend(physics, 0).part(Segment.RIGHT_ARM).rotation(), 0);
        target.set(turn(181)).mul(-1);
        left.set(turn(-181));
        for (int i = 0; i < 2; i++) {
            var middle = history.blend(physics, .5f);
            checkTurn(middle.part(Segment.RIGHT_ARM).rotation(), 90.5f);
            checkTurn(middle.part(Segment.LEFT_ARM).rotation(), -90.5f);
        }
        if (!target.equals(turn(181).mul(-1))) throw new AssertionError("交接改写了同步目标。");
        target.set(turn(178));
        checkTurn(history.blend(physics, .75f).part(Segment.RIGHT_ARM).rotation(), 133.5f);
        target.set(turn(182));
        checkTurn(history.blend(physics, 1).part(Segment.RIGHT_ARM).rotation(), 182);

        // 物理目标自身越过半周，每帧前进 10°，并交替使用同一旋转的两种四元数表示。
        target.set(turn(0));
        history.beginBlend(physics, 0);
        for (int frame = 0; frame <= 30; frame++) {
            float degrees = frame * 10;
            target.set(turn(degrees)).mul(frame % 2 == 0 ? 1 : -1);
            var rendered = history.serverPose(physics, 4L * frame).frame();
            checkTurn(rendered.part(Segment.RIGHT_ARM).rotation(), degrees * (frame / 30f));
        }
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

    private static void checkHeldBlockPose(float scale, float centerX, float centerY, float topX) {
        var stack = new PoseStack();
        stack.translate(3, 5, 7);
        stack.mulPose(Axis.YP.rotationDegrees(90));
        stack.scale(scale, scale, scale);
        GhastFruityRenderer.applyHeldBlockPose(stack);
        var pose = stack.last().pose();
        var center = pose.transformPosition(new Vector3f(.5f));
        var top = pose.transformPosition(new Vector3f(.5f, 1, .5f));
        if (center.distance(centerX, centerY, 7) > 1e-5f || top.distance(topX, centerY, 7) > 1e-5f) {
            throw new AssertionError("持块的中心或顶面未随本体变换：" + center + " / " + top);
        }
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

    private static void checkDragRange() {
        var drag = new RagdollDragClient.Drag();
        var eye = new Vec3(100, 64, -8);
        var look = new Vec3(1, 0, 0);
        var pose = new Frame(
                RagdollSkeleton.FOREST_RANGER,
                eye.add(1, 1.5, 0),
                List.of(new Part(0, 0, 0, new Quaternionf()), new Part(1, -1.5f, 0, new Quaternionf())),
                UUID.randomUUID(),
                0,
                false);
        if (!drag.begin(pose, eye, look)) throw new AssertionError("应能抓住视线上的第二段。");
        Vec3 boundary = eye.subtract(10, 0, 0);
        if (!drag.heartbeat(pose, boundary) || !drag.inRange(pose, boundary))
            throw new AssertionError("眼睛距选中段质心 12 格时应保持心跳和高亮。");
        Vec3 beyond = boundary.subtract(.01, 0, 0);
        if (drag.inRange(pose, beyond)) throw new AssertionError("插值帧中超距的分段不得高亮。");
        if (!drag.heartbeat(pose, boundary)) throw new AssertionError("显示插值不得改变最新同步帧的续期判定。");
        if (drag.heartbeat(pose, beyond)) throw new AssertionError("眼睛距选中段质心超过 12 格后不得续发心跳。");
        if (drag.inRange(pose, beyond) || drag.inRange(pose, eye)) throw new AssertionError("超距后不得保留高亮。");
        if (drag.heartbeat(pose, eye) || drag.begin(pose, eye, look)) throw new AssertionError("持续按住使用键靠近时不得自动重抓。");
        drag.release();
        if (!drag.begin(pose, eye, look) || !drag.heartbeat(pose, eye) || !drag.inRange(pose, eye))
            throw new AssertionError("松开并重新按下使用键后应能重抓。");
        if (drag.heartbeat(null, eye) || drag.begin(pose, eye, look)) throw new AssertionError("失去跟踪后不得自动重抓。");
    }

    public static void main(String[] args) throws Exception {
        checkDragRange();
        YsmPacksTest.checkHeldBlockGeometry();
        checkCorpseFaces();
        YsmEntityRendererTest.checkDeathRotation();
        RangerDeathPoseTest.check();
        checkLocalHandoff();
        checkServerHandoff();
        checkLocalArc();
        checkServerArc();
        checkLocalTicket();
        checkHeadItemPose();
        checkHeldBlockPose(YsmEntityRenderer.modelScale(1, .5f, false), 2.375f, 4.875f, 2.125f);
        checkHeldBlockPose(YsmEntityRenderer.modelScale(1, 1, false), 1.75f, 4.75f, 1.25f);
        checkHeldBlockPose(YsmEntityRenderer.modelScale(1, 2, false), .5f, 4.5f, -.5f);
        checkHeldBlockPose(YsmEntityRenderer.modelScale(.7f, 2, false), 1.25f, 4.65f, .55f);
        checkHeldBlockPose(YsmEntityRenderer.modelScale(1, 2, true), 1.75f, 4.75f, 1.25f);
        checkFrameMotion();
        checkDrift();
        checkInputGate();
        checkServerCorpseMatch();
        if (LivingArmorCorpseRenderer.zombieTint(Kind.ZOMBIE) != -1
                || LivingArmorCorpseRenderer.zombieTint(Kind.LOYAL_ZOMBIE) != 0xff3fff3f)
            throw new AssertionError("两种成年僵尸的遗体着色不符。");
        checkRig(RagdollRig.humanoid(1.8, true, true), 10, 1.8);
        var knight = RagdollRig.goblinKnight();
        var head = knight.parts.get(knight.names.get("head"));
        checkRig(knight, 10, head.y + head.half.y);
        checkRig(RagdollRig.humanoid(1.8, false, true), 10, 1.8);
        checkRig(RagdollRig.humanoid(1.8, false, false), 6, 1.8);
        checkRig(RagdollRig.ghast(true, 8), 22, 8);
        checkRig(RagdollRig.carrier(7), 35, 7);
        checkRig(RagdollRig.drone(2.5), 19, 2.5);
        checkRig(RagdollRig.slime(1, false), 1, 1);
        checkRig(RagdollRig.slime(2, false), 1, 2);
        checkRig(RagdollRig.slime(.5, true), 1, .5);
        checkRig(RagdollRig.ghast(false, 1.5), 19, 1.5);
        // 除正向外，覆盖现场躯干朝向偏离两个网络角度单位的情况。
        for (float yaw : new float[] {0, 2 * 360f / 256}) {
            checkGhastGrounding(RagdollRig.ghast(true, 8), 8, 12, yaw);
            checkGhastGrounding(RagdollRig.ghast(false, 1.5), 1.5, 2, yaw);
            checkGhastGrounding(RagdollRig.humanoid(1.8, true, true).floating(), 1.8, 2, yaw);
            checkGhastGrounding(RagdollRig.carrier(7), 7, 24, yaw);
            checkGhastGrounding(RagdollRig.drone(2.5), 2.5, 4, yaw);
            checkGhastGrounding(RagdollRig.slime(.5, true), .5, 2, yaw);
        }
        for (String asset :
                List.of("forest_ranger", "forest_ranger2", "forest_ranger3", "tower_ghast", "test_ghast_592")) {
            checkPose(asset, Vec3.ZERO);
            checkPose(asset, new Vec3(.35, .25, 0));
            checkPose(asset, new Vec3(0, .3, .7));
        }
        checkSleepingSupportRemoval(true);
        checkSleepingSupportRemoval(false);
    }
}
