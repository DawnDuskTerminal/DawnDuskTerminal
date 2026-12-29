package com.dawnduskterminal.modules.equipment.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.content.PhantomShield;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.Material;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import twilightforest.client.model.TFModelLayers;
import twilightforest.client.model.entity.KnightmetalShieldModel;

/** 幻影盾直接使用暮色森林的骑士盾牌模型，仅替换贴图。 */
public final class PhantomShieldRenderer extends BlockEntityWithoutLevelRenderer {
    private static final Material MATERIAL =
            new Material(Sheets.SHIELD_SHEET, DawnDuskTerminal.id("item/" + PhantomShield.ID));
    private final KnightmetalShieldModel shield;

    public PhantomShieldRenderer() {
        super(
                Minecraft.getInstance().getBlockEntityRenderDispatcher(),
                Minecraft.getInstance().getEntityModels());
        shield = new KnightmetalShieldModel(
                Minecraft.getInstance().getEntityModels().bakeLayer(TFModelLayers.KNIGHTMETAL_SHIELD));
    }

    @Override
    public void renderByItem(
            ItemStack stack,
            ItemDisplayContext context,
            PoseStack pose,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        pose.pushPose();
        try {
            pose.scale(1.0F, -1.0F, -1.0F);
            // 盾面和附魔层均须使用盾牌图集中同一精灵的坐标范围。
            var consumer = MATERIAL.buffer(buffers, shield::renderType, stack.hasFoil());
            shield.renderToBuffer(pose, consumer, light, overlay);
        } finally {
            pose.popPose();
        }
    }
}
