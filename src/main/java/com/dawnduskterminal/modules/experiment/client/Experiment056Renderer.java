package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.block.Experiment056Block;
import com.dawnduskterminal.modules.experiment.block.entity.Experiment056BlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

public final class Experiment056Renderer implements BlockEntityRenderer<Experiment056BlockEntity> {
    private static final ModelResourceLocation MOTOR =
            ModelResourceLocation.standalone(DawnDuskTerminal.id("block/experiment_056_motor"));
    private static final float MOTOR_Y = 6.0F / 16.0F;

    private final BlockRenderDispatcher blocks;

    public Experiment056Renderer(BlockEntityRendererProvider.Context context) {
        this.blocks = context.getBlockRenderDispatcher();
    }

    public static void registerModel(ModelEvent.RegisterAdditional event) {
        event.register(MOTOR);
    }

    @Override
    public void render(
            Experiment056BlockEntity entity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay) {
        BlockState state = entity.getBlockState();
        poseStack.pushPose();
        poseStack.translate(0.5F, MOTOR_Y, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(
                180.0F - state.getValue(Experiment056Block.FACING).toYRot()));
        poseStack.mulPose(Axis.ZP.rotationDegrees(90.0F * entity.motorQuarterTurn()));
        poseStack.translate(-0.5F, -MOTOR_Y, -0.5F);
        blocks.getModelRenderer()
                .renderModel(
                        poseStack.last(),
                        bufferSource.getBuffer(Sheets.cutoutBlockSheet()),
                        state,
                        Minecraft.getInstance().getModelManager().getModel(MOTOR),
                        1.0F,
                        1.0F,
                        1.0F,
                        packedLight,
                        packedOverlay,
                        ModelData.EMPTY,
                        null);
        poseStack.popPose();
    }
}
