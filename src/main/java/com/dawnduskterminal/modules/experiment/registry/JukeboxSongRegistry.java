package com.dawnduskterminal.modules.experiment.registry;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.SoundRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.EitherHolder;
import net.minecraft.world.item.JukeboxPlayable;
import net.minecraft.world.item.JukeboxSong;

import java.util.List;

/**
 * 试验物品 095（镇魂曲）在唱片机中使用的歌曲条目。
 *
 * <p>每首曲目在数据包中均有独立的 {@code jukebox_song} 条目，物品通过
 * {@code minecraft:jukebox_playable} 组件引用该条目。条目与声音事件使用相同的资源标识
 * {@code dawnduskterminal:requiem/<曲名>}。{@link SoundRegistry#REQUIEM_TRACKS} 按
 * {@link #TRACK_NAMES} 的顺序注册声音事件。
 *
 * <p>本模组不放原版那支唱片音：唱片机的 {@code JukeboxSongPlayer} 会按
 * {@code SimpleSoundInstance.forJukeboxSong} 起一支音量 4.0、不循环的定位音，
 * 那既不是 32 格也不是循环，与 095 的功能合不上。客户端在
 * {@code client/LevelRendererJukeboxMixin} 里把这条播放路径接管掉，改用自己那支循环音，
 * 所以这里的 {@code sound_event} 只是「哪一支曲子」的记号，实际出声由客户端那一路负责
 */
public final class JukeboxSongRegistry {
    /** 曲目下标用于网络同步，新增曲目应追加至表尾，并同步更新 {@link SoundRegistry#REQUIEM_TRACK_TICKS}。 */
    public static final List<String> TRACK_NAMES = List.of(
            "bgmm3",
            "flower",
            "extendash",
            "requiem",
            "sirius",
            "nanana",
            "mice",
            "minecart",
            "sweden",
            "venus",
            "wethands",
            "find",
            "home",
            "mark",
            "radio",
            "step",
            "thread");

    /** 歌曲条目所在的路径前缀，与 {@link SoundRegistry} 里注册声音事件时的前缀同一个 */
    public static final String PATH_PREFIX = "requiem/";

    /** 某一支曲子的歌曲条目 id */
    public static ResourceKey<JukeboxSong> key(int track) {
        return ResourceKey.create(Registries.JUKEBOX_SONG, DawnDuskTerminal.id(PATH_PREFIX + TRACK_NAMES.get(track)));
    }

    /** 物品组件：指到某一支曲子，不在物品提示里多挂一行曲名（095 自己那行描述已经够用） */
    public static JukeboxPlayable playable(int track) {
        return new JukeboxPlayable(new EitherHolder<>(key(track)), false);
    }

    /** 随机一支，物品投入唱片机时用 */
    public static JukeboxPlayable random(RandomSource random) {
        return playable(random.nextInt(TRACK_NAMES.size()));
    }

    /** 这条歌曲属于镇魂曲时返回它的下标，其它唱片一律 -1 */
    public static int trackOf(Holder<JukeboxSong> song) {
        ResourceKey<JukeboxSong> key = song.unwrapKey().orElse(null);
        return key == null ? -1 : trackOf(key);
    }

    /** 同上，按条目 id 认 */
    public static int trackOf(ResourceKey<JukeboxSong> key) {
        if (!DawnDuskTerminal.MOD_ID.equals(key.location().getNamespace())) {
            return -1;
        }
        String path = key.location().getPath();
        if (!path.startsWith(PATH_PREFIX)) {
            return -1;
        }
        return TRACK_NAMES.indexOf(path.substring(PATH_PREFIX.length()));
    }

    private JukeboxSongRegistry() {}
}
