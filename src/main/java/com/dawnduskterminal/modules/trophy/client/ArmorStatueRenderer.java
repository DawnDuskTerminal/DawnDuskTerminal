package com.dawnduskterminal.modules.trophy.client;

import com.dawnduskterminal.modules.trophy.block.entity.ArmorStatueBlockEntity;
import com.dawnduskterminal.modules.trophy.content.ArmorStatue;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** 单格方块的装备随模型向上延伸，渲染范围包含头盔与两侧的手持物。 */
public final class ArmorStatueRenderer implements BlockEntityRenderer<ArmorStatueBlockEntity> {
    private final ArmorStatueEquipment equipment;

    /** 服务端统一发送石屑。原版破坏事件仍播放音效，挖掘过程中的敲击粒子也照常保留。 */
    public static void registerExtensions(RegisterClientExtensionsEvent event) {
        event.registerBlock(
                new IClientBlockExtensions() {
                    @Override
                    public boolean addDestroyEffects(
                            BlockState state, Level level, BlockPos pos, ParticleEngine engine) {
                        return true;
                    }
                },
                ArmorStatue.CANOPY_STONE.get(),
                ArmorStatue.CHARNOCKITE.get());
    }

    public ArmorStatueRenderer(BlockEntityRendererProvider.Context context) {
        equipment = new ArmorStatueEquipment(
                context.getModelSet(),
                context.getEntityRenderer().getItemInHandRenderer(),
                context.getBlockRenderDispatcher().getBlockModelShaper().getModelManager());
    }

    @Override
    public AABB getRenderBoundingBox(ArmorStatueBlockEntity statue) {
        return new AABB(statue.getBlockPos()).expandTowards(0, 1, 0).inflate(0.75, 0.5, 0.75);
    }

    @Override
    public void render(
            ArmorStatueBlockEntity statue,
            float partialTick,
            PoseStack poses,
            MultiBufferSource buffers,
            int light,
            int overlay) {
        var level = statue.getLevel();
        if (level == null) return;
        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        equipment.render(
                level,
                Vec3.atBottomCenterOf(statue.getBlockPos()),
                statue.getBlockState(),
                statue::getItem,
                partialTick,
                poses,
                buffers,
                light);
        poses.popPose();
    }
}
