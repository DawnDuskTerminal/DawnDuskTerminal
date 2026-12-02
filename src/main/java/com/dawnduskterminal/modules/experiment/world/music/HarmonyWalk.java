package com.dawnduskterminal.modules.experiment.world.music;

import net.minecraft.util.RandomSource;

import java.util.Arrays;

/**
 * 小节级的和弦游走：一次给一个乐句排好每小节的和弦根音。
 * 和弦音落在强拍，使单声部旋律能够暗示和声。
 */
public final class HarmonyWalk {
    /** 收束方式。 */
    public enum Cadence {
        /** 正格：属和弦后回主音。 */
        AUTHENTIC,
        /** 变格：下属和弦后回主音。 */
        PLAGAL,
        /** 欺骗：属和弦后转到六级。 */
        DECEPTIVE
    }

    private static final int[] STEP_WEIGHTS = {1, 1, 2, 2, 3, 3, 4, -1, -1, -2, -2, -3, 5, 6};

    private HarmonyWalk() {}

    /** 为一个乐句排定和弦根音，最后一小节按收束方式落定。 */
    public static int[] drawPhrase(StyleProfile style, RandomSource random, int bars, Cadence cadence, Motif motif) {
        boolean question = style == StyleTable.FRIGID && FrigidPhrasing.of(motif) == FrigidPhrasing.RESPONSE;
        int[] roots = new int[bars];
        int current = style.tonic();
        for (int bar = 0; bar < bars; bar++) {
            if (bar == 0) {
                current = style.fold(style.tonic());
            } else if (bar == bars - 1) {
                current = switch (cadence) {
                    case AUTHENTIC, DECEPTIVE -> style.fold(style.tonic() + 4);
                    case PLAGAL -> style.fold(style.tonic() + 3);
                };
            } else if (question && bar == bars / 2 - 1) {
                current = style.fold(style.tonic() + 4);
            } else if (question && bar == bars / 2) {
                current = style.fold(style.tonic() + (random.nextBoolean() ? 3 : 5));
            } else {
                int step = STEP_WEIGHTS[random.nextInt(STEP_WEIGHTS.length)];
                current = style.fold(current + step);
            }
            roots[bar] = current;
        }
        return roots;
    }

    /** 枚举可用音区内各个八度的和弦音，按音高从低到高排列。 */
    public static int[] tones(StyleProfile style, int root) {
        int[] tones = new int[style.highIndex() - style.lowIndex() + 1];
        int size = 0;
        for (int index = style.lowIndex(); index <= style.highIndex(); index++) {
            for (int offset : style.chordOffsets()) {
                if ((index - root - offset) % style.degreesPerOctave() == 0) {
                    tones[size++] = index;
                    break;
                }
            }
        }
        return Arrays.copyOf(tones, size);
    }
}
