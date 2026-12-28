package com.dawnduskterminal.client;

import com.dawnduskterminal.client.FirstSunTransition.Step;
import com.dawnduskterminal.world.ChronoMusicRegionTest;

import java.io.IOException;

public final class ChronoMusicTest {
    private ChronoMusicTest() {}

    public static void main(String[] args) throws IOException {
        ChronoMusicResourcesTest.check();
        ChronoMusicRegionTest.check();
        FirstSunTransition transition = new FirstSunTransition();
        expect(transition.tick(true, true), Step.NORMAL);
        transition.request();
        for (int tick = 1; tick < 120; tick++) {
            expect(transition.tick(true, true), Step.FADE);
            if (transition.gain() != (120 - tick) / 120.0F) {
                throw new AssertionError("第 " + tick + " 刻的渐出音量有误。");
            }
            if (tick == 60) transition.request();
        }
        expect(transition.tick(true, true), Step.STOP);
        expect(transition.tick(false, false), Step.PLAY);
        expect(transition.tick(true, true), Step.NORMAL);
        expect(transition.tick(false, false), Step.NORMAL);

        transition.request();
        expect(transition.tick(false, false), Step.PLAY);
        transition.request();
        expect(transition.tick(true, true), Step.FADE);
        expect(transition.tick(true, false), Step.STOP);
        expect(transition.tick(false, false), Step.PLAY);
        transition.request();
        expect(transition.tick(true, true), Step.FADE);
        transition.clear();
        expect(transition.tick(false, false), Step.NORMAL);
        System.out.println("晨昏线的音乐资源、环境选曲和首次极昼渐出检查均已通过。");
    }

    private static void expect(Step actual, Step expected) {
        if (actual != expected) throw new AssertionError("预期步骤为 " + expected + "，实际为 " + actual + "。");
    }
}
