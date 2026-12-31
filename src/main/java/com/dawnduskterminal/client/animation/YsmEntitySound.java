package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.geckolib3.core.event.SoundKeyframeEvent;
import com.dawnduskterminal.modules.ysm.TowerGhastYsm;
import com.dawnduskterminal.modules.ysm.YsmPackUser;
import com.dawnduskterminal.registry.SoundRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.ThreadLocalRandom;

/** 只解析已注册的声音事件，不将模型包提供的字符串当作文件路径。 */
final class YsmEntitySound extends EntityBoundSoundInstance implements YsmSounds.Voice {
    private static final ResourceLocation TOWER_PACK = TowerGhastYsm.MAIN.id();
    private static final int MAX_PER_TICK = 64;
    private static long tick;
    private static int started;
    private final Entity sourceEntity;
    private final SoundManager manager;
    private final long generation = YsmPacks.generation();

    private final int packSequence;

    @Nullable
    static ResourceLocation resolve(@Nullable ResourceLocation pack, String name) {
        if (name.length() > 256) return null;
        if (name.indexOf(':') > 0) {
            ResourceLocation location = ResourceLocation.tryParse(name);
            if (location == null
                    || location.getPath().isEmpty()
                    || location.getPath().startsWith("/")
                    || location.getPath().contains("..")) return null;
            return location;
        }
        if (!TOWER_PACK.equals(pack)) return null;
        return SoundRegistry.TowerGhastVoices.EVENTS.get(name);
    }

    @Nullable
    static YsmEntitySound prepare(SoundKeyframeEvent<? extends YsmAnimatable<?>> event) {
        Entity entity = event.getEntity().getEntity();
        Minecraft client = Minecraft.getInstance();
        if (entity == null
                || client == null
                || client.level == null
                || entity.level() != client.level
                || entity.isRemoved()
                || entity.isSilent()
                || client.level.getEntity(entity.getId()) != entity) return null;
        long now = client.level.getGameTime();
        if (tick != now) {
            tick = now;
            started = 0;
        }
        if (started >= MAX_PER_TICK) return null;
        ResourceLocation location = resolve(event.getEntity().packId(), event.sound);
        if (location == null) return null;
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(location);
        if (sound == null) return null;
        SoundManager manager = client.getSoundManager();
        var files = manager.getSoundEvent(location);
        if (files == null || files.getWeight() <= 0) return null;
        started++;
        return new YsmEntitySound(manager, sound, entity, event.volume, event.pitch);
    }

    private YsmEntitySound(SoundManager manager, SoundEvent sound, Entity entity, float volume, float pitch) {
        super(
                sound,
                entity.getSoundSource(),
                volume,
                pitch,
                entity,
                ThreadLocalRandom.current().nextLong());
        this.manager = manager;
        this.sourceEntity = entity;
        this.packSequence = entity instanceof YsmPackUser user ? user.ysmPackSeq() : 0;
    }

    @Override
    public void tick() {
        // 即使实体离开视野、控制器不再更新，也不能将旧包的声音带入新包或其他世界。
        if (generation != YsmPacks.generation()
                || sourceEntity.level() != Minecraft.getInstance().level
                || sourceEntity instanceof YsmPackUser user && user.ysmPackSeq() != packSequence) {
            stop();
            return;
        }
        super.tick();
    }

    @Override
    public boolean active() {
        return !isStopped() && manager.isActive(this);
    }

    @Override
    public void start() {
        manager.play(this);
    }

    @Override
    public void cancel() {
        stop();
        manager.stop(this);
    }
}
