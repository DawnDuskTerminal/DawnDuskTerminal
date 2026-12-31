package com.dawnduskterminal.modules.experiment.e115.client;

import com.dawnduskterminal.modules.experiment.e115.Experiment115Shot;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.model.data.ModelData;
import twilightforest.block.Experiment115Block;
import twilightforest.init.TFBlocks;

public final class Experiment115ShotRenderer extends EntityRenderer<Experiment115Shot> {
    private final BlockRenderDispatcher blocks;

    public Experiment115ShotRenderer(EntityRendererProvider.Context context) {
        super(context);
        blocks = context.getBlockRenderDispatcher();
    }

    @Override
    public ResourceLocation getTextureLocation(Experiment115Shot shot) {
        return InventoryMenu.BLOCK_ATLAS;
    }

    @Override
    public void render(
            Experiment115Shot shot, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(-0.5, -0.25, -0.5);
        blocks.renderSingleBlock(
                TFBlocks.EXPERIMENT_115
                        .get()
                        .defaultBlockState()
                        .setValue(Experiment115Block.BITES_TAKEN, 0)
                        .setValue(Experiment115Block.REGENERATE, shot.regenerating()),
                pose,
                buffers,
                light,
                OverlayTexture.NO_OVERLAY,
                ModelData.EMPTY,
                null);
        pose.popPose();
    }
}
