package com.dawnduskterminal.modules.creature.ranger.client;

import com.dawnduskterminal.client.animation.YsmEntityRenderer;
import com.dawnduskterminal.geckolib3.core.builder.Animation;
import com.dawnduskterminal.geckolib3.core.keyframe.bone.BoneKeyFrame;
import com.dawnduskterminal.geckolib3.core.molang.MolangParser;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Converter;
import com.dawnduskterminal.geckolib3.geo.raw.tree.RawGeometryTree;
import com.dawnduskterminal.geckolib3.geo.render.GeoBuilder;
import com.dawnduskterminal.geckolib3.geo.render.built.GeoModel;
import com.dawnduskterminal.geckolib3.util.RenderUtils;
import com.dawnduskterminal.geckolib3.util.json.JsonAnimationUtils;
import com.dawnduskterminal.modules.ysm.ForestRangerYsm;
import com.dawnduskterminal.molang.runtime.ExpressionEvaluator;
import com.dawnduskterminal.molang.runtime.binding.ObjectBinding;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.block.model.ItemTransform;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import javax.imageio.ImageIO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 使用真实游侠资源检查左手接触点；不启动客户端，不能替代画面验收。 */
public final class ForestRangerBowPoseTest {
    // 追踪弓继承原版 item/bow 的第三人称右手变换；生产代码直接读取当前物品模型。
    private static final ItemTransform BOW_TRANSFORM =
            new ItemTransform(new Vector3f(-80, 260, -40), new Vector3f(-1, -2, 2.5F).div(16), new Vector3f(0.9F));
    private static final float TOLERANCE = 0.0001F;

    private ForestRangerBowPoseTest() {}

    public static void main(String[] args) throws Exception {
        Path assets = Path.of(args[0]);
        GeoModel geometry = GeoBuilder.getGeoBuilder()
                .constructGeoModel(RawGeometryTree.parseHierarchy(Converter.fromJsonString(Files.readString(
                        assets.resolve(ForestRangerYsm.MAIN.geometry().getPath())))));
        JsonObject animations = JsonParser.parseString(Files.readString(assets.resolve(ForestRangerYsm.ARM.getPath())))
                .getAsJsonObject();
        float worstBefore = 0;
        float worstAfter = 0;
        int cases = 0;
        for (float yaw : new float[] {-60, 0, 60}) {
            for (float pitch : new float[] {-60, 0, 60}) {
                Animation bow = animation(animations, yaw, pitch);
                for (int useTicks = 0; useTicks <= 30; useTicks++) {
                    for (float scale : new float[] {0.7F, 1.0F}) {
                        AnimatedGeoModel model = pose(geometry, bow, Math.max(0, useTicks - 2), scale);
                        Map<String, float[]> before = snapshot(model);
                        Matrix4f bowPose = bowPose(model);
                        Vector3f target = bowPose.transformPosition(ForestRangerBowPose.stringPoint(useTicks));
                        float upperLength = point(model, "LeftArm").distance(point(model, "LeftForeArm"));
                        float foreLength = point(model, "LeftForeArm").distance(point(model, "LeftHandLocator"));
                        worstBefore = Math.max(worstBefore, target.distance(point(model, "LeftHandLocator")));
                        ForestRangerBowPose.align(model, bowPose, useTicks);
                        float error = target.distance(point(model, "LeftHandLocator"));
                        worstAfter = Math.max(worstAfter, error);
                        float reachGap =
                                Math.max(0, point(model, "LeftArm").distance(target) - upperLength - foreLength);
                        expect(
                                error < reachGap + TOLERANCE,
                                "左手未到达弦拉点或最近可达点：yaw=" + yaw + ", pitch=" + pitch + ", tick=" + useTicks + ", error="
                                        + error + ", reachGap=" + reachGap);
                        // 不可达帧的剩余误差必须落在原件手掌的体积内，不伸长手臂。
                        expect(error < 0.05F * scale, "弦拉点不得离开手掌范围");
                        expect(touchesPalm(model, target), "弦拉点必须落在实际手掌网格内");
                        expect(
                                Math.abs(upperLength - point(model, "LeftArm").distance(point(model, "LeftForeArm")))
                                        < TOLERANCE,
                                "不得拉伸上臂");
                        expect(
                                Math.abs(foreLength
                                                - point(model, "LeftForeArm").distance(point(model, "LeftHandLocator")))
                                        < TOLERANCE,
                                "不得拉伸前臂");
                        Map<String, float[]> after = snapshot(model);
                        before.forEach((name, values) -> {
                            if (!name.equals("LeftArm") && !name.equals("LeftForeArm")) {
                                expect(Arrays.equals(values, after.get(name)), "不得改动骨骼：" + name);
                            }
                        });
                        expect(bowPose.equals(bowPose(model), TOLERANCE), "右手和弓的位置不得变化");
                        // 同一帧重复调用不得累积误差。
                        ForestRangerBowPose.align(model, bowPose, useTicks);
                        expect(
                                Math.abs(error - target.distance(point(model, "LeftHandLocator"))) < TOLERANCE,
                                "重复求解不得漂移");
                        cases++;
                    }
                }
            }
        }
        expect(worstBefore > 0.1F, "真实资源必须复现修复前的明显间距");
        edgeCases(geometry, animation(animations, 0, 0));
        textureAnchors();
        System.out.println("ForestRangerBowPose checks passed: cases=" + cases + ", max gap before=" + worstBefore
                + ", max gap after=" + worstAfter);
    }

    private static void textureAnchors() throws Exception {
        for (int stage = 0; stage < 3; stage++) {
            String path = "/assets/twilightforest/textures/item/seeker_bow_pulling_" + stage + ".png";
            try (var input = ForestRangerBowPoseTest.class.getResourceAsStream(path)) {
                expect(input != null, "缺少追踪弓贴图：" + path);
                var image = ImageIO.read(input);
                expect(image.getWidth() == 16 && image.getHeight() == 16, "追踪弓贴图尺寸已改变");
                int x = stage == 2 ? 11 : 10;
                expect(image.getRGB(x, 10 + stage) == 0xFF444444, "接触点必须位于箭尾旁的弓弦像素");
            }
        }
        expect(ForestRangerBowPose.stringPoint(12).x == 10.5F / 16, "12 tick 仍为第一档");
        expect(ForestRangerBowPose.stringPoint(13).y == 1 - 11.5F / 16, "13 tick 切换第二档");
        expect(ForestRangerBowPose.stringPoint(17).y == 1 - 11.5F / 16, "17 tick 仍为第二档");
        expect(ForestRangerBowPose.stringPoint(18).x == 11.5F / 16, "18 tick 切换第三档");
    }

    private static void edgeCases(GeoModel geometry, Animation bow) {
        AnimatedGeoModel model = pose(geometry, bow, 18, 1);
        ForestRangerBowPose.align(model, new Matrix4f().translation(100, 100, 100), 20);
        model.bones()
                .values()
                .forEach(bone -> expect(
                        Float.isFinite(bone.getRotationX())
                                && Float.isFinite(bone.getRotationY())
                                && Float.isFinite(bone.getRotationZ()),
                        "不可达目标不得产生非有限旋转"));
        model = pose(geometry, bow, 18, 1);
        model.bones().get("Root").setScaleX(0);
        Map<String, float[]> before = snapshot(model);
        ForestRangerBowPose.align(model, new Matrix4f(), 20);
        Map<String, float[]> after = snapshot(model);
        before.forEach((name, values) -> expect(Arrays.equals(values, after.get(name)), "退化变换应保留原动画"));
        expect(!YsmEntityRenderer.prepareHeldItemPose(new PoseStack(), List.of()), "缺失挂点不得绘制物品");
    }

    private static Animation animation(JsonObject root, float yaw, float pitch) throws Exception {
        ObjectBinding ysm = name -> switch (name) {
            case "head_yaw" -> (double) yaw;
            case "head_pitch" -> (double) pitch;
            default -> 0.0;
        };
        return JsonAnimationUtils.deserializeJsonToAnimation(
                JsonAnimationUtils.getAnimation(root, "use_mainhand:bow"), new MolangParser(Map.of("ysm", ysm)));
    }

    private static AnimatedGeoModel pose(GeoModel geometry, Animation animation, double tick, float scale) {
        AnimatedGeoModel model = new AnimatedGeoModel(geometry);
        for (var track : animation.boneAnimations) {
            AnimatedGeoBone bone = model.bones().get(track.boneName);
            if (bone == null) {
                continue;
            }
            if (!track.rotationKeyFrames.isEmpty()) {
                Vector3f value = sample(track.rotationKeyFrames, tick);
                bone.setRotation(
                        bone.getRotationX() + value.x, bone.getRotationY() + value.y, bone.getRotationZ() + value.z);
            }
            if (!track.scaleKeyFrames.isEmpty()) {
                Vector3f value = sample(track.scaleKeyFrames, tick);
                bone.setScaleX(value.x);
                bone.setScaleY(value.y);
                bone.setScaleZ(value.z);
            }
        }
        AnimatedGeoBone root = model.bones().get("Root");
        root.setRotation(0.1F, 0.4F, -0.1F);
        root.setPositionY(2);
        root.setScaleX(scale);
        root.setScaleY(scale);
        root.setScaleZ(scale);
        return model;
    }

    private static Vector3f sample(List<BoneKeyFrame> frames, double tick) {
        BoneKeyFrame frame = frames.getLast();
        for (int i = 1; i < frames.size(); i++) {
            if (frames.get(i).getStartTick() > tick) {
                frame = frames.get(i - 1);
                break;
            }
        }
        double percent =
                frame.getTotalTick() == 0 ? 1 : Math.min((tick - frame.getStartTick()) / frame.getTotalTick(), 1);
        return frame.getLerpPoint(ExpressionEvaluator.evaluator(), percent);
    }

    private static Matrix4f bowPose(AnimatedGeoModel model) {
        PoseStack pose = new PoseStack();
        expect(YsmEntityRenderer.prepareHeldItemPose(pose, model.rightHandBones()), "右手挂点必须可见");
        BOW_TRANSFORM.apply(false, pose);
        pose.translate(-0.5F, -0.5F, -0.5F);
        return new Matrix4f(pose.last().pose());
    }

    private static Vector3f point(AnimatedGeoModel model, String name) {
        PoseStack pose = new PoseStack();
        for (AnimatedGeoBone bone : model.leftHandBones()) {
            if (bone.getName().equals(name)) {
                RenderUtils.translateMatrixToBone(pose, bone);
                RenderUtils.translateToPivotPoint(pose, bone);
                return pose.last().pose().transformPosition(new Vector3f());
            }
            RenderUtils.prepMatrixForBone(pose, bone);
        }
        throw new AssertionError("缺少骨骼：" + name);
    }

    private static boolean touchesPalm(AnimatedGeoModel model, Vector3f target) {
        PoseStack pose = new PoseStack();
        for (AnimatedGeoBone bone : model.leftHandBones()) {
            RenderUtils.prepMatrixForBone(pose, bone);
            if (bone.getName().equals("LeftHand")) {
                Vector3f local = new Matrix4f(pose.last().pose()).invert().transformPosition(new Vector3f(target));
                var mesh = bone.geoBone().cubes();
                Vector3f start = mesh.position(0);
                Vector3f end =
                        new Vector3f(start).add(mesh.dx(0)).add(mesh.dy(0)).add(mesh.dz(0));
                Vector3f min = new Vector3f(start).min(end);
                Vector3f max = new Vector3f(start).max(end);
                return local.x >= min.x - TOLERANCE
                        && local.x <= max.x + TOLERANCE
                        && local.y >= min.y - TOLERANCE
                        && local.y <= max.y + TOLERANCE
                        && local.z >= min.z - TOLERANCE
                        && local.z <= max.z + TOLERANCE;
            }
        }
        throw new AssertionError("缺少左手网格");
    }

    private static Map<String, float[]> snapshot(AnimatedGeoModel model) {
        Map<String, float[]> result = new HashMap<>();
        model.bones()
                .forEach((name, bone) -> result.put(name, new float[] {
                    bone.getRotationX(), bone.getRotationY(), bone.getRotationZ(),
                    bone.getPositionX(), bone.getPositionY(), bone.getPositionZ(),
                    bone.getScaleX(), bone.getScaleY(), bone.getScaleZ()
                }));
        return result;
    }

    private static void expect(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
