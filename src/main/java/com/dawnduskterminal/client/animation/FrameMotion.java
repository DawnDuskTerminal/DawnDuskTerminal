package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;

/** 每个动画实例只在实际求值时采样一次，同一帧内各物理通道共享该次输入。 */
public final class FrameMotion {
    private Vec3 previous;
    private Vec3 delta = Vec3.ZERO;
    private double lastTick;
    private double speed;
    private float yaw;
    // 只有同段样本才能插值，避免补发事件时将瞬移或长时间采样中断误算为连续运动。
    private long segment;
    private boolean pausedDrift;

    /** 暂停期间若位置或朝向发生变化，恢复时重建运动基线，不将漂移计入恢复首帧。 */
    public void observePause(Vec3 position, float bodyYaw) {
        if (previous != null
                && (previous.distanceToSqr(position) > 1e-12 || Math.abs(Mth.wrapDegrees(bodyYaw - yaw)) > 1e-4f)) {
            pausedDrift = true;
        }
    }

    public void sample(double tick, Vec3 position, float bodyYaw) {
        double elapsed = tick - lastTick;
        if (previous != null && elapsed <= 0) return;
        if (previous == null || pausedDrift || elapsed > 5 || previous.distanceToSqr(position) > 64) {
            pausedDrift = false;
            segment++;
            delta = Vec3.ZERO;
            yaw = bodyYaw;
            speed = 0;
        } else {
            delta = position.subtract(previous);
            yaw += Mth.wrapDegrees(bodyYaw - yaw);
            double measured = delta.horizontalDistance() * 20 / elapsed;
            speed += (measured - speed) * -Math.expm1(-elapsed / 1.6);
        }
        previous = position;
        lastTick = tick;
    }

    Vec3 position() {
        return previous;
    }

    public Vec3 delta() {
        return delta;
    }

    public double groundSpeed() {
        return speed;
    }

    public float bodyYaw() {
        return yaw;
    }

    public long segment() {
        return segment;
    }

    public record Input(Vec3 delta, float bodyYaw, double seekTime, float frameFraction) {}

    /** 每个循环时间轴独立保留尚未交付的轨迹，时间单位与控制器的局部刻度一致。 */
    public static final class Timeline {
        private record Sample(double tick, double seekTime, Vec3 position, float yaw, long segment) {}

        private final ArrayDeque<Sample> samples = new ArrayDeque<>();
        private Vec3 delivered;

        public void capture(double tick, FrameMotion motion) {
            if (motion.previous == null || (!samples.isEmpty() && tick <= samples.getLast().tick)) return;
            if (samples.size() == 4096) {
                // 长期未获准执行时保留事件欠账，但不能无限保留运动历史。
                DawnDuskTerminal.LOGGER.warn("Animation motion history exhausted; resetting motion baseline");
                samples.clear();
                delivered = null;
            }
            samples.addLast(new Sample(tick, motion.lastTick, motion.previous, motion.yaw, motion.segment));
        }

        public Input at(double tick) {
            if (samples.isEmpty()) return null;
            Sample left = samples.removeFirst();
            while (!samples.isEmpty() && samples.getFirst().tick <= tick) {
                Sample next = samples.removeFirst();
                if (next.segment != left.segment) delivered = next.position;
                left = next;
            }
            Sample right = samples.peekFirst();
            samples.addFirst(left);
            Vec3 position = left.position;
            float yaw = left.yaw;
            double time = left.seekTime;
            double fraction = 1;
            if (right != null) {
                // 控制器局部时间受播放速度影响，滤波器使用同一事件对应的实体动画时刻。
                fraction = Math.max(0, (tick - left.tick) / (right.tick - left.tick));
                time = Mth.lerp(fraction, left.seekTime, right.seekTime);
                if (right.segment == left.segment) {
                    position = left.position.lerp(right.position, fraction);
                    yaw = (float) Mth.lerp(fraction, left.yaw, right.yaw);
                } else {
                    fraction = 0;
                }
            }
            Vec3 movement = delivered == null ? Vec3.ZERO : position.subtract(delivered);
            delivered = position;
            return new Input(movement, yaw, time, (float) fraction);
        }
    }
}
