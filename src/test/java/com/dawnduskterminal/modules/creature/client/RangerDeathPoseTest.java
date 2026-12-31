package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.client.animation.YsmEntityRenderer;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.util.RenderUtils;
import com.dawnduskterminal.modules.ysm.ForestRangerYsm;
import com.dawnduskterminal.modules.ysm.GoblinKnightYsm;
import com.dawnduskterminal.modules.ysm.TowerGhastYsm;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.UUID;

final class RangerDeathPoseTest {
    private static final float YAW = (float) Math.toRadians(15);
    private static final float LOOK = (float) Math.toRadians(51);

    static void check() throws Exception {
        checkHandoff();
        checkLocalHandFallback();
        checkScale(RagdollKind.FOREST_RANGER, "forest_ranger");
        checkScale(RagdollKind.GOBLIN_KNIGHT, "goblin_knight");
        int appearance = 0;
        for (String asset : List.of("forest_ranger", "forest_ranger2", "forest_ranger3")) {
            var model = DeathRagdollTest.model(asset);
            checkLegs(model, appearance, RagdollSkeleton.FOREST_RANGER);
            checkLocalHands(new AnimatedGeoModel(model.geoModel()), appearance, false, RagdollSkeleton.FOREST_RANGER);
            checkLocalHands(new AnimatedGeoModel(model.geoModel()), appearance, true, RagdollSkeleton.FOREST_RANGER);
            appearance++;
        }
        var knight = RangerPoseHistory.rangerRig(RagdollKind.GOBLIN_KNIGHT);
        if (knight != RagdollSkeleton.GOBLIN_KNIGHT) throw new AssertionError("哥布林骑士未使用专属骨架。");
        var model = DeathRagdollTest.model("goblin_knight");
        for (int id = 0; id < 4; id++) {
            checkLegs(new AnimatedGeoModel(model.geoModel()), id, knight);
            checkLocalHands(new AnimatedGeoModel(model.geoModel()), id, false, knight);
            checkLocalHands(new AnimatedGeoModel(model.geoModel()), id, true, knight);
        }
    }

    private static void checkHandoff() throws Exception {
        var id = UUID.randomUUID();
        var skeleton = RagdollSkeleton.FOREST_RANGER;
        var old = DeathRagdollTest.model("forest_ranger");
        RangerPoseHistory.live(id, old, skeleton);
        var model = new AnimatedGeoModel(old.geoModel());
        var first = RangerPoseHistory.live(id, model, skeleton);
        if (!first.sample(Vec3.ZERO, 180, 0, 0)) throw new AssertionError("未能采样游侠活体姿态。");
        if (RangerPoseHistory.live(id, model, skeleton) != first) throw new AssertionError("同一模型丢失了活体样本。");
        first.observeDeath(10, 0);
        if (first.rejectLocal(0, Vec3.ZERO, 12) || !first.rejectLocal(1, Vec3.ZERO, 12))
            throw new AssertionError("只有匹配外观的活体姿态才可交接。");
        model.head().setRotationY(YAW);
        if (!first.sample(Vec3.ZERO, 180, 0, 20)) throw new AssertionError("未能重新采样游侠姿态。");
        first.observeDeath(30, 0);
        model.head().setRotationY(Float.NaN);
        if (first.sample(Vec3.ZERO, 180, 0, 40)) throw new AssertionError("非有限旋转应使采样失败。");
        if (first.rejectLocal(0, Vec3.ZERO, 180) || !first.rejectLocal(0, Vec3.ZERO, 181))
            throw new AssertionError("采样失败不应改变死亡观察时确定的遗体交接期限。");
        if (RangerPoseHistory.takeLive(id) != first || RangerPoseHistory.takeLive(id) != null)
            throw new AssertionError("同一份活体样本只能交接一次。");
        model.head().setRotationY(YAW);
        var next = RangerPoseHistory.live(id, model, skeleton);
        if (next == first || RangerPoseHistory.live(id, new AnimatedGeoModel(model.geoModel()), skeleton) == next)
            throw new AssertionError("新的活体或模型不应沿用旧样本。");
        RangerPoseHistory.clear();
        if (RangerPoseHistory.takeLive(id) != null) throw new AssertionError("卸载后不应保留活体样本。");
    }

    private static void prepare(PoseStack stack, AnimatedGeoModel model, AnimatedGeoBone bone) {
        var parent = bone.geoBone().parent();
        if (parent != null) prepare(stack, model, model.bones().get(parent.name()));
        RenderUtils.prepMatrixForBone(stack, bone);
    }

    private static void scale(PoseStack stack, float scale) {
        stack.translate(0, .01f, 0);
        stack.scale(scale, scale, scale);
    }

    private static Vector3f pivot(PoseStack stack, AnimatedGeoModel model, String name) {
        var bone = model.bones().get(name);
        stack.pushPose();
        prepare(stack, model, bone);
        RenderUtils.translateToPivotPoint(stack, bone);
        var point = stack.last().pose().getTranslation(new Vector3f());
        stack.popPose();
        return point;
    }

    private static void checkScale(RagdollKind kind, String asset) throws Exception {
        var skeleton = RangerPoseHistory.rangerRig(kind);
        var base = RagdollRig.rangerRig(kind, 1);
        var live = DeathRagdollTest.model(asset);
        var binding = kind == RagdollKind.GOBLIN_KNIGHT ? GoblinKnightYsm.MAIN : ForestRangerYsm.MAIN;
        for (float size : new float[] {.5f, 1, 2}) {
            var rig = RagdollRig.rangerRig(kind, size);
            for (var part : rig.parts) {
                var original = base.parts.get(part.index);
                if (!part.half.equals(original.half.scale(size))
                        || !part.bind.equals(original.bind.scale(size))
                        || part.x != original.x * size
                        || part.y != original.y * size
                        || part.z != original.z * size) throw new AssertionError(asset + " 的刚体缩放错误。");
            }
            for (int i = 0; i < base.joints.size(); i++) {
                if (!rig.joints.get(i).anchor.equals(base.joints.get(i).anchor.scale(size)))
                    throw new AssertionError(asset + " 的关节位置错误：" + i);
            }
            checkLegs(new AnimatedGeoModel(live.geoModel()), 0, skeleton, size);
            var body = body(skeleton, 180, size);
            var history = new RangerPoseHistory(live, skeleton);
            live.bones().get("UpperBody").setRotationX(.23f);
            handPose(live, 1, false);
            if (!history.sample(Vec3.ZERO, 180, 0, 0)) throw new AssertionError("未能采样缩放后的姿态。");
            body.updateTransition(body.localSample(history, 0, 0), 0);
            var corpse = body.skeleton(live, binding);
            var actual = new PoseStack();
            body.transform(Vec3.ZERO, actual, 1);
            scale(actual, YsmEntityRenderer.modelScale(binding.scale(), size, true));
            var restore = body.apply(corpse);
            var expected = new PoseStack();
            scale(expected, binding.scale() * size);
            if (!YsmEntityRenderer.prepareHeldItemPose(actual, corpse.rightHandBones())
                    || !YsmEntityRenderer.prepareHeldItemPose(expected, live.rightHandBones()))
                throw new AssertionError("缩放后持物不可见。");
            checkMatrix(asset + size, actual.last().pose(), expected.last().pose());
            restore.run();
            body.pose.close();
        }
    }

    private static DeathRagdoll body(RagdollSkeleton skeleton, float yaw, float size) {
        boolean knight = skeleton == RagdollSkeleton.GOBLIN_KNIGHT;
        var rig = RagdollRig.rangerRig(knight ? RagdollKind.GOBLIN_KNIGHT : RagdollKind.FOREST_RANGER, size);
        var head = rig.parts.get(rig.names.get("head"));
        var world = new FrostfleeeScene((bounds, out) -> {});
        return new DeathRagdoll(world, rig, knight ? head.y + head.half.y : 1.8 * size, yaw, Vec3.ZERO, Vec3.ZERO);
    }

    private static void checkLegs(AnimatedGeoModel live, int appearance, RagdollSkeleton skeleton) {
        checkLegs(live, appearance, skeleton, 1);
    }

    private static void checkLegs(AnimatedGeoModel live, int appearance, RagdollSkeleton skeleton, float size) {
        var body = body(skeleton, 165, size);
        var history = new RangerPoseHistory(live, skeleton);
        if (body.localSample(history, appearance, 0) != null) throw new AssertionError("无样本时不应启动本地过渡。");
        if (!history.sample(body.center().add(3, 0, 0), 180, appearance, 0)
                || body.localSample(history, appearance, 100) == null)
            throw new AssertionError("相距恰好三格且经过 100 毫秒的本地样本应当有效。");
        if (!history.sample(body.center().add(3.001, 0, 0), 180, appearance, 0)
                || body.localSample(history, appearance, 0) != null) throw new AssertionError("相距超过三格的本地样本应当失效。");
        live.bones().get("UpperBody").setRotationY(YAW);
        if (!history.sample(Vec3.ZERO, 180, appearance, 0)) throw new AssertionError("未能采样上身转动姿态。");
        if (body.localSample(history, appearance, 101) != null || body.localSample(history, appearance + 1, 0) != null)
            throw new AssertionError("本地遗体采用了过期或外观不符的样本。");
        var sample = body.localSample(history, appearance, 0);
        boolean knight = skeleton == RagdollSkeleton.GOBLIN_KNIGHT;
        var binding = knight ? GoblinKnightYsm.appearance(appearance) : ForestRangerYsm.appearance(appearance);
        var model = body.skeleton(live, binding);
        var bind = new AnimatedGeoModel(live.geoModel());
        var start = new PoseStack();
        scale(start, binding.scale() * size);
        var end = new PoseStack();
        body.transform(Vec3.ZERO, end, 1);
        scale(end, binding.scale());
        for (int ms : new int[] {0, 60, 120}) {
            body.updateTransition(sample, ms);
            var stack = new PoseStack();
            body.transform(Vec3.ZERO, stack, 1);
            scale(stack, binding.scale());
            var restore = body.apply(model);
            float alpha = ms / 120f;
            for (String side : List.of("Left", "Right")) {
                // 躯干在两端均偏航 15°，故髋部的局部平移衰减等同于世界坐标线性插值。
                String thigh = side + "Leg", shin = side + "LowerLeg";
                var startHip = pivot(start, live, thigh);
                var hip = startHip.lerp(pivot(end, bind, thigh), alpha, new Vector3f());
                var knee = pivot(start, live, shin)
                        .sub(startHip)
                        .rotateY(YAW * alpha)
                        .add(hip);
                float error =
                        Math.max(hip.distance(pivot(stack, model, thigh)), knee.distance(pivot(stack, model, shin)));
                if (!(error < 1e-5f)) throw new AssertionError(thigh + " 在 " + ms + " 毫秒时的髋膝偏差为 " + error);
            }
            restore.run();
            for (var bone : model.bones().values()) {
                var rotation = bone.getRotation().get(new Vector3f());
                if (bone.getPosition().lengthSquared() != 0
                        || !rotation.equals(bone.geoBone().rotation()))
                    throw new AssertionError("未恢复骨骼变换：" + bone.getName());
            }
        }
    }

    private static void pose(AnimatedGeoModel model, float weight) {
        model.bones().get("AllHead").setRotationY(-.2f + LOOK * (1 - weight));
        model.bones().get("MHead").setRotationY(.1f * weight);
        model.head().setRotationY((LOOK - .1f) * weight);
        for (String side : List.of("Left", "Right")) {
            float sign = side.equals("Left") ? -1 : 1;
            var wrist = model.bones().get(side + "Hand");
            wrist.setRotationX(sign * .39f * weight);
            wrist.setPosition(0, sign * weight, 0);
            if (sign < 0) wrist.setScaleY(1 - .2f * weight);
            var locator = model.bones().get(side + "HandLocator");
            locator.setRotationZ(sign * .7f * weight);
            locator.setPosition(weight, 0, -sign * weight);
            float size = 1 + .5f * weight;
            locator.setScale(size, sign > 0 ? size : 1, size);
        }
    }

    private static void handPose(AnimatedGeoModel model, float weight, boolean hidden) {
        pose(model, weight);
        // use_mainhand:eat 的原件将右手挂点沿 Y 轴下移一个像素。
        model.rightHandBones().getLast().setPosition(0, -weight, 0);
        if (hidden) {
            float size = 1 - weight;
            model.rightHandBones().getLast().setScale(size, size, size);
            model.bones().get("LeftHand").setScale(size, size, size);
        }
    }

    private static void checkLocalHandFallback() throws Exception {
        var live = DeathRagdollTest.model("forest_ranger");
        handPose(live, 1, true);
        var rig = RagdollRig.humanoid(1.8, true, true);
        var world = new FrostfleeeScene((bounds, out) -> {});
        var body = new DeathRagdoll(world, rig, 1.8, 180, Vec3.ZERO, Vec3.ZERO);
        var corpse = body.skeleton(live, ForestRangerYsm.MAIN);
        var restore = body.apply(corpse);
        var item = corpse.rightHandBones().getLast();
        if (item.getPositionY() != 0 || item.getScaleY() != 0) throw new AssertionError("无样本时应沿用原有的绑定位置和显隐状态。");
        restore.run();
        var history = new RangerPoseHistory(live, RagdollSkeleton.FOREST_RANGER);
        if (!history.sample(Vec3.ZERO, 180, 0, 0)) throw new AssertionError("未能采样手部回退姿态。");
        var original = body.localSample(history, 0, 0);
        body.updateTransition(original, 0);
        live.head().setRotationY(Float.NaN);
        if (history.sample(new Vec3(1, 0, 0), 90, 0, 50)) throw new AssertionError("非有限旋转不应通过采样。");
        var retained = body.localSample(history, 0, 100);
        if (retained == null || !original.root().equals(retained.root())) throw new AssertionError("无效采样覆盖了遗体的有效姿态。");
        if (body.localSample(history, 0, 101) != null) throw new AssertionError("无效采样延长了姿态有效期。");
        var tower = body.skeleton(DeathRagdollTest.model("tower_ghast"), TowerGhastYsm.MAIN);
        restore = body.apply(tower);
        var other = tower.rightHandBones().getLast();
        if (other.getPositionY() != 0 || other.getScaleY() != 1) throw new AssertionError("其他模型的同名挂点不应采用游侠手部样本。");
        restore.run();
        body.pose.close();
    }

    private static void checkLocalHands(
            AnimatedGeoModel live, int appearance, boolean hidden, RagdollSkeleton skeleton) {
        boolean knight = skeleton == RagdollSkeleton.GOBLIN_KNIGHT;
        var body = body(skeleton, 180, 1);
        var history = new RangerPoseHistory(live, skeleton);
        handPose(live, 1, hidden);
        if (!history.sample(Vec3.ZERO, 180, appearance, 0)) throw new AssertionError("未能采样手部姿态。");
        var sample = body.localSample(history, appearance, 0);
        body.updateTransition(sample, 0);
        live.bones().get("LeftHand").setHidden(hidden, false);
        var binding = knight ? GoblinKnightYsm.appearance(appearance) : ForestRangerYsm.appearance(appearance);
        var corpse = body.skeleton(live, binding);
        handPose(live, 0, false);
        var expected = new AnimatedGeoModel(live.geoModel());
        for (int ms : new int[] {0, 60, 119, 120, 150}) {
            body.updateTransition(sample, ms);
            body.transform(Vec3.ZERO, new PoseStack(), 1);
            var restore = body.apply(corpse);
            float weight = Math.max(0, 1 - ms / 120f);
            handPose(expected, weight, hidden);
            float y = corpse.rightHandBones().getLast().getPositionY();
            if (Math.abs(y + weight) > 1e-6f) throw new AssertionError("本地进食挂点在 " + ms + " 毫秒时的位移错误：" + y);
            for (String side : List.of("Left", "Right")) {
                String name = side + "Hand";
                var actual = new PoseStack();
                var reference = new PoseStack();
                prepare(actual, corpse, corpse.bones().get(name));
                prepare(reference, expected, expected.bones().get(name));
                checkMatrix(name + ms, actual.last().pose(), reference.last().pose());
                actual.setIdentity();
                reference.setIdentity();
                var hand = side.equals("Left") ? corpse.leftHandBones() : corpse.rightHandBones();
                var target = side.equals("Left") ? expected.leftHandBones() : expected.rightHandBones();
                boolean visible = YsmEntityRenderer.prepareHeldItemPose(actual, hand);
                if (visible != YsmEntityRenderer.prepareHeldItemPose(reference, target))
                    throw new AssertionError(name + " 在 " + ms + " 毫秒时的持物可见性错误。");
                if (visible)
                    checkMatrix(
                            name + "Locator" + ms,
                            actual.last().pose(),
                            reference.last().pose());
            }
            restore.run();
            if (corpse.bones().get("LeftHand").isHidden() != hidden
                    || live.rightHandBones().getLast().getPositionY() != 0)
                throw new AssertionError("本地过渡改写了显隐标记或活体挂点。");
            for (String name : List.of("LeftHand", "RightHand", "LeftHandLocator", "RightHandLocator")) {
                var bone = corpse.bones().get(name);
                if (bone.getPosition().lengthSquared() != 0
                        || bone.getRotation().lengthSquared() != 0
                        || !bone.getScale().equals(1, 1, 1)) throw new AssertionError("本地过渡未还原手部绑定：" + name);
            }
        }
        body.pose.close();
    }

    private static void checkMatrix(String name, Matrix4f actual, Matrix4f expected) {
        if (!expected.equals(actual, 1e-5f)) throw new AssertionError(name + " 的交接矩阵不符：" + actual + expected);
    }
}
