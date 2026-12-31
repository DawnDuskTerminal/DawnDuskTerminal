package com.dawnduskterminal.modules.experiment.e028.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.e028.Experiment028BlockEntity;
import com.dawnduskterminal.modules.experiment.e028.content.Experiment028;
import com.dawnduskterminal.modules.fluid.client.CanocanContents;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;

public final class Experiment028Renderer implements BlockEntityRenderer<Experiment028BlockEntity> {
    private static final RenderType CORE =
            RenderType.entityCutout(DawnDuskTerminal.id("textures/block/experiment_028_core.png"));
    private static final float SIZE = 5 / 16f;

    public Experiment028Renderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(
            Experiment028BlockEntity can,
            float partialTick,
            PoseStack poses,
            MultiBufferSource buffers,
            int packedLight,
            int overlay) {
        if (can.getLevel() == null) return;
        float phase = (can.getLevel().getGameTime() % 160 + partialTick) * Mth.TWO_PI / 160;
        poses.pushPose();
        poses.translate(0.5, 0.5 + Mth.sin(phase * 2) / 16, 0.5);
        poses.mulPose(Axis.YP.rotation(phase));
        poses.mulPose(Axis.XP.rotationDegrees(12));
        CanocanContents.draw(
                poses.last(),
                buffers.getBuffer(CORE),
                SIZE,
                SIZE,
                0xFFFFFFFF,
                CanocanContents.light(packedLight, Experiment028.LIGHT),
                overlay);
        poses.popPose();
    }
}
