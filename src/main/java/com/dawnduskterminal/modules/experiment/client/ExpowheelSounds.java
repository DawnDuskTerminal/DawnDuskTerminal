package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.modules.experiment.entity.ExpowheelEntity;
import com.dawnduskterminal.modules.experiment.entity.ExpowheelRingEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** 博览之环在按键状态确定后选取音效，持续音按素材时长续播。 */
public final class ExpowheelSounds {
    // 静音时引擎不会更新实例，续播时两段又会重叠，因此按实体身份保留各段实例。
    private static final Map<Entity, List<ExpowheelSoundInstance>> PLAYING = new IdentityHashMap<>();

    private ExpowheelSounds() {}

    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide) return;
        if (event.getEntity() instanceof ExpowheelEntity wheel) play(wheel);
    }

    public static void onRingTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof ExpowheelRingEntity ring
                && ring.level().isClientSide()
                && ring.beginSound()) play(ring);
    }

    private static void play(Entity wheel) {
        if (PLAYING.containsKey(wheel)) return;
        var instance = new ExpowheelSoundInstance(wheel);
        PLAYING.computeIfAbsent(wheel, ignored -> new ArrayList<>()).add(instance);
        Minecraft.getInstance().getSoundManager().play(instance);
    }

    /** 声音引擎正在遍历当前实例，下一遍须排队到下次声音更新时启动。 */
    static void queueNext(ExpowheelRingEntity ring) {
        var instances = PLAYING.get(ring);
        if (instances == null) return;
        instances.removeIf(ExpowheelSoundInstance::isStopped);
        var next = new ExpowheelSoundInstance(ring);
        instances.add(next);
        Minecraft.getInstance().getSoundManager().queueTickingSound(next);
    }

    public static void onEntityLeave(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide) return;
        var wheel = event.getEntity();
        var instances = PLAYING.remove(wheel);
        // 单击音效在回收后仍须随投掷者淡出。
        if (instances == null || (wheel instanceof ExpowheelRingEntity ring && !ring.continuous())) return;
        instances.forEach(ExpowheelSoundInstance::cancel);
    }

    public static void onUnload(LevelEvent.Unload event) {
        if (!event.getLevel().isClientSide()) {
            return;
        }
        PLAYING.entrySet().removeIf(entry -> {
            if (entry.getKey().level() != event.getLevel()) {
                return false;
            }
            entry.getValue().forEach(ExpowheelSoundInstance::cancel);
            return true;
        });
    }

    /** 断开连接时停止所有飞轮的持续音。 */
    public static void clear() {
        PLAYING.values().forEach(instances -> instances.forEach(ExpowheelSoundInstance::cancel));
        PLAYING.clear();
    }
}
