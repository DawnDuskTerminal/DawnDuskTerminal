package com.dawnduskterminal.modules.experiment.e095.client;

import com.dawnduskterminal.registry.SoundRegistry;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * 唱片机里那支循环音：位置钉在唱片机上，循环放一支曲子，放满两遍通知外面换下一支
 *
 * <p>基类选 {@link AbstractTickableSoundInstance}：位置是死的，不需要每帧跟谁走，
 * 只要引擎每 tick 喊一声就能数遍数。原版唱片机自己那支音（{@code SimpleSoundInstance.forJukeboxSong}）
 * 不循环、音量 4.0，也就是 64 到 128 格的线性衰减，与 095 的 32 格对不上，
 * 所以这条播放路径整个由 {@link JukeboxRequiemSounds} 接管，见
 * {@code mixin/LevelRendererJukeboxMixin}
 *
 * <p>音量 1.0、音源 {@link SoundSource#RECORDS}，与手持版 {@link RequiemSoundInstance} 同一副参数：
 * 32 格那条线由 {@code sounds.json} 里每支曲子的 {@code attenuation_distance: 32} 定
 */
public final class JukeboxRequiemSound extends AbstractTickableSoundInstance {
    public static final float VOLUME = 1.0F;

    private final BlockPos pos;
    private final int track;
    private int ticksPlayed;

    JukeboxRequiemSound(BlockPos pos, int track, SoundEvent event) {
        super(event, SoundSource.RECORDS, SoundInstance.createUnseededRandom());
        this.pos = pos;
        this.track = track;
        this.volume = VOLUME;
        this.pitch = 1.0F;
        this.x = (double) pos.getX() + 0.5D;
        this.y = (double) pos.getY() + 0.5D;
        this.z = (double) pos.getZ() + 0.5D;
        // 循环靠这一个字段：流式音频那条路会把它包成 LoopingAudioStream
        this.looping = true;
    }

    @Override
    public void tick() {
        if (this.isStopped()) {
            return;
        }
        int loopTicks = SoundRegistry.requiemTrackTicks(this.track);
        if (loopTicks <= 0) {
            return;
        }
        if (++this.ticksPlayed >= loopTicks * SoundRegistry.REQUIEM_LOOPS_PER_TRACK) {
            JukeboxRequiemSounds.advance(this.pos, this.track);
        }
    }

    /** 收声：引擎在下一帧看到 {@code isStopped()} 就把声道停掉，并从可 tick 的表里摘掉 */
    void end() {
        this.stop();
    }

    BlockPos pos() {
        return this.pos;
    }
}
