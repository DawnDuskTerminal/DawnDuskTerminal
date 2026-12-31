package com.dawnduskterminal.modules.experiment.e095.client;

import com.dawnduskterminal.registry.SoundRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/**
 * 唱片机那边「哪台机器在放哪一支」的那张表：一台机器一支
 *
 * <p>原版那条路（{@code JukeboxSongPlayer} → 1010 → {@code LevelRenderer#playJukeboxSong}）只发一次，
 * 客户端据此起一支一次性定位音。这里把它换成自己的循环音：位置从 1010 那一颗包里的方块坐标来，
 * 曲子下标从歌曲条目 id 来（条目 id 与声音事件 id 相同，见 {@code JukeboxSongRegistry}），
 * 停止照样认 1011
 *
 * <p>原版 {@code playJukeboxSong} 里还有两个附带效果，一并照抄：左下角那条「正在播放」，
 * 以及 3 格内鹦鹉跟着起舞。换曲子的时候不再重发标题——标题由 1010 那一次定下
 */
public final class JukeboxRequiemSounds {
    private static final Map<BlockPos, JukeboxRequiemSound> ACTIVE = new HashMap<>();

    private JukeboxRequiemSounds() {}

    /** 起一支；同一台机器已经有一支在放就先收掉 */
    public static void play(BlockPos pos, int track, @Nullable Component title) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        BlockPos key = pos.immutable();
        stop(key);
        if (level == null) {
            return;
        }
        SoundEvent event = SoundRegistry.requiemTrack(track);
        if (event == null) {
            return;
        }
        if (title != null) {
            minecraft.gui.setNowPlaying(title);
        }
        for (LivingEntity nearby : level.getEntitiesOfClass(LivingEntity.class, new AABB(key).inflate(3.0D))) {
            nearby.setRecordPlayingNearby(key, true);
        }
        JukeboxRequiemSound instance = new JukeboxRequiemSound(key, track, event);
        ACTIVE.put(key, instance);
        // 走 queueTickingSound：换曲发生在引擎遍历 tickingSounds 的那一拍里，
        // 直接 play 会把新的一支加进同一个 List，当场 ConcurrentModificationException
        minecraft.getSoundManager().queueTickingSound(instance);
    }

    /** 这一支放满两遍之后换下一支；由 {@link JukeboxRequiemSound#tick()} 调 */
    static void advance(BlockPos pos, int current) {
        JukeboxRequiemSound existing = ACTIVE.get(pos);
        if (existing == null || existing.isStopped()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            stop(pos);
            return;
        }
        play(pos, SoundRegistry.nextRequiemTrack(current, level.getRandom()), null);
    }

    /** 收掉某台机器那一支 */
    public static void stop(BlockPos pos) {
        JukeboxRequiemSound instance = ACTIVE.remove(pos.immutable());
        if (instance != null) {
            instance.end();
        }
    }

    /** 断开连接时整批清掉：换存档之后不会再有哪一方来发 1011 */
    public static void clear() {
        ACTIVE.values().forEach(JukeboxRequiemSound::end);
        ACTIVE.clear();
    }
}
