package com.dawnduskterminal.modules.creature.surface.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.surface.SandmanEntity;
import com.dawnduskterminal.modules.creature.surface.content.Sandman;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;

/** 沙人的皮肤直接取自路之沙，资源包替换地表时，实体与粒子也随之更新。 */
public final class SandmanRenderer extends MobRenderer<SandmanEntity, SandmanRenderer.SandModel> {
    private static final ResourceLocation TEXTURE = DawnDuskTerminal.id("textures/block/road_sand.png");

    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Sandman.ENTITY.get(), SandmanRenderer::new);
    }

    private SandmanRenderer(EntityRendererProvider.Context context) {
        super(context, new SandModel(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
    }

    @Override
    protected void setupRotations(
            SandmanEntity entity, PoseStack stack, float age, float yaw, float partialTick, float scale) {
        model.frame = Math.floorMod(entity.level().getGameTime(), 16);
        // 玩家模型高 32 像素，按原版玩家的缩放比例计算平移距离。
        stack.translate(0, (entity.exposedFraction(partialTick) - 1) * 2.0F * 0.9375F, 0);
        stack.scale(0.9375F, 0.9375F, 0.9375F);
        super.setupRotations(entity, stack, age, yaw, partialTick, scale);
    }

    @Override
    protected float getFlipDegrees(SandmanEntity entity) {
        return 0;
    }

    @Override
    protected float getShadowRadius(SandmanEntity entity) {
        return super.getShadowRadius(entity) * entity.exposedFraction(0);
    }

    @Override
    public ResourceLocation getTextureLocation(SandmanEntity entity) {
        return TEXTURE;
    }

    static final class SandModel extends PlayerModel<SandmanEntity> {
        private int frame;

        private SandModel(ModelPart root) {
            super(root, false);
            hat.visible = jacket.visible = leftSleeve.visible = rightSleeve.visible = false;
            leftPants.visible = rightPants.visible = false;
        }

        @Override
        public void renderToBuffer(PoseStack stack, VertexConsumer buffer, int light, int overlay, int color) {
            // 玩家皮肤为 64×64，路之沙为 16×16。每帧向上采样一行，沙纹便向下移动一像素。
            var scrolling = new VertexConsumerWrapper(buffer) {
                @Override
                public VertexConsumer setUv(float u, float v) {
                    return super.setUv(u * 4, v * 4 - frame / 16.0F);
                }
            };
            super.renderToBuffer(stack, scrolling, light, overlay, color);
        }
    }
}
