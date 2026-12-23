package com.dawnduskterminal.geckolib3.core.event;

import com.dawnduskterminal.client.animation.FrameMotion;
import com.dawnduskterminal.geckolib3.core.controller.AnimationControllerContext;
import com.dawnduskterminal.geckolib3.core.keyframe.event.EventKeyFrame;
import com.dawnduskterminal.geckolib3.core.molang.value.IValue;
import com.dawnduskterminal.geckolib3.core.molang.value.MolangValue;
import com.dawnduskterminal.molang.runtime.AssignableVariable;
import com.dawnduskterminal.molang.runtime.ExpressionEvaluator;

import java.util.List;
import java.util.function.Predicate;

public class InstructionKeyFrameExecutor {
    private final List<EventKeyFrame<IValue[]>> list;
    private int nextIndex = 0;
    private int nextValue = 0;
    private long lap;
    private FrameMotion.Timeline motion;
    private static final int MAX_LAPS_PER_UPDATE = 64;

    public InstructionKeyFrameExecutor(List<EventKeyFrame<IValue[]>> list) {
        this.list = list;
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
        if (list.isEmpty()) return;
        if (motion == null) motion = new FrameMotion.Timeline();
        motion.capture(tick, sample);
    }

    // 姿态可以直接取最终相位，但事件必须依次交付每圈末帧与下一圈零帧。
    public boolean advance(ExpressionEvaluator<?> evaluator, AnimationControllerContext context,
                           double length, long targetLap, double phase, boolean deferEnd) {
        if (list.isEmpty()) return false;
        try {
            int remaining = MAX_LAPS_PER_UPDATE;
            while (lap < targetLap && remaining-- > 0) {
                executeTo(evaluator, length, context, length, false);
                nextIndex = nextValue = 0;
                lap++;
            }
            executeTo(evaluator, lap < targetLap ? 0 : phase, context, length, deferEnd);
            return deferEnd && !reachEnd() && list.get(nextIndex).getStartTick() == length;
        } finally {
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
                if (motion != null) {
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
