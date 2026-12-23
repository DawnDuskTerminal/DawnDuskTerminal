/*
 * Copyright (c) 2020.
 * Author: Bernie G. (Gecko)
 */

package com.dawnduskterminal.geckolib3.core.keyframe.event;


public class EventKeyFrame<T> {
    private final T eventData;
    private final double startTick;
    private final boolean samplesMotion;

    public EventKeyFrame(double startTick, T eventData) {
        this(startTick, eventData, true);
    }

    public EventKeyFrame(double startTick, T eventData, boolean samplesMotion) {
        this.startTick = startTick;
        this.eventData = eventData;
        this.samplesMotion = samplesMotion;
    }

    public boolean samplesMotion() {
        return samplesMotion;
    }

    public T getEventData() {
        return eventData;
    }

    public double getStartTick() {
        return startTick;
    }
}