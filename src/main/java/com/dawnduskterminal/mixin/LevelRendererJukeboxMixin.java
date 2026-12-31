package com.dawnduskterminal.mixin;

import com.dawnduskterminal.modules.experiment.e095.client.JukeboxRequiemSounds;
import com.dawnduskterminal.modules.experiment.registry.JukeboxSongRegistry;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.item.JukeboxSong;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 唱片机那边改成放自己那支循环音
 *
 * <p>原版 {@code playJukeboxSong} 拿 {@code SimpleSoundInstance.forJukeboxSong} 起一支音量 4.0、
 * 不循环、按 {@code attenuation_distance} 线性衰减的定位音。按此方式播放 095 的曲目时，可听半径为 128 格。
 * 095 要的是 32 格、循环、每两遍换一支，所以这里在开头就接管：曲子属于镇魂曲时改由
 * {@link JukeboxRequiemSounds} 起音，并把原版那一条取消；别的唱片一律放行
 *
 * <p>{@code stopJukeboxSong} 那边补一刀：自己起的那支不在原版 {@code playingJukeboxSongs} 表里，
 * 1011 来的时候原版只会收它自己那一支，我们这一支得自己收
 */
@Mixin(LevelRenderer.class)
public final class LevelRendererJukeboxMixin {
    @Inject(method = "playJukeboxSong", at = @At("HEAD"), cancellable = true)
    private void ddt$playRequiem(Holder<JukeboxSong> song, BlockPos pos, CallbackInfo ci) {
        int track = JukeboxSongRegistry.trackOf(song);
        if (track < 0) {
            return;
        }
        JukeboxRequiemSounds.play(pos, track, song.value().description());
        ci.cancel();
    }

    @Inject(method = "stopJukeboxSong", at = @At("HEAD"))
    private void ddt$stopRequiem(BlockPos pos, CallbackInfo ci) {
        JukeboxRequiemSounds.stop(pos);
    }
}
