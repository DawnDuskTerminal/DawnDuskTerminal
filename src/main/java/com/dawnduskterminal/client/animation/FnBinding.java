package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.geckolib3.core.molang.binding.ContextBinding;
import com.dawnduskterminal.geckolib3.core.molang.util.StringPool;
import com.dawnduskterminal.molang.runtime.HashMapStruct;
import com.dawnduskterminal.molang.runtime.Struct;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 按照 YYHQ 的五份 Molang 模板实现 {@code fn.*} 四元数函数。
 *
 * <p>{@code ol} 表示以度为单位的欧拉角，按 X、Y、Z 轴顺序传入，旋转按 {@code Rz·Ry·Rx} 合成。
 * 四元数的字段为 {@code (w, x, y, z)}。{@code QuaternionAndVector} 的参数依次为向量和四元数。
 * 词法分析器将标识符转为小写，因此所有函数均以小写名称注册。
 */
public class FnBinding extends ContextBinding {
    public static final FnBinding INSTANCE = new FnBinding();

    private FnBinding() {
        function("oltoquaternion", (context, arguments) -> {
            double halfX = Math.toRadians(arguments.getAsFloat(context, 0) / 2f);
            double halfY = Math.toRadians(arguments.getAsFloat(context, 1) / 2f);
            double halfZ = Math.toRadians(arguments.getAsFloat(context, 2) / 2f);
            float cx = (float) Math.cos(halfX);
            float sx = (float) Math.sin(halfX);
            float cy = (float) Math.cos(halfY);
            float sy = (float) Math.sin(halfY);
            float cz = (float) Math.cos(halfZ);
            float sz = (float) Math.sin(halfZ);
            return toStruct(new Quaternionf(
                    sx * cy * cz - cx * sy * sz,
                    cx * sy * cz + sx * cy * sz,
                    cx * cy * sz - sx * sy * cz,
                    cx * cy * cz + sx * sy * sz));
        });
        function(
                "quaternionmultiply",
                (context, arguments) -> toStruct(new Quaternionf(structToQuaternion(arguments.getValue(context, 0)))
                        .mul(structToQuaternion(arguments.getValue(context, 1)))));
        function("quaternionandvector", (context, arguments) -> {
            Vector3f vector = structToVector(arguments.getValue(context, 0));
            Quaternionf quaternion = structToQuaternion(arguments.getValue(context, 1));
            // 模板即使收到非单位四元数，也不将结果除以四元数的模长平方。
            return toStruct(quaternion.transformUnit(vector));
        });
        function("vectortovectorquaternion", (context, arguments) -> {
            Vector3f from = structToVector(arguments.getValue(context, 0));
            Vector3f to = structToVector(arguments.getValue(context, 1));
            normalizeOrZero(from);
            normalizeOrZero(to);
            float dot = from.x * to.x + from.y * to.y + from.z * to.z;
            // 模板先将反余弦的结果转为单精度角度，再以半角求正弦和余弦。
            double halfAngle = Math.toRadians(degrees(Math.acos(Math.clamp(dot, -1f, 1f))) / 2f);
            Vector3f axis = from.cross(to);
            float length = length(axis);
            if (length < 1e-9f) {
                // 叉积退化时，模板固定选取正 X 轴，即使两个向量恰好反向。
                axis.set(1f, 0f, 0f);
            } else {
                axis.set(axis.x / length, axis.y / length, axis.z / length);
            }
            float sin = (float) Math.sin(halfAngle);
            return toStruct(new Quaternionf(sin * axis.x, sin * axis.y, sin * axis.z, (float) Math.cos(halfAngle)));
        });
        function("quaterniontool", (context, arguments) -> {
            Quaternionf q = structToQuaternion(arguments.getValue(context, 0));
            float sinX = 2f * (q.w * q.x + q.y * q.z);
            float cosX = 1f - 2f * (q.x * q.x + q.y * q.y);
            float sinY = 2f * (q.w * q.y - q.z * q.x);
            float sinZ = 2f * (q.w * q.z + q.x * q.y);
            float cosZ = 1f - 2f * (q.y * q.y + q.z * q.z);
            return toStruct(new Vector3f(
                    degrees(Math.atan2(sinX, cosX)),
                    degrees(Math.asin(Math.clamp(sinY, -1f, 1f))),
                    degrees(Math.atan2(sinZ, cosZ))));
        });
    }

    private static float degrees(double radians) {
        return (float) radians * 180f / (float) Math.PI;
    }

    private static float length(Vector3f v) {
        return (float) Math.sqrt(v.x * v.x + v.y * v.y + v.z * v.z);
    }

    private static void normalizeOrZero(Vector3f v) {
        float length = length(v);
        if (length == 0f) {
            // Molang 的除零结果为零，须保留后续半角计算。
            v.zero();
        } else {
            v.set(v.x / length, v.y / length, v.z / length);
        }
    }

    private static HashMapStruct toStruct(Quaternionf quaternion) {
        HashMapStruct struct = new HashMapStruct();
        struct.putProperty(StringPool.computeIfAbsent("w"), (double) quaternion.w);
        struct.putProperty(StringPool.computeIfAbsent("x"), (double) quaternion.x);
        struct.putProperty(StringPool.computeIfAbsent("y"), (double) quaternion.y);
        struct.putProperty(StringPool.computeIfAbsent("z"), (double) quaternion.z);
        return struct;
    }

    private static HashMapStruct toStruct(Vector3f vector) {
        HashMapStruct struct = new HashMapStruct();
        struct.putProperty(StringPool.computeIfAbsent("x"), (double) vector.x);
        struct.putProperty(StringPool.computeIfAbsent("y"), (double) vector.y);
        struct.putProperty(StringPool.computeIfAbsent("z"), (double) vector.z);
        return struct;
    }

    private static Quaternionf structToQuaternion(Object value) {
        if (!(value instanceof Struct struct)) {
            return new Quaternionf();
        }
        return new Quaternionf(number(struct, "x"), number(struct, "y"), number(struct, "z"), number(struct, "w"));
    }

    private static Vector3f structToVector(Object value) {
        if (!(value instanceof Struct struct)) {
            return new Vector3f();
        }
        return new Vector3f((float) number(struct, "x"), (float) number(struct, "y"), (float) number(struct, "z"));
    }

    private static double number(Struct struct, String name) {
        Object value = struct.getProperty(StringPool.computeIfAbsent(name));
        return value instanceof Number number ? number.doubleValue() : 0.0D;
    }
}
