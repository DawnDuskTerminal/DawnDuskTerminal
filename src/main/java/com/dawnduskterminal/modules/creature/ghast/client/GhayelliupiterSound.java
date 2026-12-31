package com.dawnduskterminal.modules.creature.ghast.client;

import com.dawnduskterminal.modules.creature.ghast.GhayelliupiterEntity;
import com.dawnduskterminal.registry.SoundRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.HashMap;
import java.util.Map;

public final class GhayelliupiterSound extends EntityBoundSoundInstance {
    private static final Map<GhayelliupiterEntity, GhayelliupiterSound> PLAYING = new HashMap<>();
    private final GhayelliupiterEntity mother;

    private GhayelliupiterSound(GhayelliupiterEntity mother) {
        super(SoundRegistry.GHAYELLIUPITER_AMBIENT.get(), SoundSource.HOSTILE, 1F, 1F, mother, mother.getId());
        this.mother = mother;
        looping = true;
    }

    // 线性衰减距离由 sounds.json 指定。此处仅负责声源的生命周期及资源重载后的恢复。
    public static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof GhayelliupiterEntity mother) || !mother.level().isClientSide) return;
        var client = Minecraft.getInstance();
        var manager = client.getSoundManager();
        var current = PLAYING.get(mother);
        if (!mother.isAlive()
                || mother.isSilent()
                || client.gameRenderer.getMainCamera().getPosition().distanceToSqr(mother.position()) >= 10000) {
            if (current != null) PLAYING.remove(mother).stop();
            return;
        }
        if (current != null && !current.isStopped() && manager.isActive(current)) return;
        if (current != null && mother.tickCount % 10 != 0) return;
        var next = new GhayelliupiterSound(mother);
        PLAYING.put(mother, next);
        manager.play(next);
    }

    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide && event.getEntity() instanceof GhayelliupiterEntity mother) {
            var sound = PLAYING.remove(mother);
            if (sound != null) sound.stop();
        }
    }

    public static void clear() {
        PLAYING.values().forEach(GhayelliupiterSound::stop);
        PLAYING.clear();
    }

    @Override
    public void tick() {
        super.tick();
        if (!mother.isAlive() || mother.isSilent()) stop();
    }
}
