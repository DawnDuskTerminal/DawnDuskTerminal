package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.modules.experiment.entity.ExpowheelEntity;
import com.dawnduskterminal.modules.experiment.entity.ExpowheelRingEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.ArrayList;
import java.util.List;

/** 博览之环在按键状态确定后选取音效，持续音按素材时长续播。 */
public final class ExpowheelSounds {
    private static final List<ExpowheelSoundInstance> PLAYING = new ArrayList<>();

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
        var sounds = Minecraft.getInstance().getSoundManager();
        PLAYING.removeIf(sound -> sound.isStopped() || !sounds.isActive(sound));
        var instance = new ExpowheelSoundInstance(wheel);
        PLAYING.add(instance);
        sounds.play(instance);
    }

    /** 声音引擎正在遍历当前实例，下一遍须排队到下次声音更新时启动。 */
    static void queueNext(ExpowheelRingEntity ring) {
        var sounds = Minecraft.getInstance().getSoundManager();
        PLAYING.removeIf(ExpowheelSoundInstance::isStopped);
        var next = new ExpowheelSoundInstance(ring);
        PLAYING.add(next);
        sounds.queueTickingSound(next);
    }

    public static void clear() {
        Minecraft minecraft = Minecraft.getInstance();
        for (ExpowheelSoundInstance instance : PLAYING) {
            minecraft.getSoundManager().stop(instance);
        }
        PLAYING.clear();
    }
}
