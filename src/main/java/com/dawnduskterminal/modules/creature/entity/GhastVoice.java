package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * 恶魂变体共用的那一声
 *
 * <p>原版恶魂的蓄力与喷吐走 {@code levelEvent(1015 / 1016)}，客户端 {@code LevelRenderer}
 * 直接播原版音效，模组没有钩子可拦；所以恶魂变体的这几声都由实体自己播，位置取实体当前位置
 */
public final class GhastVoice {
    /**
     * 音量取原版恶魂 {@code Ghast#getSoundVolume()} 的那个 5
     *
     * <p>那个方法是 {@code protected}，跨类读不到；两个恶魂变体都继承 {@code Ghast}，
     * 值恒为同一个常数
     */
    public static final float VOLUME = 5.0F;

    /**
     * 恶魂史莱姆两个形态的音量，取恶果常驻音的 {@link GhastFruityEntity#VOICE_VOLUME}（24 格）
     *
     * <p>史莱姆本体的常驻音、受伤、死亡走 {@code Slime#getSoundVolume()}（0.4 × 体型），本来就短；
     * 过长的是继承恶魂的那几路：蓄力与喷吐走 {@link #VOLUME} 的 80 格，
     * 小形态的常驻音、受伤、死亡继承 {@code Ghast} 的 5，也是 80 格。
     * 史莱姆不是四格见方的恶魂，这几声一律按恶果的常驻音收。
     */
    public static final float SLIME_VOLUME = GhastFruityEntity.VOICE_VOLUME;

    /** 该实体播那一声时的音量：恶魂史莱姆两个形态收窄，其余恶魂系不变 */
    public static float volumeFor(LivingEntity entity) {
        return entity instanceof GhaslimeEntity || entity instanceof GhaslimeHatchling ? SLIME_VOLUME : VOLUME;
    }

    public static void playVoice(LivingEntity ghast, SoundEvent sound) {
        playVoice(ghast, sound, volumeFor(ghast));
    }

    public static void playVoice(LivingEntity ghast, SoundEvent sound, float volume) {
        if (ghast.isSilent()) {
            return;
        }
        ghast.level()
                .playSound(null, ghast.getX(), ghast.getY(), ghast.getZ(), sound, SoundSource.HOSTILE, volume, 1.0F);
    }

    private GhastVoice() {}
}
