package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.geckolib3.core.controller.AnimationController;
import com.dawnduskterminal.geckolib3.core.event.SoundKeyframeEvent;
import com.dawnduskterminal.geckolib3.core.molang.context.IContext;
import com.dawnduskterminal.molang.runtime.ExecutionContext;
import com.dawnduskterminal.molang.runtime.Function.ArgumentCollection;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.LongSupplier;

/** 同一实体的各动画层共用播放限额，但声音标识仅在当前控制器的当前一圈内有效。 */
final class YsmSounds<T extends YsmAnimatable<?>> implements AnimationController.ISoundListener<T> {
    private static final int MAX_PER_TICK = 8;
    private static final int MAX_ACTIVE = 16;
    private static final float MAX_VOLUME = 4;
    private static final float MAX_PITCH = 2;
    private final LongSupplier clock;
    private final Function<SoundKeyframeEvent<T>, Voice> prepare;
    private final List<Playing> playing = new ArrayList<>();
    private long tick;
    // 此计数仅限制当前动画实例，所有实例共享的每刻配额由实体音效层另行检查。
    private int started;

    interface Voice {
        boolean active();

        void start();

        void cancel();
    }

    private record Playing(@Nullable AnimationController<?> owner, String id, Voice voice) {}

    YsmSounds(LongSupplier clock, Function<SoundKeyframeEvent<T>, Voice> prepare) {
        this.clock = clock;
        this.prepare = prepare;
    }

    static Object play(ExecutionContext<?> ctx, ArgumentCollection args) {
        if (args.size() != 5 || !(ctx.entity() instanceof IContext<?> context)) return null;
        var frame = context.animationControllerContext();
        if (frame == null || frame.timelineController() == null) return null;
        String id = soundId(args.getValue(ctx, 0));
        String name = args.getAsString(ctx, 1);
        Object force = args.getValue(ctx, 2);
        Object volume = args.getValue(ctx, 3);
        Object pitch = args.getValue(ctx, 4);
        if (id == null
                || name == null
                || name.isBlank()
                || !(volume instanceof Number v)
                || !(pitch instanceof Number p)) return null;
        boolean replay;
        if (force instanceof Boolean flag) replay = flag;
        else if (force instanceof Number n && (n.doubleValue() == 0 || n.doubleValue() == 1))
            replay = n.doubleValue() == 1;
        else return null;
        float gain = v.floatValue();
        float speed = p.floatValue();
        if (gain > 0 && gain <= MAX_VOLUME && speed > 0 && speed <= MAX_PITCH) {
            frame.playSound(name, id, replay, gain, speed);
        }
        return null;
    }

    static Object stop(ExecutionContext<?> ctx, ArgumentCollection args) {
        if (args.size() != 1 || !(ctx.entity() instanceof IContext<?> context)) return null;
        var frame = context.animationControllerContext();
        if (frame == null || frame.timelineController() == null) return null;
        String id = soundId(args.getValue(ctx, 0));
        if (id != null && !id.equals("0")) frame.timelineController().stopSound(id);
        return null;
    }

    @Nullable
    private static String soundId(Object value) {
        if (value instanceof Number number && number.doubleValue() == 0) return "0";
        return value instanceof String id && !id.isBlank() && id.length() <= 128 ? id : null;
    }

    @Override
    public void playSound(SoundKeyframeEvent<T> event) {
        long now = clock.getAsLong();
        if (tick != now) {
            tick = now;
            started = 0;
        }
        if (started >= MAX_PER_TICK) return;
        playing.removeIf(sound -> !sound.voice.active());
        Playing previous = null;
        if (!event.id.equals("0")) {
            for (Playing sound : playing) {
                if (sound.owner == event.getController() && sound.id.equals(event.id)) {
                    if (!event.replay) return;
                    previous = sound;
                    break;
                }
            }
        }
        if (previous == null && playing.size() >= MAX_ACTIVE) return;
        Voice next = prepare.apply(event);
        if (next == null) return;
        if (previous != null) {
            previous.voice.cancel();
            playing.remove(previous);
        }
        started++;
        next.start();
        playing.add(new Playing(event.getController(), event.id, next));
    }

    @Override
    public void stopSound(AnimationController<?> owner, String id) {
        if (id.equals("0")) return;
        for (int i = 0; i < playing.size(); i++) {
            Playing sound = playing.get(i);
            if (sound.owner == owner && sound.id.equals(id)) {
                playing.remove(i).voice.cancel();
                return;
            }
        }
    }

    @Override
    public void releaseSounds(AnimationController<?> owner, boolean naturalEnd) {
        for (int i = playing.size() - 1; i >= 0; i--) {
            Playing sound = playing.get(i);
            if (sound.owner != owner) continue;
            // 部分语音长于动作。自然结束后允许匿名语音继续播放，换包时仍须停止。
            if (naturalEnd && sound.id.equals("0")) playing.set(i, new Playing(null, sound.id, sound.voice));
            else playing.remove(i).voice.cancel();
        }
    }

    void discard() {
        playing.forEach(sound -> sound.voice.cancel());
        playing.clear();
    }
}
