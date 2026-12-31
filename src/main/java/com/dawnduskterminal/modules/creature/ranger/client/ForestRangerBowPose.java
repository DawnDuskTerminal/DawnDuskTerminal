package com.dawnduskterminal.modules.creature.ranger.client;

import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.util.RenderUtils;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 在作者动画之后，将游侠左手握点对齐追踪弓的弦拉点，不移动右手或改变骨骼长度。 */
public final class ForestRangerBowPose {
    private static final float EPSILON = 0.00001F;

    private ForestRangerBowPose() {}

    /** 追踪弓三个 pulling 贴图中紧邻箭尾的弦像素分别为 (10, 10)、(10, 11)、(11, 12)。 */
    static Vector3f stringPoint(int useTicks) {
        int stage = useTicks >= 18 ? 2 : useTicks >= 13 ? 1 : 0;
        float x = stage == 2 ? 11.5F : 10.5F;
        return new Vector3f(x / 16.0F, 1.0F - (10.5F + stage) / 16.0F, 0.5F);
    }

    public static void align(AnimatedGeoModel model, Matrix4fc bowModelPose, int useTicks) {
        AnimatedGeoBone upper = model.bones().get("LeftArm");
        AnimatedGeoBone fore = model.bones().get("LeftForeArm");
        var hand = model.leftHandBones();
        int upperIndex = hand.indexOf(upper);
        if (upper == null || fore == null || upperIndex < 0 || hand.indexOf(fore) != upperIndex + 1) {
            return;
        }

        PoseStack parentPose = new PoseStack();
        for (int i = 0; i < upperIndex; i++) {
            RenderUtils.prepMatrixForBone(parentPose, hand.get(i));
        }
        Matrix4f parent = parentPose.last().pose();
        float determinant = parent.determinant();
        if (!Float.isFinite(determinant) || Math.abs(determinant) < EPSILON) {
            return;
        }
        Vector3f target = bowModelPose.transformPosition(stringPoint(useTicks));
        new Matrix4f(parent).invert().transformPosition(target);

        Vector3f shoulder = pivot(upper);
        PoseStack limbPose = new PoseStack();
        RenderUtils.prepMatrixForBone(limbPose, upper);
        Vector3f elbow = limbPose.last().pose().transformPosition(pivot(fore));
        PoseStack gripPose = new PoseStack();
        RenderUtils.prepMatrixForLocator(gripPose, hand.subList(upperIndex, hand.size()));
        Vector3f grip = gripPose.last().pose().transformPosition(new Vector3f());

        float upperLength = shoulder.distance(elbow);
        float foreLength = elbow.distance(grip);
        Vector3f direction = new Vector3f(target).sub(shoulder);
        float distance = direction.length();
        if (!target.isFinite()
                || !Float.isFinite(upperLength)
                || !Float.isFinite(foreLength)
                || !Float.isFinite(distance)
                || upperLength < EPSILON
                || foreLength < EPSILON
                || distance < EPSILON) {
            return;
        }
        direction.div(distance);
        // 中段少数帧的握点略超出臂长，但弦仍在手掌体积内；限制在臂长内，避免拉伸模型。
        distance =
                Math.clamp(distance, Math.abs(upperLength - foreLength) + EPSILON, upperLength + foreLength - EPSILON);
        target.set(shoulder).fma(distance, direction);
        float along = (upperLength * upperLength - foreLength * foreLength + distance * distance) / (2.0F * distance);
        float height = (float) Math.sqrt(Math.max(0.0F, upperLength * upperLength - along * along));
        Vector3f bend = new Vector3f(elbow).sub(shoulder);
        bend.fma(-bend.dot(direction), direction);
        if (bend.lengthSquared() < EPSILON * EPSILON) {
            bend.set(Math.abs(direction.z) < 0.9F ? new Vector3f(0, 0, 1) : new Vector3f(1, 0, 0));
            bend.fma(-bend.dot(direction), direction);
        }
        Vector3f goalElbow = new Vector3f(shoulder).fma(along, direction).fma(height, bend.normalize());

        Quaternionf upperSwing =
                new Quaternionf().rotationTo(new Vector3f(elbow).sub(shoulder), new Vector3f(goalElbow).sub(shoulder));
        Quaternionf upperRotation = rotation(upper).premul(upperSwing);
        Vector3f movedGrip = new Vector3f(grip).sub(shoulder).rotate(upperSwing).add(shoulder);
        Quaternionf foreSwing =
                new Quaternionf().rotationTo(movedGrip.sub(goalElbow), new Vector3f(target).sub(goalElbow));
        Quaternionf foreRotation = new Quaternionf(upperRotation)
                .conjugate()
                .mul(foreSwing)
                .mul(upperRotation)
                .mul(rotation(fore));
        setRotation(upper, upperRotation);
        setRotation(fore, foreRotation);
    }

    private static Vector3f pivot(AnimatedGeoBone bone) {
        return new Vector3f(
                        bone.getPivotX() - bone.getPositionX(),
                        bone.getPivotY() + bone.getPositionY(),
                        bone.getPivotZ() + bone.getPositionZ())
                .div(16.0F);
    }

    private static Quaternionf rotation(AnimatedGeoBone bone) {
        return new Quaternionf().rotationZYX(bone.getRotationZ(), bone.getRotationY(), bone.getRotationX());
    }

    private static void setRotation(AnimatedGeoBone bone, Quaternionf rotation) {
        rotation.normalize();
        // 与 RenderUtils 的 Rz * Ry * Rx 顺序一致；显式展开以避免混用欧拉角约定。
        float x = (float) Math.atan2(
                2.0F * (rotation.w * rotation.x + rotation.y * rotation.z),
                1.0F - 2.0F * (rotation.x * rotation.x + rotation.y * rotation.y));
        float y =
                (float) Math.asin(Math.clamp(2.0F * (rotation.w * rotation.y - rotation.z * rotation.x), -1.0F, 1.0F));
        float z = (float) Math.atan2(
                2.0F * (rotation.w * rotation.z + rotation.x * rotation.y),
                1.0F - 2.0F * (rotation.y * rotation.y + rotation.z * rotation.z));
        bone.setRotation(x, y, z);
    }
}
