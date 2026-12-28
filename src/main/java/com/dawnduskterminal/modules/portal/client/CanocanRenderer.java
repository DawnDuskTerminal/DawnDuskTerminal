package com.dawnduskterminal.modules.portal.client;

import com.dawnduskterminal.modules.portal.block.entity.CanocanBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

public final class CanocanRenderer implements BlockEntityRenderer<CanocanBlockEntity> {
    // 框线属于玻璃表面贴图。每面仅内缩 1/64 像素，避免流体与玻璃共面。
    private static final float INSET = 1 / 1024f;
    private static final float WIDTH = 1 - 2 * INSET;

    public CanocanRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(
            CanocanBlockEntity can,
            float partialTick,
            PoseStack poses,
            MultiBufferSource buffers,
            int packedLight,
            int overlay) {
        var tank = can.tank();
        var fluid = tank.getFluidInTank(0);
        if (fluid.isEmpty()) return;
        var type = fluid.getFluidType();
        var client = IClientFluidTypeExtensions.of(type);
        var texture = client.getStillTexture(fluid);
        if (texture == null) texture = client.getFlowingTexture(fluid);
        if (texture == null) return;
        var sprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(texture);
        var out = sprite.wrap(buffers.getBuffer(Sheets.translucentCullBlockSheet()));
        float height = WIDTH * fluid.getAmount() / tank.getTankCapacity(0);
        float offset = (WIDTH - height) / 2;
        poses.pushPose();
        poses.translate(0.5, 0.5 + (type.isLighterThanAir() ? offset : -offset), 0.5);
        CanocanContents.draw(
                poses.last(),
                out,
                WIDTH,
                height,
                client.getTintColor(fluid),
                CanocanContents.light(packedLight, type.getLightLevel(fluid)),
                overlay);
        poses.popPose();
    }
}
