package com.dawnduskterminal.geckolib3.core.controller;

import com.dawnduskterminal.client.animation.FrameMotion;
import com.dawnduskterminal.geckolib3.core.keyframe.BoneAnimationQueue;
import com.dawnduskterminal.geckolib3.core.keyframe.bone.TransitionKeyFrame;
import com.dawnduskterminal.geckolib3.core.processor.IBone;
import com.dawnduskterminal.molang.runtime.ExpressionEvaluator;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.IdentityHashMap;
import java.util.function.Supplier;

public class AnimationControllerContext {
    private double animTime;
    private FrameMotion.Input eventMotion;
    private AnimationController<?> timelineController;
    private SoundDelivery soundDelivery = SoundDelivery.NONE;
    private IdentityHashMap<BoneAnimationQueue, Vector3f> feedback;
    private IdentityHashMap<IBone, Vector3fc> eventPivots;

    public enum SoundDelivery { NONE, BOUNDARY, CURRENT }

    public void setSoundDelivery(SoundDelivery delivery) {
        soundDelivery = delivery;
    }

    // 补算期间仍须依次求值参数。最近跨越的末帧只交付匿名声音与粒子。
    public boolean canDeliverEffect(boolean anonymous) {
        return timelineController != null && (soundDelivery == SoundDelivery.CURRENT
                || soundDelivery == SoundDelivery.BOUNDARY && anonymous);
    }

    public void playSound(String name, String id, boolean replay, float volume, float pitch) {
        if (canDeliverEffect(id.equals("0"))) {
            timelineController.playSound(animTime * 20, name, id, replay, volume, pitch);
        }
    }

    // 仅在交付时间轴指令时可用，骨骼取样与过渡初始化不得触发副作用。
    public AnimationController<?> timelineController() {
        return timelineController;
    }

    public void setTimelineController(AnimationController<?> controller) {
        timelineController = controller;
    }

    public FrameMotion.Input eventMotion() {
        return eventMotion;
    }

    public void setEventMotion(FrameMotion.Input eventMotion) {
        this.eventMotion = eventMotion;
    }

    // 只有循环时间轴会捕获运动。周期不超过一刻时，同一帧内可能需要连续交付多份物理输入。
    @Nullable
    public FrameMotion.Input shortLoopMotion() {
        return eventMotion != null && timelineController != null && timelineController.currentAnimation.animationLength <= 1
                ? eventMotion : null;
    }

    // 指令组内不提交骨骼姿态，父层插值和上一圈反馈也保持不变。仅复用此期间的坐标。
    @Nullable
    public Vector3fc eventPivot(IBone bone, Supplier<Vector3f> compute) {
        if (shortLoopMotion() == null) return compute.get();
        if (eventPivots == null) eventPivots = new IdentityHashMap<>();
        Vector3fc pivot = eventPivots.get(bone);
        if (pivot == null) {
            pivot = compute.get();
            if (pivot != null) eventPivots.put(bone, pivot);
        }
        return pivot;
    }

    static boolean canSampleFeedback(BoneAnimationQueue queue) {
        var frames = queue.animation.rotationKeyFrames;
        return frames.size() == 1 && frames.getFirst() instanceof TransitionKeyFrame frame && frame.canSampleFeedback();
    }

    // 每个重叠队列只保留上一帧的前层合计和本层取样。整帧提交值还可能包含后层，不能据此反推。
    static final class LayerRotation {
        final Vector3f base = new Vector3f();
        final Vector3f local = new Vector3f();
        double time;
        long segment;

        boolean matches(FrameMotion.Input event, double now, long currentSegment) {
            if (segment != currentSegment || !(time < now) || event.seekTime() < time || event.seekTime() > now) return false;
            // 积压事件的比例可能属于更早的帧区间。只允许比例转换为 float 时产生的舍入误差。
            float fraction = event.frameFraction();
            double expected = time + (now - time) * fraction;
            return Math.abs(expected - event.seekTime()) <= Math.ulp(fraction) * (now - time) + Math.ulp(now);
        }

        // 并行层逐轴相加。跨越正负半周时只对前层取最短弧，不插值本层反馈。
        private static float interpolate(float from, float to, float fraction) {
            if (fraction == 1) return to;
            double delta = (double) to - from;
            if (Math.abs(delta) > (float) Math.PI) delta = Math.IEEEremainder(delta, 2 * Math.PI);
            return (float) (from + fraction * delta);
        }
    }

    @Nullable
    public Vector3f pivotRotation(IBone bone) {
        var motion = shortLoopMotion();
        if (motion == null || !timelineController.getName().startsWith("parallel_")) return null;
        var queue = timelineController.boneQueue(bone.getName());
        if (queue == null) return null;
        if (queue.animation != null && !queue.animation.rotationKeyFrames.isEmpty()) {
            if (!canSampleFeedback(queue)) return null;
            if (feedback == null) feedback = new IdentityHashMap<>();
            feedback.putIfAbsent(queue, null);
            var local = feedback.get(queue);
            var base = queue.topLevelSnapshot.cachedPointData;
            var initial = bone.getInitialSnapshot();
            var previous = timelineController.previousRotation(queue, motion);
            Vector3f rotation;
            if (previous != null) {
                float fraction = motion.frameFraction();
                rotation = new Vector3f(
                        LayerRotation.interpolate(previous.base.x, base.rotationValueX, fraction),
                        LayerRotation.interpolate(previous.base.y, base.rotationValueY, fraction),
                        LayerRotation.interpolate(previous.base.z, base.rotationValueZ, fraction));
                if (local == null) local = previous.local;
            } else {
                // 无配对时沿用原语义：首圈读取已提交姿态，后续各圈使用当前帧的前层旋转。
                if (local == null) return null;
                rotation = new Vector3f(base.rotationValueX, base.rotationValueY, base.rotationValueZ);
            }
            return rotation.add(local).add(initial.rotationValueX, initial.rotationValueY, initial.rotationValueZ);
        }
        // 前层已求值但尚未提交。仅插值本层不覆盖的旋转，不重复求值前层表达式。
        var pose = queue.topLevelSnapshot;
        if (!pose.isCurrentlyRunningRotationAnimation) return null;
        return new Vector3f(bone.getRotationX(), bone.getRotationY(), bone.getRotationZ())
                .lerp(new Vector3f(pose.rotationValueX, pose.rotationValueY, pose.rotationValueZ), motion.frameFraction());
    }

    public void captureLoopFeedback(ExpressionEvaluator<?> evaluator) {
        if (feedback == null) return;
        // 只保留本层上一圈的结果。下一次读取的事件时刻决定前层旋转。
        feedback.replaceAll((queue, previous) -> queue.animation.rotationKeyFrames.getFirst().getLerpPoint(evaluator, 0));
    }

    public void setAnimTime(double animTime) {
        // 执行器在每组指令前设置时间。同刻事件或连续两圈的同一关键帧也须重新取样。
        if (eventPivots != null) eventPivots.clear();
        this.animTime = animTime;
    }

    public double animTime() {
        return animTime;
    }
}
