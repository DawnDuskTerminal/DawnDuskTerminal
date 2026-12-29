package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.client.animation.YsmEntityRenderer;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.util.RenderUtils;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.ysm.ForestRangerYsm;
import com.dawnduskterminal.modules.ysm.GoblinKnightYsm;
import com.dawnduskterminal.modules.ysm.TowerGhastYsm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

final class RangerDeathPoseTest {
    private static final float YAW = (float) Math.toRadians(15);
    private static final float LOOK = (float) Math.toRadians(51);

    static void check() throws Exception {
        checkLocalHandFallback();
        int appearance = 0;
        for (String asset : List.of("forest_ranger", "forest_ranger2", "forest_ranger3")) {
            checkModel(asset, appearance, RagdollSkeleton.FOREST_RANGER, ForestRangerYsm.appearance(appearance));
            appearance++;
        }
        for (int id = 0; id < 4; id++) {
            checkModel("goblin_knight", id, RagdollSkeleton.GOBLIN_KNIGHT, GoblinKnightYsm.appearance(id));
        }
    }

    private static void checkModel(String asset, int id, RagdollSkeleton skeleton, YsmModel binding) throws Exception {
        var model = DeathRagdollTest.model(asset);
        checkLegs(model, id, skeleton, binding);
        checkLocalHands(new AnimatedGeoModel(model.geoModel()), id, false, skeleton, binding);
        checkLocalHands(new AnimatedGeoModel(model.geoModel()), id, true, skeleton, binding);
        checkAttachments(model, id, skeleton);
    }

    private static RagdollRig rig(RagdollSkeleton skeleton) {
        return skeleton == RagdollSkeleton.GOBLIN_KNIGHT
                ? RagdollRig.goblinKnight()
                : RagdollRig.humanoid(1.8, true, true);
    }

    private static double height(RagdollRig rig) {
        var head = rig.parts.get(rig.names.get("head"));
        return head.y + head.half.y;
    }

    private static void prepare(PoseStack stack, AnimatedGeoModel model, AnimatedGeoBone bone) {
        var parent = bone.geoBone().parent();
        if (parent != null) prepare(stack, model, model.bones().get(parent.name()));
        RenderUtils.prepMatrixForBone(stack, bone);
    }

    private static void scale(PoseStack stack, RagdollSkeleton skeleton) {
        stack.translate(0, .01f, 0);
        float scale = skeleton == RagdollSkeleton.GOBLIN_KNIGHT ? GoblinKnightYsm.SCALE : RangerCorpseRenderer.SCALE;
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

    private static void checkLegs(AnimatedGeoModel live, int appearance, RagdollSkeleton skeleton, YsmModel binding) {
        var rig = rig(skeleton);
        var world = new FrostfleeeScene((bounds, out) -> {});
        var body = new DeathRagdoll(world, rig, height(rig), 165, Vec3.ZERO, Vec3.ZERO);
        var history = new RangerDeathPose(live, skeleton);
        if (history.local(appearance, rig, body, 0) != null) throw new AssertionError("无样本时不应启动本地过渡。");
        live.bones().get("UpperBody").setRotationY(YAW);
        if (!history.sample(Vec3.ZERO, 180, appearance, 0)) throw new AssertionError("未能采样上身转动姿态。");
        if (history.local(appearance, rig, body, 101) != null || history.local(appearance + 1, rig, body, 0) != null)
            throw new AssertionError("本地遗体采用了过期或外观不符的样本。");
        var sample = history.local(appearance, rig, body, 0);
        var model = body.skeleton(live, binding);
        var bind = new AnimatedGeoModel(live.geoModel());
        var start = new PoseStack();
        scale(start, skeleton);
        var end = new PoseStack();
        body.transform(Vec3.ZERO, end, 1);
        scale(end, skeleton);
        for (int ms : new int[] {0, 60, 120}) {
            body.updateTransition(sample, ms);
            var stack = new PoseStack();
            body.transform(Vec3.ZERO, stack, 1);
            scale(stack, skeleton);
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
        var skeleton = RagdollSkeleton.FOREST_RANGER;
        var live = DeathRagdollTest.model("forest_ranger");
        handPose(live, 1, true);
        var rig = rig(skeleton);
        var world = new FrostfleeeScene((bounds, out) -> {});
        var body = new DeathRagdoll(world, rig, height(rig), 180, Vec3.ZERO, Vec3.ZERO);
        var corpse = body.skeleton(live, ForestRangerYsm.MAIN);
        var restore = body.apply(corpse);
        var item = corpse.rightHandBones().getLast();
        if (item.getPositionY() != 0 || item.getScaleY() != 0) throw new AssertionError("无样本时应沿用原有的绑定位置和显隐状态。");
        restore.run();
        var history = new RangerDeathPose(live, skeleton);
        if (!history.sample(Vec3.ZERO, 180, 0, 0)) throw new AssertionError("未能采样手部回退姿态。");
        body.updateTransition(history.local(0, rig, body, 0), 0);
        var tower = body.skeleton(DeathRagdollTest.model("tower_ghast"), TowerGhastYsm.MAIN);
        restore = body.apply(tower);
        var other = tower.rightHandBones().getLast();
        if (other.getPositionY() != 0 || other.getScaleY() != 1) throw new AssertionError("其他模型的同名挂点不应采用游侠手部样本。");
        restore.run();
        body.pose.close();
    }

    private static void checkLocalHands(
            AnimatedGeoModel live, int appearance, boolean hidden, RagdollSkeleton skeleton, YsmModel binding) {
        var rig = rig(skeleton);
        var world = new FrostfleeeScene((bounds, out) -> {});
        var body = new DeathRagdoll(world, rig, height(rig), 180, Vec3.ZERO, Vec3.ZERO);
        var history = new RangerDeathPose(live, skeleton);
        handPose(live, 1, hidden);
        if (!history.sample(Vec3.ZERO, 180, appearance, 0)) throw new AssertionError("未能采样手部姿态。");
        var sample = history.local(appearance, rig, body, 0);
        body.updateTransition(sample, 0);
        live.bones().get("LeftHand").setHidden(hidden, false);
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

    private static void checkAttachments(AnimatedGeoModel live, int appearance, RagdollSkeleton skeleton) {
        var bind = RangerCorpseRenderer.bind(live.geoModel(), skeleton);
        var parts = new ArrayList<Part>();
        for (int i = 0; i < skeleton.size(); i++) {
            var bone = skeleton.bone(i);
            parts.add(new Part(bone.x(), bone.y() + .01f, bone.z(), new Quaternionf()));
        }
        var target = new Frame(skeleton, Vec3.ZERO, parts, UUID.randomUUID(), appearance, false);
        var history = new RangerDeathPose(live, skeleton);
        pose(live, 1);
        checkFallback(history.serverPose(target, 0), target, bind, live);
        if (!history.sample(Vec3.ZERO, 180, appearance, 0)) throw new AssertionError("未能采样手腕与头部姿态。");
        checkFallback(history.serverPose(target, 101), target, bind, live);
        var other = new Frame(skeleton, Vec3.ZERO, parts, target.source(), (appearance + 1) % 3, false);
        checkFallback(history.serverPose(other, 0), other, bind, live);
        var tower = new Frame(RagdollSkeleton.TOWER_GHAST, Vec3.ZERO, parts, target.source(), appearance, false);
        if (history.serverPose(tower, 0).frame() != tower) throw new AssertionError("其他骨架采用了当前样本。");
        var first = history.serverPose(target, 0).frame();
        // 保持主段朝向不变，移动实时物理目标；附属骨骼应相对于主段回到绑定姿态。
        for (int ms : new int[] {0, 60, 120}) {
            float alpha = ms / 120f;
            for (int i = 0; i < skeleton.size(); i++) {
                var part = first.parts().get(i);
                parts.set(i, new Part(part.x() + alpha, part.y(), part.z(), part.rotation()));
            }
            var rendered = history.serverPose(target, ms);
            pose(live, 1 - alpha);
            var expected = new PoseStack();
            expected.translate(alpha * alpha, 0, 0);
            scale(expected, skeleton);
            int checked = 0;
            for (var piece : bind.pieces()) {
                String name = piece.bone().getName();
                if (!List.of("AllHead", "Head", "LeftHand", "RightHand").contains(name)) continue;
                var actual = new PoseStack();
                if (!piece.apply(actual, rendered)) throw new AssertionError("可见骨骼未绘制：" + name);
                checked++;
                expected.pushPose();
                prepare(expected, live, live.bones().get(name));
                checkMatrix(name, actual.last().pose(), expected.last().pose());
                expected.popPose();
            }
            if (checked != 4) throw new AssertionError("缺少颈部、头部或手腕网格。");
            for (boolean left : new boolean[] {false, true}) {
                var actual = new PoseStack();
                var locator = left ? bind.leftHand() : bind.rightHand();
                expected.pushPose();
                var hand = left ? live.leftHandBones() : live.rightHandBones();
                if (!locator.apply(actual, rendered) || !YsmEntityRenderer.prepareHeldItemPose(expected, hand))
                    throw new AssertionError("可见挂点未绘制。");
                checkMatrix(
                        hand.getLast().getName(),
                        actual.last().pose(),
                        expected.last().pose());
                expected.popPose();
            }
        }

        var hidden = new RangerDeathPose(live, skeleton);
        live.rightHandBones().getLast().setScale(0, 0, 0);
        live.bones().get("LeftHand").setScale(0, 0, 0);
        if (!hidden.sample(Vec3.ZERO, 180, appearance, 0)) throw new AssertionError("隐藏持物不应导致整帧失效。");
        var start = hidden.serverPose(target, 0);
        if (bind.rightHand().apply(new PoseStack(), start) || bind.leftHand().apply(new PoseStack(), start))
            throw new AssertionError("交接首帧不应绘制隐藏的持物。");
    }

    private static void checkFallback(
            RangerDeathPose.ServerPose rendered,
            Frame target,
            RangerCorpseRenderer.BindModel bind,
            AnimatedGeoModel live) {
        var actual = new PoseStack();
        var expected = new PoseStack();
        scale(expected, target.skeleton());
        var neutral = new AnimatedGeoModel(live.geoModel());
        if (rendered.frame() != target
                || !bind.rightHand().apply(actual, rendered)
                || !YsmEntityRenderer.prepareHeldItemPose(expected, neutral.rightHandBones()))
            throw new AssertionError("无有效样本时未回退至物理姿态和绑定挂点。");
        checkMatrix("RightHandLocator", actual.last().pose(), expected.last().pose());
    }

    private static void checkMatrix(String name, Matrix4f actual, Matrix4f expected) {
        if (!expected.equals(actual, 1e-5f)) throw new AssertionError(name + " 的交接矩阵不符：" + actual + expected);
    }
}
