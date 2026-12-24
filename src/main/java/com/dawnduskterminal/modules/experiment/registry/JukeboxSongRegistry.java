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
 * 试验物品 095（镇魂曲）放进唱片机时用的那六条 {@code jukebox_song}
 *
 * <p>1.21.1 的唱片机是数据驱动的：一条 {@code jukebox_song} 是一个数据包注册项，物品靠
 * {@code minecraft:jukebox_playable} 组件指过去。所以六支曲子要六条条目，条目 id 与对应的声音事件
 * 完全相同（{@code dawnduskterminal:requiem/<名字>}），这样「下标 → 歌曲 → 声音」三者一一对得上，
 * 不需要另立一张平行表。名字的唯一来源就是 {@link #TRACK_NAMES}，
 * {@link SoundRegistry#REQUIEM_TRACKS} 也按这张表注册
 *
 * <p>本模组不放原版那支唱片音：唱片机的 {@code JukeboxSongPlayer} 会按
 * {@code SimpleSoundInstance.forJukeboxSong} 起一支音量 4.0、不循环的定位音，
 * 那既不是 32 格也不是循环，与 095 的功能合不上。客户端在
 * {@code client/LevelRendererJukeboxMixin} 里把这条播放路径接管掉，改用自己那支循环音，
 * 所以这里的 {@code sound_event} 只是「哪一支曲子」的记号，实际出声由客户端那一路负责
 */
public final class JukeboxSongRegistry {
    /** 六支曲子的名字，也是它们的声音事件与歌曲条目的路径后缀 */
    public static final List<String> TRACK_NAMES =
            List.of("bgmm3", "flower", "extendash", "requiem", "sirius", "nanana");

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
