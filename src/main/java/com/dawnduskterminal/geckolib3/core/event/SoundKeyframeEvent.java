/*
 * Copyright (c) 2020.
 * Author: Bernie G. (Gecko)
 */

package com.dawnduskterminal.geckolib3.core.event;

import com.dawnduskterminal.geckolib3.core.controller.AnimationController;

public class SoundKeyframeEvent<T> extends KeyframeEvent<T> {
    public final String sound;
    public final String id;
    public final boolean replay;
    public final float volume;
    public final float pitch;

    public SoundKeyframeEvent(T entity, double animationTick, String sound, AnimationController<?> controller,
                              String id, boolean replay, float volume, float pitch) {
        super(entity, animationTick, controller);
        this.sound = sound;
        this.id = id;
        this.replay = replay;
        this.volume = volume;
        this.pitch = pitch;
    }
}
