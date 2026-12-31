package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.client.animation.functions.physics.IPhysics;
import com.dawnduskterminal.config.DdtConfig;
import it.unimi.dsi.fastutil.objects.Object2ReferenceOpenHashMap;
import org.jetbrains.annotations.Nullable;

/**
 * 同名滤波器共享状态。普通通道按帧推进，短循环指令则按事件时刻推进，以免跨圈时覆盖中间输入。
 *
 * <p>步长再乘一个配置倍率 {@code render.ribbon_speed}：模型包把弹簧频率写死在表达式里
 * （高塔恶魂的布条是 2 Hz），有的模型看起来偏快，这个倍率就是唯一的旋钮。默认 1.0 等于 YSM 的表现。
 */
public class PhysicsManager {
    private final Object2ReferenceOpenHashMap<String, Channel> channels = new Object2ReferenceOpenHashMap<>(16);
    private double frameTime;
    private double secondsPerTick;

    private final class Channel {
        final IPhysics physics;
        double time;
        // 补发事件的采样时刻可能早于当前帧，因此事件驱动的通道不能随帧提前积分。
        boolean eventDriven;

        Channel(IPhysics physics, double time, boolean eventDriven) {
            this.physics = physics;
            this.time = time;
            this.eventDriven = eventDriven;
        }

        void advance(double next) {
            if (next <= time) return;
            if (secondsPerTick == 0) secondsPerTick = DdtConfig.ribbonSpeed() / 20;
            physics.update((float) ((next - time) * secondsPerTick));
            time = next;
        }
    }

    public void update(double seekTime) {
        if (!Double.isFinite(seekTime) || seekTime <= frameTime) return;
        frameTime = seekTime;
        secondsPerTick = 0;
        for (Channel channel : channels.values()) {
            if (!channel.eventDriven) channel.advance(seekTime);
        }
    }

    public void put(String key, IPhysics physics, @Nullable FrameMotion.Input event) {
        channels.put(key, new Channel(physics, event == null ? frameTime : event.seekTime(), event != null));
    }

    @Nullable
    public IPhysics sample(String key, @Nullable FrameMotion.Input event) {
        Channel channel = channels.get(key);
        if (channel == null) return null;
        // 先用上一份输入积分至本次采样点，再由调用方写入新参数。同刻多次读取不推进时间。
        channel.advance(event == null ? frameTime : event.seekTime());
        channel.eventDriven = event != null;
        return channel.physics;
    }

    @Nullable
    public IPhysics get(String key) {
        Channel channel = channels.get(key);
        return channel == null ? null : channel.physics;
    }

    public void reset() {
        frameTime = 0;
        secondsPerTick = 0;
        channels.clear();
    }
}
