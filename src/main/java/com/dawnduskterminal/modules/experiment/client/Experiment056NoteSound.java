package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.modules.experiment.block.Experiment056Block;
import com.dawnduskterminal.modules.experiment.block.entity.Experiment056BlockEntity;
import com.dawnduskterminal.modules.experiment.network.Experiment056NotePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * 一条正在播放的音。音高与音量由服务端算好随包下发，客户端只负责播放与淡出。
 */
public final class Experiment056NoteSound extends AbstractTickableSoundInstance {
    private final Experiment056BlockEntity source;
    private final int revision;
    private final int duration;
    private final float baseVolume;
    private int age;

    private Experiment056NoteSound(
            Experiment056BlockEntity source, int revision, SoundEvent sound, float pitch, float volume, int duration) {
        super(sound, SoundSource.RECORDS, RandomSource.create());
        this.source = source;
        this.revision = revision;
        this.duration = duration;
        this.baseVolume = volume;
        this.pitch = pitch;
        this.volume = volume;
        this.x = source.getBlockPos().getX() + 0.5;
        this.y = source.getBlockPos().getY() + 0.5;
        this.z = source.getBlockPos().getZ() + 0.5;
    }

    public static void handle(Experiment056NotePayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || !(level.getBlockEntity(payload.pos()) instanceof Experiment056BlockEntity source)) {
            return;
        }
        int revision = source.advanceSoundRevision();
        if (payload.ticks() <= 0
                || payload.pitch() <= 0.0F
                || !source.getBlockState().getValue(Experiment056Block.ENABLED)) {
            return;
        }
        minecraft
                .getSoundManager()
                .play(new Experiment056NoteSound(
                        source, revision, payload.sound().value(), payload.pitch(), payload.volume(), payload.ticks()));
    }

    @Override
    public void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        if (++age >= duration
                || level != source.getLevel()
                || source.isRemoved()
                || revision != source.soundRevision()
                || !source.getBlockState().getValue(Experiment056Block.ENABLED)) {
            stop();
            return;
        }
        int fadeTicks = Math.max(1, Math.min(3, duration / 4));
        volume = baseVolume * Math.min(1.0F, (duration - age) / (float) fadeTicks);
    }
}
