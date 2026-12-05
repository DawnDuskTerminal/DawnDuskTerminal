package com.dawnduskterminal.modules.experiment.world.music;

import java.util.Arrays;

/**
 * 一小节的节奏单元与音级轮廓。
 * {@code sixteenths} 为十六分数，负值表示休止；{@code steps} 为相对音区中心的音级偏移，与前者长度一致。
 * 各种变形算子都保持总长度不变，因此任何变形都能直接铺进一小节。
 */
public record Motif(int[] sixteenths, int[] steps) {
    public Motif {
        if (sixteenths.length == 0 || sixteenths.length != steps.length) {
            throw new IllegalArgumentException("动机的音数与节奏数必须一致");
        }
    }

    public int length() {
        return sixteenths.length;
    }

    /** 铺满一小节所需的十六分数，等于目标小节长度。 */
    public int slots() {
        int sum = 0;
        for (int eighth : sixteenths) {
            sum += Math.abs(eighth);
        }
        return sum;
    }

    /** 模进：整体上移或下移若干音级。 */
    public Motif transpose(int degrees) {
        int[] shifted = new int[steps.length];
        for (int i = 0; i < steps.length; i++) {
            shifted[i] = steps[i] + degrees;
        }
        return new Motif(Arrays.copyOf(sixteenths, sixteenths.length), shifted);
    }

    /** 倒影：音级轮廓上下翻转。 */
    public Motif invert() {
        int[] flipped = new int[steps.length];
        for (int i = 0; i < steps.length; i++) {
            flipped[i] = -steps[i];
        }
        return new Motif(Arrays.copyOf(sixteenths, sixteenths.length), flipped);
    }

    /** 换头：把第一个音挪到队尾，节奏与轮廓一起转，首音不得是休止。 */
    public Motif rotate() {
        if (length() < 2 || sixteenths[0] < 0) {
            return this;
        }
        int[] rhythm = new int[length()];
        int[] contour = new int[length()];
        for (int i = 0; i < length(); i++) {
            rhythm[i] = sixteenths[(i + 1) % length()];
            contour[i] = steps[(i + 1) % length()];
        }
        // 转动后若首音成了休止，宁可不转。
        if (rhythm[0] < 0) {
            return this;
        }
        return new Motif(rhythm, contour);
    }

    /** 加花：把一个长音拆成一个短倚音加本音，总长度不变。 */
    public Motif ornament(int index, int graceSixteenths, int neighborStep) {
        if (index < 0 || index >= length()) {
            return this;
        }
        int duration = Math.abs(sixteenths[index]);
        if (sixteenths[index] < 0 || duration <= graceSixteenths) {
            return this;
        }
        int[] rhythm = new int[length() + 1];
        int[] contour = new int[length() + 1];
        for (int i = 0, out = 0; i < length(); i++) {
            if (i != index) {
                rhythm[out] = sixteenths[i];
                contour[out] = steps[i];
                out++;
                continue;
            }
            rhythm[out] = graceSixteenths;
            contour[out] = steps[i] + neighborStep;
            out++;
            rhythm[out] = duration - graceSixteenths;
            contour[out] = steps[i];
            out++;
        }
        return new Motif(rhythm, contour);
    }
}
