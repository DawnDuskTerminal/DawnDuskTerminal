package com.dawnduskterminal.client.animation;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** 每个动画实例只在实际求值时采样一次，同一帧内各物理通道共享该次输入。 */
public final class FrameMotion {
    private Vec3 previous;
    private Vec3 delta = Vec3.ZERO;
    private double lastTick;
    private double speed;
    private float yaw;

    public void sample(double tick, Vec3 position, float bodyYaw) {
        double elapsed = tick - lastTick;
        if (previous != null && elapsed <= 0) return;
        if (previous == null || elapsed > 5 || previous.distanceToSqr(position) > 64) {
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

    public Vec3 delta() {
        return delta;
    }

    public double groundSpeed() {
        return speed;
    }

    public float bodyYaw() {
        return yaw;
    }
}
