package com.dawnduskterminal.modules.portal.client;

public final class WaterfallFadeTest {
    public static void main(String[] args) {
        int floor = -64;
        for (int length = 1; length <= 48; length++) {
            int anchorY = floor + length - 1;
            int visible = WaterfallFade.visibleLength(48, anchorY, floor);
            if (visible != length || WaterfallFade.visibleLength(length, anchorY + 16, floor) != length) {
                throw new AssertionError("Incorrect waterfall length at Y=" + anchorY);
            }
            if (WaterfallFade.opacity(visible, 0, 1) != 1
                    || WaterfallFade.opacity(visible, length - 1, 0) != 0
                    || WaterfallFade.opacity(visible, length - 1, 0.001F) != 0) {
                throw new AssertionError("Incorrect waterfall endpoint at Y=" + anchorY);
            }
            for (int depth = 1; depth < length; depth++) {
                float top = WaterfallFade.opacity(visible, depth, 1);
                float previousBottom = WaterfallFade.opacity(visible, depth - 1, 0);
                double expected = Math.pow(1.0 - (double) depth / length, 2);
                if (top != previousBottom || Math.abs(top - expected) > 1e-6) {
                    throw new AssertionError("Incorrect waterfall gradient at Y=" + (anchorY - depth));
                }
            }
        }
    }
}
