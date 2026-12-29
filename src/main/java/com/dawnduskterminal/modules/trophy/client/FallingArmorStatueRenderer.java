package com.dawnduskterminal.modules.trophy.client;

import com.dawnduskterminal.modules.trophy.entity.FallingArmorStatueEntity;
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

/** 下落时以底面中心为原点，沿用静止雕像的朝向、方块模型和装备。 */
public final class FallingArmorStatueRenderer extends EntityRenderer<FallingArmorStatueEntity> {
    private final BlockRenderDispatcher blocks;
    private final ArmorStatueEquipment equipment;

    public FallingArmorStatueRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.45F;
        blocks = context.getBlockRenderDispatcher();
        equipment = new ArmorStatueEquipment(
                context.getModelSet(), context.getItemInHandRenderer(), context.getModelManager());
    }

    @Override
    public void render(
            FallingArmorStatueEntity entity,
            float yaw,
            float partialTick,
            PoseStack poses,
            MultiBufferSource buffers,
            int light) {
        super.render(entity, yaw, partialTick, poses, buffers, light);
        BlockState state = entity.blockState();
        if (state.isAir()) return;
        poses.pushPose();
        poses.translate(-0.5, 0, -0.5);
        blocks.renderSingleBlock(state, poses, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        poses.popPose();
        equipment.render(
                entity.level(),
                entity.getPosition(partialTick),
                state,
                entity::getItem,
                partialTick,
                poses,
                buffers,
                light);
    }

    @Override
    public ResourceLocation getTextureLocation(FallingArmorStatueEntity entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
