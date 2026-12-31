package com.dawnduskterminal.client;

/** 只在音乐管理器选曲时推进，单人游戏暂停期间保持当前音量。 */
final class FirstSunTransition {
    private static final int FADE_TICKS = 6 * 20;
    // 负值表示没有请求；归零后仍须等待旧曲目被移除，才能开始播放新曲目。
    private int remaining = -1;

    enum Step {
        NORMAL,
        FADE,
        STOP,
        PLAY
    }

    void request() {
        if (remaining < 0) remaining = FADE_TICKS;
    }

    void clear() {
        remaining = -1;
    }

    boolean fading() {
        return remaining >= 0 && remaining < FADE_TICKS;
    }

    Step tick(boolean hasTrack, boolean active) {
        if (remaining < 0) return Step.NORMAL;
        if (!hasTrack) {
            clear();
            return Step.PLAY;
        }
        if (active && remaining > 0) {
            remaining--;
            if (remaining > 0) return Step.FADE;
        }
        remaining = 0;
        return Step.STOP;
    }

    float gain() {
        return (float) remaining / FADE_TICKS;
    }
}
