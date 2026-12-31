package com.dawnduskterminal.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.DimensionRegistry;
import com.dawnduskterminal.registry.SoundRegistry;
import com.dawnduskterminal.world.ChronoMusicRegion;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.Musics;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

/** 背景音乐由原版音乐管理器播放，场景变化只影响下一次抽取。 */
public final class ChronoMusic {
    private static final Music GENERAL = Musics.createGameMusic(SoundRegistry.MUSIC_GENERAL);
    private static final RandomSource RANDOM = RandomSource.create();
    private static final Music FIRST_SUN = new Music(SoundRegistry.MUSIC_FIRST_SUN, 0, 0, false);
    private static final FirstSunTransition TRANSITION = new FirstSunTransition();

    private ChronoMusic() {}

    public static void firstDawn() {
        TRANSITION.request();
    }

    static void clear() {
        TRANSITION.clear();
    }

    static void select(SelectMusicEvent event) {
        Minecraft client = Minecraft.getInstance();
        SoundInstance playing = event.getPlayingMusic();
        if (client.player == null
                || client.level == null
                || !client.level.dimension().equals(DimensionRegistry.CHRONO)) {
            if (playing != null && (TRANSITION.fading() || isChronoMusic(playing))) {
                event.setMusic(null);
            }
            clear();
            return;
        }
        if (client.screen != null && client.screen.getBackgroundMusic() != null) return;

        SoundEngine engine = client.getSoundManager().soundEngine;
        var channel = playing == null ? null : engine.instanceToChannel.get(playing);
        switch (TRANSITION.tick(playing != null, channel != null && !channel.isStopped())) {
            case FADE -> {
                // 只修改旧曲所在的通道，玩家的音量设置及其他声音保持不变。
                float volume = engine.calculateVolume(playing) * TRANSITION.gain();
                channel.execute(source -> source.setVolume(volume));
                event.overrideMusic(GENERAL);
            }
            // 空选曲会让原版停止旧曲并清零等待时间，下一刻即可播放首访曲。
            case STOP -> event.overrideMusic(null);
            case PLAY -> event.overrideMusic(FIRST_SUN);
            case NORMAL -> {
                if (event.getMusic() == null) return;
                // 选曲事件每刻触发。等待期间只维持原版间隔，到期后才按当前位置选组。
                if (client.getMusicManager().nextSongDelay > 0
                        || (playing != null && client.getSoundManager().isActive(playing))) {
                    event.setMusic(GENERAL);
                    return;
                }
                var region = ChronoMusicRegion.at(client.level, client.player.blockPosition());
                var pool = Util.getRandom(SoundRegistry.musicPools(region), RANDOM);
                event.setMusic(Musics.createGameMusic(pool));
            }
        }
    }

    private static boolean isChronoMusic(SoundInstance sound) {
        var id = sound.getLocation();
        return DawnDuskTerminal.MOD_ID.equals(id.getNamespace()) && id.getPath().startsWith("music.");
    }
}
