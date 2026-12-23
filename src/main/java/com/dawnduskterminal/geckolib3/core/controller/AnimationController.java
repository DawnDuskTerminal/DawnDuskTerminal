/*
 * Copyright (c) 2020.
 * Author: Bernie G. (Gecko)
 */

package com.dawnduskterminal.geckolib3.core.controller;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.FrameMotion;
import com.dawnduskterminal.geckolib3.core.AnimatableEntity;
import com.dawnduskterminal.geckolib3.core.AnimationState;
import com.dawnduskterminal.geckolib3.core.PlayState;
import com.dawnduskterminal.geckolib3.core.builder.Animation;
import com.dawnduskterminal.geckolib3.core.builder.AnimationBuilder;
import com.dawnduskterminal.geckolib3.core.builder.ILoopType;
import com.dawnduskterminal.geckolib3.core.event.InstructionKeyFrameExecutor;
import com.dawnduskterminal.geckolib3.core.event.ParticleKeyFrameEvent;
import com.dawnduskterminal.geckolib3.core.event.SoundKeyframeEvent;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.core.keyframe.*;
import com.dawnduskterminal.geckolib3.core.keyframe.bone.BoneKeyFrame;
import com.dawnduskterminal.geckolib3.core.keyframe.bone.EasingType;
import com.dawnduskterminal.geckolib3.core.molang.context.AnimationContext;
import com.dawnduskterminal.geckolib3.core.snapshot.BoneSnapshot;
import com.dawnduskterminal.geckolib3.core.snapshot.BoneTopLevelSnapshot;
import com.dawnduskterminal.molang.runtime.AssignableVariable;
import com.dawnduskterminal.molang.runtime.ExpressionEvaluator;
import com.mojang.datafixers.util.Pair;
import it.unimi.dsi.fastutil.objects.Object2ReferenceOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.IdentityHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

public class AnimationController<T extends AnimatableEntity<?>> {
    /**
     * 动画控制器名称
     */
    private final String name;
    private final Object2ReferenceOpenHashMap<String, BoneAnimationQueue> boneAnimationQueues = new Object2ReferenceOpenHashMap<>();
    private final ReferenceArrayList<BoneAnimationQueue> activeBoneAnimationQueues = new ReferenceArrayList<>();
    private InstructionKeyFrameExecutor instructionKeyFrameExecutor;
    private IdentityHashMap<BoneAnimationQueue, AnimationControllerContext.LayerRotation> layerRotations;
    /**
     * 在动画之间过渡需要多长时间
     */
    public double transitionLengthTicks;
    public boolean isJustStarting = false;
    public double tickOffset;
    public double animationSpeed = 1D;
    /**
     * 默认情况下，动画将使用关键帧的 EasingType <br>
     * 复写此数值将用于全局
     */
    public EasingType easingType = EasingType.LINEAR;
    /**
     * 实体对象
     */
    protected final T animatable;
    /**
     * 动画谓词，每次触发前都会调用一次
     */
    protected IAnimationPredicate<T> animationPredicate;
    protected AnimationState animationState = AnimationState.STOPPED;
    protected Queue<Pair<ILoopType, Animation>> animationQueue = new LinkedList<>();
    protected Animation currentAnimation;
    protected ILoopType currentAnimationLoop;
    protected AnimationBuilder currentAnimationBuilder = new AnimationBuilder();
    public boolean shouldResetTick = false;
    protected boolean justStartedTransition = false;
    protected boolean needsAnimationReload = false;
    /**
     * 播放声音关键帧时触发的 Sound Listener
     */
    private ISoundListener<T> soundListener;
    /**
     * 播放粒子关键帧时触发的 Particle Listener
     */
    private IParticleListener<T> particleListener;
    private Runnable afterZeroFrame;
    private boolean justStopped = false;
    private double lastTick = Double.NEGATIVE_INFINITY;
    private double speedAtOffset = 1;
    private double elapsedAtOffset;

    /**
     * 实例化动画控制器，每个控制器同一时间只能播放一个动画 <br>
     * 你可以为一个实体附加多个动画控制器 <br>
     * 比如一个控制器控制实体大小，另一个控制移动，攻击等等
     *
     * @param animatable            实体
     * @param name                  动画控制器名称
     * @param transitionLengthTicks 动画过渡时间（tick）
     */
    public AnimationController(T animatable, String name, float transitionLengthTicks,
                               IAnimationPredicate<T> animationPredicate) {
        this.animatable = animatable;
        this.name = name;
        this.transitionLengthTicks = transitionLengthTicks;
        this.animationPredicate = animationPredicate;
        this.tickOffset = 0.0d;
    }

    /**
     * 实例化动画控制器，每个控制器同一时间只能播放一个动画 <br>
     * 你可以为一个实体附加多个动画控制器 <br>
     * 比如一个控制器控制实体大小，另一个控制移动，攻击等等
     *
     * @param animatable            实体
     * @param name                  动画控制器名称
     * @param transitionLengthTicks 动画过渡时间（tick）
     * @param easingtype            动画过渡插值类型，默认没有
     */
    public AnimationController(T animatable, String name, float transitionLengthTicks, EasingType easingtype,
                               IAnimationPredicate<T> animationPredicate) {
        this.animatable = animatable;
        this.name = name;
        this.transitionLengthTicks = transitionLengthTicks;
        this.easingType = easingtype;
        this.animationPredicate = animationPredicate;
        this.tickOffset = 0.0d;
    }

    /**
     * 此方法使用 AnimationBuilder 设置当前动画
     * 你可以每帧运行此方法，如果每次都传入相同的 AnimationBuilder，它将不会重新启动。
     * 此外，它还可以在动画状态之间平滑过渡
     */
    public void setAnimation(AnimationBuilder builder) {
        if (builder == null || builder.getRawAnimationList().isEmpty()) {
            this.animationState = AnimationState.STOPPED;
        } else if (!builder.getRawAnimationList().equals(this.currentAnimationBuilder.getRawAnimationList()) || this.needsAnimationReload) {
            AtomicBoolean encounteredError = new AtomicBoolean(false);
            // 将动画名称列表转换为实际列表，并在此过程中跟踪循环布尔值
            LinkedList<Pair<ILoopType, Animation>> animations = builder.getRawAnimationList().stream().map((rawAnimation) -> {
                Animation animation = this.animatable.getAnimation(rawAnimation.animationName);
                if (animation == null) {
                    DawnDuskTerminal.LOGGER.warn("Could not load animation: {}. Is it missing?", rawAnimation.animationName);
                    encounteredError.set(true);
                    return null;
                } else {
                    ILoopType loopType = animation.loop;
                    if (rawAnimation.loopType != null) {
                        loopType = rawAnimation.loopType;
                    }
                    return Pair.of(loopType, animation);
                }
            }).collect(Collectors.toCollection(LinkedList::new));
            if (encounteredError.get()) {
                return;
            }
            this.animationQueue = animations;
            this.currentAnimationBuilder = builder;
            // 下一个动画调用时，将其重置为 0
            this.shouldResetTick = true;
            this.animationState = AnimationState.TRANSITIONING;
            this.justStartedTransition = true;
            this.needsAnimationReload = false;
        }
    }

    /**
     * 获取动画控制器名称
     */
    public String getName() {
        return this.name;
    }

    /**
     * 当前动画，可以为 null
     */
    @Nullable
    public Animation getCurrentAnimation() {
        return this.currentAnimation;
    }

    /**
     * 当前动画控制器状态
     */
    public AnimationState getAnimationState() {
        return this.animationState;
    }

    /**
     * 当前动画骨骼动画队列
     */
    public List<BoneAnimationQueue> getBoneAnimationQueues() {
        return this.activeBoneAnimationQueues;
    }

    BoneAnimationQueue boneQueue(String name) {
        return boneAnimationQueues.get(name);
    }

    public void invalidateLayerRotations() {
        if (layerRotations != null) layerRotations.clear();
    }

    public void recordLayerRotation(BoneAnimationQueue queue, Vector3f local) {
        if (layerRotations == null || !AnimationControllerContext.canSampleFeedback(queue)) return;
        var pose = queue.topLevelSnapshot;
        if (!pose.isCurrentlyRunningRotationAnimation) {
            layerRotations.remove(queue);
            return;
        }
        var rotation = layerRotations.computeIfAbsent(queue, key -> new AnimationControllerContext.LayerRotation());
        var base = pose.cachedPointData;
        rotation.base.set(base.rotationValueX, base.rotationValueY, base.rotationValueZ);
        rotation.local.set(local);
        rotation.time = lastTick;
        rotation.segment = animatable.frameMotion().segment();
    }

    @Nullable
    AnimationControllerContext.LayerRotation previousRotation(BoneAnimationQueue queue, FrameMotion.Input motion) {
        if (layerRotations == null || !queue.topLevelSnapshot.isCurrentlyRunningRotationAnimation) return null;
        var previous = layerRotations.get(queue);
        return previous != null && previous.matches(motion, lastTick, animatable.frameMotion().segment()) ? previous : null;
    }

    public void afterZeroFrame(Runnable callback) {
        this.afterZeroFrame = callback;
    }

    /**
     * 注册 Sound Listener
     */
    public void registerSoundListener(ISoundListener<T> soundListener) {
        this.soundListener = soundListener;
    }

    public void playSound(double tick, String sound, String id, boolean replay, float volume, float pitch) {
        if (soundListener != null) {
            soundListener.playSound(new SoundKeyframeEvent<>(animatable, tick, sound, this, id, replay, volume, pitch));
        }
    }

    public void stopSound(String id) {
        if (soundListener != null) soundListener.stopSound(this, id);
    }

    public void releaseSounds(boolean naturalEnd) {
        if (soundListener != null) soundListener.releaseSounds(this, naturalEnd);
    }

    /**
     * 注册 Particle Listener
     */
    public void registerParticleListener(IParticleListener<T> particleListener) {
        this.particleListener = particleListener;
    }

    /**
     * 此方法每帧调用一次，以便填充动画点队列并处理动画状态逻辑。
     *
     * @param tick              当前 tick + 插值 tick
     * @param event             动画测试事件
     * @param modelRendererList 所有的 AnimatedModelRender 列表
     */
    public void process(final double tick, AnimationEvent<T> event, ExpressionEvaluator<AnimationContext<?>> evaluator, List<BoneTopLevelSnapshot> modelRendererList,
                        boolean crashWhenCantFindBone, boolean isRendererDirty, boolean scheduledUpdate) {
        if (!Double.isFinite(tick) || tick < lastTick || !Double.isFinite(animationSpeed) || animationSpeed < 0) {
            invalidateLayerRotations();
            resetQueues();
            return;
        }
        if (animationSpeed != speedAtOffset && Double.isFinite(lastTick)) {
            elapsedAtOffset += (lastTick - tickOffset) * speedAtOffset;
            tickOffset = lastTick;
        }
        speedAtOffset = animationSpeed;
        lastTick = tick;
        AnimationControllerContext context = new AnimationControllerContext();
        if (this.currentAnimation != null) {
            Animation animation = this.animatable.getAnimation(this.currentAnimation.animationName);
            if (this.currentAnimation != animation) {
                releaseSounds(false);
                currentAnimation = null;
                instructionKeyFrameExecutor = null;
                animationQueue.clear();
                markNeedsReload();
            }
        }

        if (isRendererDirty) {
            switchRenderer(modelRendererList);
            if (this.currentAnimation != null) {
                switchAnimation();
                // 新骨骼须从自身初始姿态过渡；仅重置过渡起点，不重建执行器或重放零帧。
                if (animationState == AnimationState.TRANSITIONING) shouldResetTick = true;
            }
        }

        double adjustedTick = adjustTick(tick);
        // 过渡结束，重置 tick 并将动画设置为运行
        if (animationState == AnimationState.TRANSITIONING && adjustedTick >= this.transitionLengthTicks) {
            this.shouldResetTick = true;
            this.animationState = AnimationState.RUNNING;
            adjustedTick = adjustTick(tick);
        }
        assert adjustedTick >= 0 : "GeckoLib: Tick was less than zero";

        // 测试动画谓词
        PlayState playState = this.testAnimationPredicate(event);
        if (playState == PlayState.STOP || (this.currentAnimation == null && this.animationQueue.isEmpty())) {
            // 主动取消不结算旧片段的尾部，也不向下一次播放转移事件欠账。
            if (playState == PlayState.STOP && currentAnimation != null) {
                releaseSounds(false);
                markNeedsReload();
            }
            currentAnimation = null;
            instructionKeyFrameExecutor = null;
            layerRotations = null;
            animationQueue.clear();
            resetQueues();
            this.animationState = AnimationState.STOPPED;
            this.justStopped = true;
            return;
        }

        boolean resetTick = this.shouldResetTick;
        if (this.justStartedTransition && (this.shouldResetTick || this.justStopped)) {
            this.justStopped = false;
            adjustedTick = adjustTick(tick);
        } else if (this.currentAnimation == null && !this.animationQueue.isEmpty()) {
            this.shouldResetTick = true;
            resetTick = true;
            this.animationState = AnimationState.TRANSITIONING;
            this.justStartedTransition = true;
            this.needsAnimationReload = false;
            adjustedTick = adjustTick(tick);
        } else if (this.animationState != AnimationState.TRANSITIONING) {
            this.animationState = AnimationState.RUNNING;
        }

        // 处理过渡到其他动画（或仅开始一个动画）
        if (this.animationState == AnimationState.TRANSITIONING) {
            // 刚开始过渡，所以将当前动画设置为第一个
            if (resetTick || this.isJustStarting) {
                this.justStartedTransition = false;
                if (currentAnimation != null) releaseSounds(false);
                Pair<ILoopType, Animation> current = this.animationQueue.poll();
                if (current != null) {
                    this.currentAnimationLoop = current.getFirst();
                    this.currentAnimation = current.getSecond();
                    this.instructionKeyFrameExecutor = new InstructionKeyFrameExecutor(
                            current.getSecond().customInstructionKeyframes, afterZeroFrame);
                    switchAnimation();
                    if (transitionLengthTicks > 0 && !activeBoneAnimationQueues.isEmpty()
                            && !instructionKeyFrameExecutor.reachEnd()) {
                        context.setAnimTime(0);
                        evaluator.entity().setAnimationControllerContext(context);
                        instructionKeyFrameExecutor.initializeTransition(evaluator, this::transitionReads);
                    }
                } else {
                    this.currentAnimation = null;
                    this.instructionKeyFrameExecutor = null;
                }
            }
            if (this.currentAnimation != null) {
                context.setAnimTime(0);
                for (BoneAnimationQueue boneAnimationQueue : activeBoneAnimationQueues) {
                    BoneAnimation boneAnimation = boneAnimationQueue.animation;
                    if (boneAnimation == null) {
                        continue;
                    }
                    BoneSnapshot boneSnapshot = boneAnimationQueue.snapshot();
                    BoneSnapshot initialSnapshot = boneAnimationQueue.topLevelSnapshot.bone.getInitialSnapshot();

                    // 添加即将出现的动画的初始位置，以便模型转换到新动画的初始状态
                    List<BoneKeyFrame> rotationKeyFrames = boneAnimation.rotationKeyFrames;
                    if (!rotationKeyFrames.isEmpty()) {
                        AnimationPoint point = getTransitionPointAtTick(rotationKeyFrames, adjustedTick,
                                new Vector3f(boneSnapshot.rotationValueX - initialSnapshot.rotationValueX,
                                        boneSnapshot.rotationValueY - initialSnapshot.rotationValueY,
                                        boneSnapshot.rotationValueZ - initialSnapshot.rotationValueZ),
                                context);
                        boneAnimationQueue.rotationQueue().add(point);
                    }

                    List<BoneKeyFrame> positionKeyFrames = boneAnimation.positionKeyFrames;
                    if (!positionKeyFrames.isEmpty()) {
                        AnimationPoint point = getTransitionPointAtTick(positionKeyFrames, adjustedTick,
                                new Vector3f(boneSnapshot.positionOffsetX,
                                        boneSnapshot.positionOffsetY,
                                        boneSnapshot.positionOffsetZ),
                                context);
                        boneAnimationQueue.positionQueue().add(point);
                    }

                    List<BoneKeyFrame> scaleKeyFrames = boneAnimation.scaleKeyFrames;
                    if (!scaleKeyFrames.isEmpty()) {
                        AnimationPoint point = getTransitionPointAtTick(scaleKeyFrames, adjustedTick,
                                new Vector3f(boneSnapshot.scaleValueX,
                                        boneSnapshot.scaleValueY,
                                        boneSnapshot.scaleValueZ),
                                context);
                        boneAnimationQueue.scaleQueue().add(point);
                    }
                }
            }
        } else if (getAnimationState() == AnimationState.RUNNING) {
            resetQueues();
            // 开始运行动画
            processCurrentAnimation(context, evaluator, adjustedTick, scheduledUpdate);
        }
    }

    protected PlayState testAnimationPredicate(AnimationEvent<T> event) {
        return this.animationPredicate.test(event);
    }

    private void processCurrentAnimation(AnimationControllerContext context, ExpressionEvaluator<AnimationContext<?>> evaluator,
                                         double tick, boolean scheduledUpdate) {
        assert currentAnimation != null;
        evaluator.entity().setAnimationControllerContext(context);
        double length = currentAnimation.animationLength;
        if (!Double.isFinite(tick)) return;
        boolean looping = currentAnimationLoop.isRepeatingAfterEnd();
        boolean holding = currentAnimationLoop == ILoopType.EDefaultLoopTypes.HOLD_ON_LAST_FRAME && animationQueue.isEmpty();
        boolean finished = false;
        long lap = 0;
        if (!(length > 0) || !Double.isFinite(length)) {
            // 零长度姿态没有可推进的周期。
            length = tick = 0;
            finished = !looping && !holding;
        } else if (looping) {
            double cycles = tick / length;
            if (cycles >= 0x1.0p52) {
                if (!currentAnimation.customInstructionKeyframes.isEmpty()) {
                    DawnDuskTerminal.LOGGER.warn("Unrepresentable animation cycle count for {}; restarting", currentAnimation.animationName);
                    markNeedsReload();
                    return;
                }
                tick %= length;
            } else {
                // 无指定时长的常驻层结束指令后没有下一圈；有限循环仍须保留跨圈轨迹。
                if (length != Double.MAX_VALUE || !instructionKeyFrameExecutor.reachEnd()) {
                    instructionKeyFrameExecutor.captureMotion(tick, animatable.frameMotion());
                }
                lap = (long) cycles;
                // 避免 0.202 等非二进制周期的整数倍被分到前一圈。
                double tolerance = Math.min(4 * Math.ulp(tick), length / 4);
                if (Math.abs(tick - (lap + 1) * length) <= tolerance) lap++;
                tick = Math.max(0, tick - lap * length);
            }
        } else if (tick >= length) {
            tick = length;
            finished = !holding;
        }
        // 未准入时保留旧执行器，下一次准入再同时交付末帧指令与姿态。
        if (finished && !scheduledUpdate) return;
        context.setAnimTime(tick / 20.0);
        // 末帧指令可能清除姿态所需的变量。仅在自然结束且存在该类指令时提前求值。
        boolean deferEnd = scheduledUpdate && instructionKeyFrameExecutor.advance(evaluator, context, this, length, lap, tick, finished);
        var finalPose = deferEnd ? evaluator : null;

        // 循环遍历当前动画中的每个骨骼动画并处理值
        for (BoneAnimationQueue boneAnimationQueue : activeBoneAnimationQueues) {
            BoneAnimation boneAnimation = boneAnimationQueue.animation;

            List<BoneKeyFrame> rotationKeyFrames = boneAnimation.rotationKeyFrames;
            if (!rotationKeyFrames.isEmpty()) {
                boneAnimationQueue.rotationQueue().add(getKeyFramePointAtTick(rotationKeyFrames, tick, context, finalPose));
            }

            List<BoneKeyFrame> positionKeyFrames = boneAnimation.positionKeyFrames;
            if (!positionKeyFrames.isEmpty()) {
                boneAnimationQueue.positionQueue().add(getKeyFramePointAtTick(positionKeyFrames, tick, context, finalPose));
            }

            List<BoneKeyFrame> scaleKeyFrames = boneAnimation.scaleKeyFrames;
            if (!scaleKeyFrames.isEmpty()) {
                boneAnimationQueue.scaleQueue().add(getKeyFramePointAtTick(scaleKeyFrames, tick, context, finalPose));
            }
        }

        if (deferEnd) instructionKeyFrameExecutor.advance(evaluator, context, this, length, lap, tick, false);
        if (finished || (holding && tick == length && scheduledUpdate)) releaseSounds(true);
        if (finished) {
            // 本帧仍由旧片段提供骨骼；下一次 process 再进入队列中的后继片段。
            currentAnimation = null;
            instructionKeyFrameExecutor = null;
            animationState = animationQueue.isEmpty() ? AnimationState.STOPPED : AnimationState.TRANSITIONING;
        }
    }

    private boolean transitionReads(AssignableVariable variable) {
        for (BoneAnimationQueue queue : activeBoneAnimationQueues) {
            BoneAnimation bone = queue.animation;
            if (!bone.rotationKeyFrames.isEmpty() && bone.rotationKeyFrames.getFirst().transitionReads(variable)
                    || !bone.positionKeyFrames.isEmpty() && bone.positionKeyFrames.getFirst().transitionReads(variable)
                    || !bone.scaleKeyFrames.isEmpty() && bone.scaleKeyFrames.getFirst().transitionReads(variable)) {
                return true;
            }
        }
        return false;
    }

    // 新过渡从上一帧所有控制器完成后提交的姿态开始。
    private void switchAnimation() {
        layerRotations = name.startsWith("parallel_") && currentAnimationLoop.isRepeatingAfterEnd()
                && currentAnimation.animationLength <= 1 && !currentAnimation.customInstructionKeyframes.isEmpty()
                ? new IdentityHashMap<>() : null;
        for (BoneAnimationQueue queue : activeBoneAnimationQueues) queue.animation = null;
        this.activeBoneAnimationQueues.clear();
        for (BoneAnimation animation : this.currentAnimation.boneAnimations) {
            BoneAnimationQueue queue = this.boneAnimationQueues.get(animation.boneName);
            if (queue == null) {
                continue;
            }
            queue.animation = animation;
            queue.updateSnapshot();
            queue.resetQueues();
            this.activeBoneAnimationQueues.add(queue);
        }
    }

    // 切换模型，重新填充所有初始动画点队列
    private void switchRenderer(List<BoneTopLevelSnapshot> modelRendererList) {
        this.boneAnimationQueues.clear();
        for (BoneTopLevelSnapshot modelRenderer : modelRendererList) {
            this.boneAnimationQueues.put(modelRenderer.name, new BoneAnimationQueue(modelRenderer));
        }
        this.activeBoneAnimationQueues.clear();
    }

    private void resetQueues() {
        for (BoneAnimationQueue queue : this.activeBoneAnimationQueues) {
            queue.resetQueues();
        }
    }

    // 在新动画开始、过渡开始或者其他情况下重置 tick
    public double adjustTick(double tick) {
        if (this.shouldResetTick) {
            if (getAnimationState() == AnimationState.TRANSITIONING) {
                this.tickOffset = tick;
            } else if (getAnimationState() == AnimationState.RUNNING) {
                this.tickOffset = tick;
            }
            this.shouldResetTick = false;
            elapsedAtOffset = 0;
            return 0;
        } else {
            return elapsedAtOffset + this.animationSpeed * Math.max(tick - this.tickOffset, 0.0D);
        }
    }

    /**
     * 返回当前关键帧播放进度
     **/
    private AnimationPoint getKeyFramePointAtTick(List<BoneKeyFrame> frames, double tick, AnimationControllerContext context,
                                                 @Nullable ExpressionEvaluator<AnimationContext<?>> finalPose) {
        int index = 0;
        while (index + 1 < frames.size() && frames.get(index + 1).getStartTick() <= tick) index++;
        BoneKeyFrame frame = frames.get(index);
        KeyFramePoint point = new KeyFramePoint(tick - frame.getStartTick(), frame, context);
        if (finalPose == null) return point;
        Vector3f value = point.getLerpPoint(finalPose);
        return new AnimationPoint(point.currentTick, point.totalTick, context) {
            @Override
            public Vector3f getLerpPoint(ExpressionEvaluator<AnimationContext<?>> evaluator) {
                return value;
            }
        };
    }

    /**
     * 返回过渡进度
     **/
    private TransitionPoint getTransitionPointAtTick(List<BoneKeyFrame> frames, double tick, Vector3f offsetPoint, AnimationControllerContext context) {
        BoneKeyFrame dstFrame = frames.get(0);
        return new TransitionPoint(tick, this.transitionLengthTicks, offsetPoint, dstFrame, context);
    }

    public void markNeedsReload() {
        this.needsAnimationReload = true;
    }

    public void clearAnimationCache() {
        this.currentAnimationBuilder = new AnimationBuilder();
    }

    public double getAnimationSpeed() {
        return this.animationSpeed;
    }

    public void setAnimationSpeed(double animationSpeed) {
        this.animationSpeed = animationSpeed;
    }

    /**
     * 每个 AnimationController 每个关键帧都会运行一次 AnimationPredicate
     * test 方法就是你改变动画、停止动画、重置的地方
     */
    @FunctionalInterface
    public interface IAnimationPredicate<P extends AnimatableEntity<?>> {
        PlayState test(AnimationEvent<P> event);
    }

    @FunctionalInterface
    public interface ISoundListener<A extends AnimatableEntity<?>> {
        void playSound(SoundKeyframeEvent<A> event);

        default void stopSound(AnimationController<?> owner, String id) {}

        default void releaseSounds(AnimationController<?> owner, boolean naturalEnd) {}
    }

    @FunctionalInterface
    public interface IParticleListener<A extends AnimatableEntity<?>> {
        void summonParticle(ParticleKeyFrameEvent<A> event);
    }
}