package com.dawnduskterminal.client.animation;

import net.minecraft.world.phys.Vec3;

public final class FrameMotionTest {
    public static void main(String[] args) {
        FrameMotion motion = new FrameMotion();
        motion.sample(0.0D, Vec3.ZERO, 179.0F);
        motion.sample(1.0D, new Vec3(0.5D, 0.0D, 0.0D), -179.0F);
        check(motion.bodyYaw(), 181.0F, "跨过 180 度时朝向应沿最短路径连续累加");
        check(motion.delta().x == 0.5D, "位置增量应为两次采样的差");
        check(motion.groundSpeed() > 0.0D, "移动后的平滑速度应为正");

        FrameMotion idle = new FrameMotion();
        idle.sample(0.0D, Vec3.ZERO, 0.0F);
        idle.sample(0.0D, new Vec3(1.0D, 0.0D, 0.0D), 90.0F);
        check(idle.delta().x == 0.0D, "同一动画时间重复求值不得重复采样");
        check(idle.bodyYaw(), 0.0F, "重复求值不得推进朝向");
        continuousYaw();
        System.out.println("FrameMotionTest passed");
    }

    private static void continuousYaw() {
        var yaw = new ContinuousYaw.Entry(0);
        check(yaw.observe(45), 45, "跨刻转向后静止不得丢失转角");
        check(yaw.observe(45), 45, "重复读取不得重复累积转角");
        check(yaw.observe(179), 179, "跨界前应保留原始朝向");
        check(yaw.observe(-179), 181, "重入时应沿最短路径跨过半周");
        check(yaw.observe(-179), 181, "重复读取跨界朝向不得多计一圈");
        check(yaw.observe(179), 179, "反向跨界时应减去实际转角");
        for (int turn = 0; turn < 2; turn++) {
            for (float raw : new float[] {-91, -1, 89, 179}) yaw.observe(raw);
        }
        check(yaw.observe(179), 899, "重新渲染时应保留离屏期间逐刻采样的两圈转动");
        check(new ContinuousYaw.Entry(-179).observe(-179), -179, "新实体不得继承其他实体的圈数");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void check(float actual, float expected, String message) {
        if (Math.abs(actual - expected) > 1.0e-4F) {
            throw new AssertionError(message + " 实际 " + actual + " 期望 " + expected);
        }
    }

    private static void check(double actual, double expected, String message) {
        if (Math.abs(actual - expected) > 1.0e-4D) {
            throw new AssertionError(message + " 实际 " + actual + " 期望 " + expected);
        }
    }
}
