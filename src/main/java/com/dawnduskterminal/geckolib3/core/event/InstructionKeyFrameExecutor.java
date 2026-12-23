package com.dawnduskterminal.geckolib3.core.event;

import com.dawnduskterminal.client.animation.FrameMotion;
import com.dawnduskterminal.geckolib3.core.controller.AnimationController;
import com.dawnduskterminal.geckolib3.core.controller.AnimationControllerContext;
import com.dawnduskterminal.geckolib3.core.controller.AnimationControllerContext.SoundDelivery;
import com.dawnduskterminal.geckolib3.core.keyframe.event.EventKeyFrame;
import com.dawnduskterminal.geckolib3.core.molang.value.IValue;
import com.dawnduskterminal.geckolib3.core.molang.value.MolangValue;
import com.dawnduskterminal.molang.runtime.AssignableVariable;
import com.dawnduskterminal.molang.runtime.ExpressionEvaluator;

import java.util.List;
import java.util.function.Predicate;

public class InstructionKeyFrameExecutor {
    private final List<EventKeyFrame<IValue[]>> list;
    private final Runnable afterZeroFrame;
    private final boolean samplesMotion;
    private int nextIndex = 0;
    private int nextValue = 0;
    private long lap;
    private FrameMotion.Timeline motion;
    private static final int MAX_LAPS_PER_UPDATE = 64;

    public InstructionKeyFrameExecutor(List<EventKeyFrame<IValue[]>> list) {
        this(list, null);
    }

    public InstructionKeyFrameExecutor(List<EventKeyFrame<IValue[]>> list, Runnable afterZeroFrame) {
        this.list = list;
        this.afterZeroFrame = afterZeroFrame;
        this.samplesMotion = list.stream().anyMatch(EventKeyFrame::samplesMotion);
    }

    // 仅消费过渡目标需要的零时刻赋值前缀，不越过其他指令，以保留原有执行顺序。
    public void initializeTransition(ExpressionEvaluator<?> evaluator, Predicate<AssignableVariable> needed) {
        while (!reachEnd() && list.get(nextIndex).getStartTick() == 0) {
            IValue[] values = list.get(nextIndex).getEventData();
            while (nextValue < values.length) {
                if (!(values[nextValue] instanceof MolangValue value)) return;
                AssignableVariable variable = value.transitionVariable();
                if (variable == null || !needed.test(variable)) return;
                value.evalAsDouble(evaluator);
                nextValue++;
            }
            nextValue = 0;
            nextIndex++;
        }
    }

    public void captureMotion(double tick, FrameMotion sample) {
        if (!samplesMotion) return;
        if (motion == null) motion = new FrameMotion.Timeline();
        motion.capture(tick, sample);
    }

    // 姿态可以直接取最终相位，但事件必须依次交付每圈末帧与下一圈零帧。
    public boolean advance(ExpressionEvaluator<?> evaluator, AnimationControllerContext context, AnimationController<?> controller,
                           double length, long targetLap, double phase, boolean deferEnd) {
        if (list.isEmpty()) return false;
        context.setTimelineController(controller);
        try {
            int remaining = MAX_LAPS_PER_UPDATE;
            while (lap < targetLap && remaining-- > 0) {
                boolean latestBoundary = lap + 1 == targetLap;
                context.setSoundDelivery(SoundDelivery.NONE);
                executeTo(evaluator, length, context, length, latestBoundary);
                controller.releaseSounds(false);
                // 最近跨越的末帧与当前圈零帧同刻。先释放旧圈，再按原顺序交付该边界的匿名声音。
                if (latestBoundary && !reachEnd()) {
                    context.setSoundDelivery(SoundDelivery.BOUNDARY);
                    executeTo(evaluator, length, context, length, false);
                }
                nextIndex = nextValue = 0;
                lap++;
                if (lap < targetLap) context.captureLoopFeedback(evaluator);
            }
            context.setSoundDelivery(lap == targetLap ? SoundDelivery.CURRENT : SoundDelivery.NONE);
            executeTo(evaluator, lap < targetLap ? 0 : phase, context, length, deferEnd);
            if (length == Double.MAX_VALUE && reachEnd()) motion = null;
            return deferEnd && !reachEnd() && list.get(nextIndex).getStartTick() == length;
        } finally {
            context.setSoundDelivery(SoundDelivery.NONE);
            context.setTimelineController(null);
            context.setAnimTime(phase / 20.0);
            context.setEventMotion(null);
        }
    }

    public void executeTo(ExpressionEvaluator<?> evaluator, double currentTick) {
        executeTo(evaluator, currentTick, null, 0, false);
    }

    private void executeTo(ExpressionEvaluator<?> evaluator, double currentTick,
                           AnimationControllerContext context, double length, boolean deferEnd) {
        while (!reachEnd()) {
            EventKeyFrame<IValue[]> keyFrame = list.get(nextIndex);
            if (keyFrame.getStartTick() > currentTick || (deferEnd && keyFrame.getStartTick() == length)) {
                return;
            }
            if (context != null) {
                context.setAnimTime(keyFrame.getStartTick() / 20.0);
                // 独立的声音关键帧不能消耗下一组时间轴指令所需的位移。
                if (motion != null && keyFrame.samplesMotion()) {
                    // 末帧与下一圈零帧必须使用完全相同的浮点时刻。
                    double time = keyFrame.getStartTick() == length ? (lap + 1) * length : lap * length + keyFrame.getStartTick();
                    context.setEventMotion(motion.at(time));
                }
            }
            IValue[] values = keyFrame.getEventData();
            while (nextValue < values.length) {
                values[nextValue++].evalAsDouble(evaluator);
            }
            nextValue = 0;
            nextIndex++;
            // 仅在首圈的零帧指令全部交付后调用，不能延迟到同批次的后续事件之后。
            if (afterZeroFrame != null && lap == 0 && keyFrame.getStartTick() == 0
                    && (reachEnd() || list.get(nextIndex).getStartTick() > 0)) {
                afterZeroFrame.run();
            }
        }
    }

    public void executeRemaining(ExpressionEvaluator<?> evaluator) {
        executeTo(evaluator, Double.POSITIVE_INFINITY);
    }

    public boolean reachEnd() {
        return nextIndex >= list.size();
    }

    public void reset() {
        lap = 0;
        motion = null;
        nextIndex = 0;
        nextValue = 0;
    }
}
