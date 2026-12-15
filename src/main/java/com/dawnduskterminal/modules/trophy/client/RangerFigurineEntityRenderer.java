package com.dawnduskterminal.modules.trophy.client;

import com.dawnduskterminal.modules.trophy.entity.RangerFigurineEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * 飞行中的游侠雕像：按一格方块画
 *
 * <p>实体坐标放在方块底面中心，方块模型占 {@code [0,1]}，所以先把渲染原点挪到 {@code (-0.5, 0, -0.5)}。
 * 朝向直接用出发时那个方块状态：rotation 的旋转烘在方块模型里，渲染时不必另外转。
 */
public final class RangerFigurineEntityRenderer extends EntityRenderer<RangerFigurineEntity> {
    private final BlockRenderDispatcher blockRenderer;

    public RangerFigurineEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockRenderer = context.getBlockRenderDispatcher();
        this.shadowRadius = 0.5F;
        this.shadowStrength = 0.5F;
    }

    @Override
    public void render(
            RangerFigurineEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        BlockState state = entity.blockState();
        poseStack.pushPose();
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        this.blockRenderer.renderSingleBlock(
                state, poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(RangerFigurineEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
