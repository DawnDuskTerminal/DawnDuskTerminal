package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Map;

/** 每位使用者保留一个循环声源，连续挖掘和短暂中断均不重新起音。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID, value = Dist.CLIENT)
public final class TowerToolTrapSound extends EntityBoundSoundInstance {
    private static final Map<Player, TowerToolTrapSound> PLAYING = new HashMap<>();
    private static final float VOLUME = 0.22F;
    private int remaining;

    private TowerToolTrapSound(Player player) {
        super(ModSounds.TRAP_ON_3.get(), SoundSource.PLAYERS, 0.0F, 1.0F, player, player.getId());
        looping = true;
    }

    public static void pulse(int playerId) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || !(client.level.getEntity(playerId) instanceof Player player)) return;
        var sound = PLAYING.get(player);
        if (sound == null || sound.isStopped()) {
            sound = new TowerToolTrapSound(player);
            PLAYING.put(player, sound);
            client.getSoundManager().play(sound);
        }
        sound.remaining = 7;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        volume = remaining-- > 0 ? Mth.approach(volume, VOLUME, VOLUME / 4) : Mth.approach(volume, 0.0F, VOLUME / 6);
        if (volume == 0.0F) stop();
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (PLAYING.isEmpty()) return;
        var client = Minecraft.getInstance();
        PLAYING.entrySet().removeIf(entry -> {
            var sound = entry.getValue();
            if (entry.getKey().level() != client.level) sound.stop();
            return sound.isStopped() || !client.getSoundManager().isActive(sound);
        });
    }
}
