package com.dawnduskterminal.modules.equipment.client;

import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.modules.equipment.item.GreatHornItem;
import com.dawnduskterminal.registry.SoundRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Map;

/** 每位吹奏者共用一个随身声源，音频缓冲区连续循环，粉碎方块时不重新起音。 */
public final class GreatHornSound extends EntityBoundSoundInstance {
    private static final Map<Player, GreatHornSound> PLAYING = new HashMap<>();
    private final Player player;

    private GreatHornSound(Player player) {
        super(SoundRegistry.GREAT_HORN.get(), SoundSource.PLAYERS, 0.0F, 1.0F, player, player.getId());
        this.player = player;
        looping = true;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    private static boolean blowing(Player player) {
        return player.isUsingItem()
                && player.getItemInHand(player.getUsedItemHand()).is(Weapons.GREAT_HORN.get())
                && player.isAlive()
                && !player.isSilent();
    }

    public static void onTick(ClientTickEvent.Post event) {
        var client = Minecraft.getInstance();
        if (client.level == null || client.isPaused()) return;
        var sounds = client.getSoundManager();
        PLAYING.values().removeIf(sound -> sound.isStopped() || !sounds.isActive(sound));
        if (client.options.getSoundSourceVolume(SoundSource.MASTER) == 0
                || client.options.getSoundSourceVolume(SoundSource.PLAYERS) == 0) return;

        // 使用状态和使用手由原版同步，旁观者也能听见途中进入追踪范围的吹奏者。
        for (Player player : client.level.players()) {
            if (!blowing(player) || PLAYING.containsKey(player)) continue;
            var sound = new GreatHornSound(player);
            PLAYING.put(player, sound);
            sounds.play(sound);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (player.level() != Minecraft.getInstance().level || !player.isAlive() || player.isSilent()) {
            stop();
            return;
        }
        if (blowing(player)) {
            volume = Mth.clamp(player.getTicksUsingItem() / (float) GreatHornItem.CHARGE_TICKS, 0.0F, 1.0F);
            return;
        }
        volume = Mth.approach(volume, 0.0F, 0.35F);
        if (volume == 0.0F) stop();
    }

    public static void clear() {
        PLAYING.values().forEach(GreatHornSound::stop);
        PLAYING.clear();
    }
}
