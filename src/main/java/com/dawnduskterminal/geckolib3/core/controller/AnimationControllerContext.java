package com.dawnduskterminal.geckolib3.core.controller;

import com.dawnduskterminal.client.animation.FrameMotion;

public class AnimationControllerContext {
    private double animTime;
    private FrameMotion.Input eventMotion;

    public FrameMotion.Input eventMotion() {
        return eventMotion;
    }

    public void setEventMotion(FrameMotion.Input eventMotion) {
        this.eventMotion = eventMotion;
    }

    public void setAnimTime(double animTime) {
        this.animTime = animTime;
    }

    public double animTime() {
        return animTime;
    }
}
