package com.dawnduskterminal.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.ModDimensions;
import com.dawnduskterminal.registry.ModSounds;
import com.dawnduskterminal.world.ChronoMusicRegion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.Musics;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

/** 背景音乐由原版音乐管理器播放，场景变化只影响下一次抽取。 */
public final class ChronoMusic {
    private static final Music GENERAL = Musics.createGameMusic(ModSounds.MUSIC_GENERAL);
    private static final Music DAWN = Musics.createGameMusic(ModSounds.MUSIC_POLAR_DAWN);
    private static final Music DUSK = Musics.createGameMusic(ModSounds.MUSIC_POLAR_DUSK);
    private static final Music SKY = Musics.createGameMusic(ModSounds.MUSIC_SKY);
    private static final Music UNDERGROUND = Musics.createGameMusic(ModSounds.MUSIC_UNDERGROUND);
    private static final Music DEEP = Musics.createGameMusic(ModSounds.MUSIC_DEEP);
    private static final Music FIRST_SUN = new Music(ModSounds.MUSIC_FIRST_SUN, 0, 0, false);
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
                || !client.level.dimension().equals(ModDimensions.CHRONO)) {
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
                var region = ChronoMusicRegion.at(client.level, client.player.blockPosition());
                event.setMusic(
                        switch (region) {
                            case POLAR_DAWN -> DAWN;
                            case POLAR_DUSK -> DUSK;
                            case SKY -> SKY;
                            case UNDERGROUND -> UNDERGROUND;
                            case DEEP -> DEEP;
                            case GENERAL -> GENERAL;
                        });
            }
        }
    }

    private static boolean isChronoMusic(SoundInstance sound) {
        var id = sound.getLocation();
        return DawnDuskTerminal.MOD_ID.equals(id.getNamespace()) && id.getPath().startsWith("music.");
    }
}
