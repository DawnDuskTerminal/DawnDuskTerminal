package com.dawnduskterminal.client.animation;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 为 {@code query.eye_target_y_rotation} 连续展开偏航角，避免跨越 ±180° 时向弹簧输入整圈突变。
 *
 * <p>客户端仅为查询过的实体逐刻补采，保留离屏期间的多圈转动。
 * 查询与刻末采样共用上次实际观测的朝向，不依赖只覆盖最近一刻的 {@code yRotO}。
 */
public final class ContinuousYaw {
    private static final Map<Entity, Entry> ENTRIES = new WeakHashMap<>();

    private ContinuousYaw() {}

    public static float of(Entity entity) {
        Entry entry = ENTRIES.computeIfAbsent(entity, key -> new Entry(key.getYRot()));
        return entry.observe(entity.getYRot());
    }

    public static void onTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();
        if (!entity.level().isClientSide) return;
        Entry entry = ENTRIES.get(entity);
        if (entry != null) entry.observe(entity.getYRot());
    }

    static final class Entry {
        private float previous;
        private double value;

        Entry(float initial) {
            previous = initial;
            value = initial;
        }

        float observe(float current) {
            value += Mth.wrapDegrees((double) current - previous);
            previous = current;
            return (float) value;
        }
    }
}
