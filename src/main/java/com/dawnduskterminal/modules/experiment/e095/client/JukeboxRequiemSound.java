package com.dawnduskterminal.modules.experiment.e095.client;

import com.dawnduskterminal.registry.SoundRegistry;
import net.minecraft.client.Minecraft;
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
    // 排队当刻声音可能尚未激活，此时不能因检测不到播放状态而重复排队。
    private final int queuedAt = Minecraft.getInstance().gui.getGuiTicks();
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
        if (Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.RECORDS) == 0.0F) {
            this.end();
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

    /** 静音时引擎可能拒绝起音，恢复音量后应继续当前选曲，不得重播首曲。 */
    JukeboxRequiemSound resumeIfSilent(Minecraft minecraft) {
        var manager = minecraft.getSoundManager();
        if (minecraft.gui.getGuiTicks() == this.queuedAt
                || minecraft.options.getSoundSourceVolume(SoundSource.RECORDS) == 0.0F
                || minecraft.options.getSoundSourceVolume(SoundSource.MASTER) == 0.0F
                || (!this.isStopped() && manager.isActive(this))) {
            return this;
        }
        this.end();
        var replacement = new JukeboxRequiemSound(this.pos, this.track, SoundRegistry.requiemTrack(this.track));
        manager.queueTickingSound(replacement);
        return replacement;
    }

    /** 已排队的声音可能在唱片取出之后才获得声道。 */
    @Override
    public boolean canPlaySound() {
        return !this.isStopped();
    }

    void end() {
        this.stop();
        Minecraft.getInstance().getSoundManager().stop(this);
    }

    BlockPos pos() {
        return this.pos;
    }
}
