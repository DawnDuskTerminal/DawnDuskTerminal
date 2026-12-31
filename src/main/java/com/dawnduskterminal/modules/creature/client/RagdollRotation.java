package com.dawnduskterminal.modules.creature.client;

import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;

/** 遗体交接时，以首次绘制的物理姿态确定旋转方向，随后逐帧跟踪目标。 */
final class RagdollRotation {
    private final Quaternionf from;
    private final Quaternionf previous;

    RagdollRotation(Quaternionf from, Quaternionfc target) {
        this.from = new Quaternionf(from);
        previous = align(from, target);
    }

    Quaternionfc from() {
        return from;
    }

    // 恰好相差半周时，按首个非零分量定向，使 q 与 -q 选取相同的路径。
    private static boolean negative(Quaternionf q) {
        if (q.w != 0) return q.w < 0;
        if (q.x != 0) return q.x < 0;
        if (q.y != 0) return q.y < 0;
        return q.z < 0;
    }

    private static Quaternionf align(Quaternionf reference, Quaternionfc target) {
        var result = new Quaternionf(target);
        float dot = reference.dot(result);
        if (dot < 0 || (dot == 0 && negative(reference) != negative(result))) result.mul(-1);
        return result;
    }

    Quaternionf blend(Quaternionfc target, float alpha) {
        if (alpha <= 0) return new Quaternionf(from);
        if (alpha >= 1) return new Quaternionf(target);
        // 首帧选定弧向后，按上一帧的目标连续定向。实时目标自身也可能转过半周。
        var to = align(previous, target);
        previous.set(to);
        if (from.dot(to) > 1e-6f) return from.slerp(to, alpha, to);
        // JOML 会自行翻转长弧。用有向中点分成两段短弧，半周附近也不依赖点积的舍入方向。
        var middle = new Quaternionf(from).add(to);
        if (middle.lengthSquared() < 1e-8f) return from.slerp(to, alpha, to);
        middle.normalize();
        return alpha <= .5f ? from.slerp(middle, 2 * alpha, to) : middle.slerp(to, 2 * alpha - 1, to);
    }

    static Vector3f localAngles(Quaternionf q) {
        // JOML 1.10.5 的 getEulerAnglesZYX 并非 rotateZYX 的逆运算。以双精度展开旋转矩阵。
        double x = q.x, y = q.y, z = q.z, w = q.w;
        double norm = x * x + y * y + z * z + w * w;
        if (!(norm > 0) || !Double.isFinite(norm)) return new Vector3f();
        double m00 = w * w + x * x - y * y - z * z;
        double m10 = 2 * (x * y + w * z);
        double cosY = Math.hypot(m00, m10);
        float ry = (float) Math.atan2(2 * (w * y - x * z), cosY);
        if (cosY <= 1e-7 * norm) {
            // 俯仰为正负直角时，固定 Z 角为零，将剩余旋转合并到 X 轴。
            float rx = (float) Math.atan2(2 * (w * x - y * z), w * w - x * x + y * y - z * z);
            return new Vector3f(rx, ry, 0);
        }
        float rx = (float) Math.atan2(2 * (w * x + y * z), w * w - x * x - y * y + z * z);
        return new Vector3f(rx, ry, (float) Math.atan2(m10, m00));
    }
}
