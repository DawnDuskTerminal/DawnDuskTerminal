package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.modules.experiment.entity.ExpowheelEntity;
import com.dawnduskterminal.modules.experiment.entity.ExpowheelRingEntity;
import com.dawnduskterminal.registry.SoundRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** 飞轮持续音跟随弹体移动，在 48 格内线性衰减。 */
public final class ExpowheelSoundInstance extends EntityBoundSoundInstance {
    public static final float VOLUME = 1.0F;
    private static final double RANGE = 48.0D;

    // expowheel_ambient.ogg 时长为 9.984 秒。与 055 相同，在上一遍结束前一秒开始下一遍。
    private static final int AMBIENT_TICKS = 200;
    private static final int OVERLAP_TICKS = 20;
    private final Entity wheel;
    private final boolean single;
    private int remainingTicks;

    ExpowheelSoundInstance(Entity wheel) {
        super(
                wheel instanceof ExpowheelRingEntity ring && !ring.continuous()
                        ? SoundRegistry.EXPOWHEEL_RING.get()
                        : SoundRegistry.EXPOWHEEL_AMBIENT.get(),
                SoundSource.PLAYERS,
                VOLUME,
                1.0F,
                wheel,
                wheel.getId());
        this.wheel = wheel;
        single = wheel instanceof ExpowheelRingEntity ring && !ring.continuous();
        remainingTicks =
                wheel instanceof ExpowheelRingEntity ? (single ? 40 : AMBIENT_TICKS) : ExpowheelEntity.LIFETIME_TICKS;
        this.attenuation = SoundInstance.Attenuation.NONE;
    }

    // 排队中的续播实例尚无声道，须同时阻止其在下一次声音更新时启动。
    void cancel() {
        stop();
        Minecraft.getInstance().getSoundManager().stop(this);
    }

    @Override
    public boolean canPlaySound() {
        return super.canPlaySound() && !isStopped() && (single || !wheel.isRemoved());
    }

    @Override
    public void tick() {
        if (--remainingTicks <= 0
                || Minecraft.getInstance().player == null
                || wheel.level() != Minecraft.getInstance().level) {
            stop();
            return;
        }
        // 单击音效随飞轮移动，回收后在投掷者处保留原有的淡出段。
        if (single && wheel.isRemoved() && wheel instanceof ExpowheelRingEntity ring) {
            var owner = ring.getOwner();
            if (owner != null && !owner.isRemoved()) {
                x = owner.getX();
                y = owner.getY(0.5);
                z = owner.getZ();
            }
        } else {
            super.tick();
        }
        if (!isStopped()
                && remainingTicks == OVERLAP_TICKS
                && wheel instanceof ExpowheelRingEntity ring
                && ring.continuous()) {
            ExpowheelSounds.queueNext(ring);
        }
    }

    @Override
    public float getVolume() {
        Player listener = Minecraft.getInstance().player;
        if (listener == null) {
            return 0.0F;
        }
        double distance = Math.sqrt(listener.distanceToSqr(x, y, z));
        return VOLUME * (float) Mth.clamp(1.0D - distance / RANGE, 0.0D, 1.0D);
    }
}
