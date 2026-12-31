package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.item.GhastTrapProcess;
import com.dawnduskterminal.registry.SoundRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Map;

/** 工具沿用 066 的预热和停转音。通电阶段固定循环音量稳定的 trap_on2，避免随机选到带长尾的 trap_on3。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID, value = Dist.CLIENT)
public final class TowerToolTrapSound extends EntityBoundSoundInstance {
    private static final Map<Player, TowerToolTrapSound> PLAYING = new HashMap<>();
    private static final float VOLUME = 0.15F;
    private static final int FADE_TICKS = 6;
    // 服务端每四刻续播一次，另留三刻容纳封包间隔的波动。
    private static final int HOLD_TICKS = 7;
    // 暮色森林的停转音为 1.542 秒。原版将 066 的音高限制为两倍，故需要 16 刻。
    private static final int SPINDOWN_TICKS = 16;
    private final Player player;
    private final Envelope envelope = new Envelope();

    /** 仅衰减到静音时保留循环声源，停转音结束后才释放，以便短暂停顿后原位续播。 */
    static final class Envelope {
        private int remaining;
        private int gain;

        void pulse() {
            remaining = HOLD_TICKS;
        }

        boolean tick() {
            boolean startSpindown = remaining == 0;
            gain = remaining-- > 0 ? Math.min(gain + 1, FADE_TICKS) : Math.max(gain - 1, 0);
            return startSpindown;
        }

        float loopVolume() {
            return VOLUME * gain / FADE_TICKS;
        }

        float tailVolume() {
            return VOLUME * (FADE_TICKS - gain) / FADE_TICKS;
        }

        boolean finished() {
            return remaining < -SPINDOWN_TICKS;
        }
    }

    private TowerToolTrapSound(Player player) {
        super(
                SoundRegistry.TOWER_TOOL_TRAP_LOOP.get(),
                SoundSource.PLAYERS,
                0.0F,
                GhastTrapProcess.SOUND_PITCH,
                player,
                player.getId());
        this.player = player;
        looping = true;
    }

    public static void pulse(int playerId) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || !(client.level.getEntity(playerId) instanceof Player player)) return;
        var sound = PLAYING.get(player);
        var manager = client.getSoundManager();
        if (sound == null || sound.isStopped() || !manager.isActive(sound)) {
            sound = new TowerToolTrapSound(player);
            PLAYING.put(player, sound);
            manager.play(new EntityBoundSoundInstance(
                    GhastTrapProcess.TRAP_WARMUP_SOUND,
                    SoundSource.PLAYERS,
                    0.22F,
                    GhastTrapProcess.SOUND_PITCH,
                    player,
                    playerId));
            manager.play(sound);
        }
        sound.envelope.pulse();
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (isStopped()) return;
        if (envelope.tick()) {
            // 声音引擎正遍历活动声源，停转音应在下一刻加入。
            Minecraft.getInstance().getSoundManager().queueTickingSound(spindown());
        }
        volume = envelope.loopVolume();
        if (envelope.finished()) stop();
    }

    /** 停转期间若再次收到续播请求，沿用原声源并反向淡出停转音。 */
    private EntityBoundSoundInstance spindown() {
        return new EntityBoundSoundInstance(
                GhastTrapProcess.TRAP_SPINDOWN_SOUND,
                SoundSource.PLAYERS,
                envelope.tailVolume(),
                GhastTrapProcess.SOUND_PITCH,
                player,
                player.getId()) {
            @Override
            public void tick() {
                super.tick();
                volume = envelope.tailVolume();
                if (volume == 0.0F || TowerToolTrapSound.this.isStopped()) stop();
            }
        };
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (PLAYING.isEmpty()) return;
        var client = Minecraft.getInstance();
        PLAYING.entrySet().removeIf(entry -> {
            var sound = entry.getValue();
            if (entry.getKey().level() != client.level || !entry.getKey().isAlive()) sound.stop();
            return sound.isStopped() || !client.getSoundManager().isActive(sound);
        });
    }
}
