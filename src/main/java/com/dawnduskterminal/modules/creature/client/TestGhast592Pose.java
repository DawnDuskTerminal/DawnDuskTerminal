package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.client.animation.FrameMotion;
import com.dawnduskterminal.geckolib3.core.builder.Animation;
import com.dawnduskterminal.geckolib3.core.keyframe.BoneAnimation;
import com.dawnduskterminal.geckolib3.file.AnimationFile;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;

import java.util.List;
import java.util.Set;

/** 仅借用高塔恶魂的漂浮、移动、眨眼和视线。耳部姿态由新模型自身的 pre_parallel0 提供。 */
public final class TestGhast592Pose {
    private static final Set<String> BODY = Set.of(
            "Root",
            "MAllBody",
            "Allbody",
            "UpBody",
            "Head",
            "LeftArm",
            "RightArm",
            "LeftForeArm",
            "RightForeArm",
            "LeftHand",
            "RightHand",
            "LeftLeg",
            "RightLeg",
            "LeftLowerLeg",
            "RightLowerLeg");
    private static final Set<String> BLINK = Set.of("LeftEyeBrow", "RightEyeBrow", "LeftEyelid", "RightEyelid");

    private static final Set<String> GAZE = Set.of("LeftEyesBase", "RightEyesBase");

    private TestGhast592Pose() {}

    /** 共享解析后的曲线，不改动原包缓存，也不引入原包的服饰、形态开关与附加物理。 */
    public static void inherit(AnimationFile target, AnimationFile source) {
        for (String name : List.of("idle", "walk", "pre_parallel1", "parallel0")) {
            var allowed = switch (name) {
                case "pre_parallel1" -> BLINK;
                case "parallel0" -> GAZE;
                default -> BODY;
            };
            Animation clip = source.getAnimation(name);
            if (clip == null || target.getAnimation(name) != null) continue;
            var channels = new ReferenceArrayList<BoneAnimation>();
            for (var bone : clip.boneAnimations) {
                String mapped = switch (bone.boneName) {
                    case "AllBody" -> "Allbody";
                    case "LeftEyebrow" -> "LeftEyeBrow";
                    case "RightEyebrow" -> "RightEyeBrow";
                    default -> bone.boneName;
                };
                if (allowed.contains(mapped)) {
                    channels.add(new BoneAnimation(
                            mapped, bone.rotationKeyFrames, bone.positionKeyFrames, bone.scaleKeyFrames));
                }
            }
            target.putAnimation(
                    name, new Animation(name, clip.animationLength, clip.loop, channels, new ReferenceArrayList<>()));
        }
    }

    /** 原包通过专用的 molang 骨骼更新 walk 使用的前进方向。新骨架没有该骨骼。 */
    public static double forward(FrameMotion motion) {
        double yaw = Math.toRadians(motion.bodyYaw());
        var delta = motion.delta();
        return delta.z * Math.cos(yaw) - delta.x * Math.sin(yaw) < 0 ? -1 : 1;
    }

    public static void fit(AnimatedGeoModel model) {
        // 新模型的左右上臂初始角分别为 −30° 与 30°，原动作以 −20° 与 20° 为基准。
        float correction = (float) Math.toRadians(10);
        if (model.leftArm() != null)
            model.leftArm().setRotationZ(model.leftArm().getRotationZ() + correction);
        if (model.rightArm() != null)
            model.rightArm().setRotationZ(model.rightArm().getRotationZ() - correction);
        var bones = model.bones();
        gaze(bones.get("LeftEyesBase"));
        gaze(bones.get("RightEyesBase"));
        blink(bones.get("LeftEyelid"), bones.get("LeftEyeBrow"));
        blink(bones.get("RightEyelid"), bones.get("RightEyeBrow"));
    }

    private static void gaze(AnimatedGeoBone eye) {
        if (eye == null) return;
        // 眼白与虹膜等高。随俯仰收窄虹膜，保留视线一侧的边缘，正视时恢复原尺寸。
        float y = Math.clamp(eye.getPositionY(), -0.125F, 0.125F);
        float shrink = Math.abs(y) / 0.625F;
        eye.setScaleY(1 - shrink);
        eye.setPositionY(y + 0.55F * shrink);
        eye.setPositionX(Math.clamp(eye.getPositionX(), -0.25F, 0.25F));
    }

    static void bindCorpse(AnimatedGeoModel model) {
        var bones = model.bones();
        // 遗体只绑定一次，保留耳朵与袖带的静止姿态，不再推进活体动画。
        for (String side : List.of("Left", "Right")) {
            boolean left = side.equals("Left");
            var ear = bones.get(left ? "ear3" : "ear6");
            if (ear == null) continue;
            ear.setRotationZ(ear.geoBone().rotation().z + (float) Math.toRadians(left ? -22.5 : 22.5));
            ear.setScale(.7F, 1.5F, 1);
            if (!left) ear.setPositionY(-.025F);
            var lid = bones.get(side + "Eyelid");
            var brow = bones.get(side + "EyeBrow");
            if (lid == null || brow == null) continue;
            lid.setScaleY(0);
            lid.setPositionY(.25F);
            brow.setPositionY(-1.25F);
            blink(lid, brow);
        }
        new TestGhast592Ribbons(model).update(new FrameMotion(), 0, 1);
    }

    private static void blink(AnimatedGeoBone lid, AnimatedGeoBone brow) {
        if (lid == null || brow == null) return;
        // 眼球随父骨眼睑收合。限制样条过冲，避免闭眼期间眼球倒置或眉毛越过闭合线。
        lid.setScaleY(Math.clamp(lid.getScaleY(), 0, 1));
        float closure = Math.clamp(-brow.getPositionY() / 1.25F, 0, 1);
        float travel = brow.getPivotY() - (lid.getPivotY() + 0.25F);
        brow.setPositionY(-closure * travel);
    }
}
