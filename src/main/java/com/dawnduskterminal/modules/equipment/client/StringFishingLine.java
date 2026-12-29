package com.dawnduskterminal.modules.equipment.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;

/** 仅替换钓线的顶点颜色，弧度及端点位置仍由原版渲染器计算。 */
public final class StringFishingLine extends VertexConsumerWrapper {
    public StringFishingLine(VertexConsumer parent) {
        super(parent);
    }

    @Override
    public VertexConsumer setColor(int red, int green, int blue, int alpha) {
        return super.setColor(0xBD, 0x31, 0xED, alpha);
    }
}
