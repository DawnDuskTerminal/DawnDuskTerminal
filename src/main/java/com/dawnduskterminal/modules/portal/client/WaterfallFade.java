package com.dawnduskterminal.modules.portal.client;

final class WaterfallFade {
    private WaterfallFade() {}

    /** 所有区段共用从锚点到世界底界之间的有效长度。 */
    static int visibleLength(int length, int anchorY, int minY) {
        return Math.min(length, anchorY - minY + 1);
    }

    static float opacity(int length, int depth, float localY) {
        // 原版流体渲染器将底面上移 0.001 格，末端顶点仍应完全透明。
        int below = length - depth - 1;
        if (below == 0 && localY <= 0.00101F) {
            return 0;
        }
        float t = Math.clamp((below + localY) / length, 0F, 1F);
        return t * t;
    }
}
