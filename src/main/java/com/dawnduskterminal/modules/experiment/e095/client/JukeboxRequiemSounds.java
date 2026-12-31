package com.dawnduskterminal.modules.experiment.e095.client;

import com.dawnduskterminal.modules.experiment.e095.network.JukeboxRequiemPayload;
import com.dawnduskterminal.modules.experiment.registry.JukeboxSongRegistry;
import com.dawnduskterminal.registry.SoundRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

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
    private static final int TIMEOUT_TICKS = 60;
    private static final Map<BlockPos, Playback> ACTIVE = new HashMap<>();

    private static final class Playback {
        final ClientLevel level;
        final int initialTrack;
        JukeboxRequiemSound sound;
        int remainingTicks;

        Playback(ClientLevel level, int initialTrack, JukeboxRequiemSound sound, boolean expectsSnapshots) {
            this.level = level;
            this.initialTrack = initialTrack;
            this.sound = sound;
            this.remainingTicks = expectsSnapshots ? TIMEOUT_TICKS : -1;
        }
    }

    public static void refresh(JukeboxRequiemPayload payload, Connection source) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        var connection = minecraft.getConnection();
        BlockPos pos = payload.pos();
        int track = payload.track();
        if (level == null
                || connection == null
                || connection.getConnection() != source
                || !connection.hasChannel(JukeboxRequiemPayload.TYPE)
                || !level.dimension().equals(payload.dimension())
                || track < 0
                || track >= JukeboxSongRegistry.TRACK_NAMES.size()
                || !level.isLoaded(pos)
                || !level.getBlockState(pos).is(Blocks.JUKEBOX)
                || level.registryAccess()
                        .registryOrThrow(Registries.JUKEBOX_SONG)
                        .getHolder(JukeboxSongRegistry.key(track))
                        .isEmpty()) {
            return;
        }
        Playback playback = ACTIVE.get(pos);
        if (playback != null && playback.level == level && playback.initialTrack == track) {
            playback.remainingTicks = TIMEOUT_TICKS;
            playback.sound = playback.sound.resumeIfSilent(minecraft);
            return;
        }
        play(pos, track, null);
    }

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
        var connection = minecraft.getConnection();
        boolean expectsSnapshots = connection != null && connection.hasChannel(JukeboxRequiemPayload.TYPE);
        ACTIVE.put(key, new Playback(level, track, instance, expectsSnapshots));
        // 走 queueTickingSound：换曲发生在引擎遍历 tickingSounds 的那一拍里，
        // 直接 play 会把新的一支加进同一个 List，当场 ConcurrentModificationException
        minecraft.getSoundManager().queueTickingSound(instance);
    }

    /** 这一支放满两遍之后换下一支；由 {@link JukeboxRequiemSound#tick()} 调 */
    static void advance(BlockPos pos, int current) {
        Playback existing = ACTIVE.get(pos);
        if (existing == null || existing.sound.isStopped()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level != existing.level) {
            stop(pos);
            return;
        }
        int next = SoundRegistry.nextRequiemTrack(current, level.getRandom());
        SoundEvent event = SoundRegistry.requiemTrack(next);
        if (event == null) {
            stop(pos);
            return;
        }
        existing.sound.end();
        existing.sound = new JukeboxRequiemSound(pos, next, event);
        minecraft.getSoundManager().queueTickingSound(existing.sound);
    }

    /** 收掉某台机器那一支 */
    public static void stop(BlockPos pos) {
        Playback playback = ACTIVE.remove(pos);
        if (playback != null) {
            playback.sound.end();
        }
    }

    /** 由客户端计时，避免静音或声道不可用时循环音无法到期。 */
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.isPaused()) {
            return;
        }
        stopIf(playback -> playback.level != minecraft.level
                || !playback.level.isLoaded(playback.sound.pos())
                || (playback.remainingTicks > 0 && --playback.remainingTicks == 0));
    }

    public static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel level) {
            stopIf(playback -> playback.level == level);
        }
    }

    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel level) {
            long chunk = event.getChunk().getPos().toLong();
            stopIf(playback -> playback.level == level && ChunkPos.asLong(playback.sound.pos()) == chunk);
        }
    }

    private static void stopIf(Predicate<Playback> condition) {
        ACTIVE.values().removeIf(playback -> {
            if (!condition.test(playback)) {
                return false;
            }
            playback.sound.end();
            return true;
        });
    }

    /** 断开连接时整批清掉：换存档之后不会再有哪一方来发 1011 */
    public static void clear() {
        ACTIVE.values().forEach(playback -> playback.sound.end());
        ACTIVE.clear();
    }
}
