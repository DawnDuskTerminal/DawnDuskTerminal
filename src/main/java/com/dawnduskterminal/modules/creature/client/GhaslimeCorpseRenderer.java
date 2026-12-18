package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.content.GhaslimeCorpse;
import com.dawnduskterminal.modules.creature.content.GhaslimeHatchlingCorpse;
import com.dawnduskterminal.modules.creature.entity.GhaslimeEntity;
import com.dawnduskterminal.modules.creature.entity.GhaslimeHatchling;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Quaternionf;

@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID, value = Dist.CLIENT)
public final class GhaslimeCorpseRenderer extends EntityRenderer<RagdollCorpseEntity> {
    private final GhaslimeRenderer.Head head = new GhaslimeRenderer.Head();

    private GhaslimeCorpseRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(GhaslimeCorpse.TYPE.get(), GhaslimeCorpseRenderer::new);
        event.registerEntityRenderer(GhaslimeHatchlingCorpse.TYPE.get(), GhaslimeCorpseRenderer::new);
    }

    @SubscribeEvent
    public static void replaceOriginal(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof Mob mob
                && (mob instanceof GhaslimeEntity || mob instanceof GhaslimeHatchling)
                && mob.isDeadOrDying()
                && DeathRagdoll.hasServerCorpse(mob)) {
            event.setCanceled(true);
        }
    }

    @Override
    public void render(
            RagdollCorpseEntity entity,
            float yaw,
            float partialTick,
            PoseStack stack,
            MultiBufferSource buffers,
            int light) {
        Frame pose = entity.interpolatedPose(partialTick);
        if (pose == null) return;
        var part = pose.parts().getFirst();
        var offset = pose.root().subtract(entity.getPosition(partialTick));
        float width = (float) ((RagdollSkeleton.Box) pose.skeleton().bone(0).shape()).width();
        stack.pushPose();
        stack.translate(offset.x + part.x(), offset.y + part.y(), offset.z + part.z());
        stack.mulPose(new Quaternionf(part.rotation()));
        // 原版模型的 Y 轴向下，头部中心位于模型原点下方 16 像素处。
        stack.scale(-width, -width, width);
        stack.translate(0, -1, 0);
        var buffer = buffers.getBuffer(head.renderType(getTextureLocation(entity)));
        head.renderToBuffer(stack, buffer, light, OverlayTexture.NO_OVERLAY);
        stack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(RagdollCorpseEntity entity) {
        if (entity.getType() == GhaslimeHatchlingCorpse.TYPE.get()) return GhaslimeRenderer.SMALL;
        Frame pose = entity.currentPose();
        return GhaslimeRenderer.textureForSize(pose == null ? 2 : pose.appearance());
    }
}
