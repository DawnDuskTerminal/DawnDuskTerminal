package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.EmissiveRenderTypes;
import com.dawnduskterminal.client.animation.AnimatedStripTexture;
import com.dawnduskterminal.client.animation.YsmPacks;
import com.dawnduskterminal.geckolib3.geo.IGeoRenderer;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.render.built.GeoModel;
import com.dawnduskterminal.modules.creature.content.VirtualImageCorpse;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.VirtualImageEntity;
import com.dawnduskterminal.modules.ysm.VirtualImageYsm;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Quaternionf;

import java.util.IdentityHashMap;
import java.util.Map;

/** 虚像遗体沿用本体的流体贴图与自发光渲染层。 */
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID, value = Dist.CLIENT)
public final class FluidCorpseRenderer extends EntityRenderer<RagdollCorpseEntity>
        implements IGeoRenderer<RagdollCorpseEntity> {
    private final Map<GeoModel, AnimatedGeoModel> models = new IdentityHashMap<>();

    private FluidCorpseRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(VirtualImageCorpse.TYPE.get(), FluidCorpseRenderer::new);
    }

    @SubscribeEvent
    public static void replaceOriginal(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof VirtualImageEntity source
                && source.isDeadOrDying()
                && DeathRagdoll.hasServerCorpse(source)) event.setCanceled(true);
    }

    static boolean hasGeometry() {
        return YsmPacks.geometry(VirtualImageYsm.MAIN.geometry()) != null;
    }

    @Override
    public void render(
            RagdollCorpseEntity entity,
            float yaw,
            float partialTick,
            PoseStack stack,
            MultiBufferSource buffers,
            int light) {
        var pose = entity.interpolatedPose(partialTick);
        if (pose == null) return;
        var skeleton = pose.skeleton();
        var geometry = YsmPacks.geometry(VirtualImageYsm.MAIN.geometry());
        if (geometry == null) return;
        var model = models.computeIfAbsent(geometry, AnimatedGeoModel::new);
        var texture = AnimatedStripTexture.frameOf(getTextureLocation(entity));
        var buffer = buffers.getBuffer(EmissiveRenderTypes.of(texture));
        float scale = pose.appearance() == 0 ? 1 : Float.intBitsToFloat(pose.appearance());
        var offset = pose.root().subtract(entity.getPosition(partialTick));
        stack.pushPose();
        stack.translate(offset.x, offset.y, offset.z);
        for (int i = 0; i < skeleton.size(); i++) {
            var bone = skeleton.bone(i);
            var part = pose.parts().get(i);
            stack.pushPose();
            stack.translate(part.x(), part.y(), part.z());
            stack.mulPose(new Quaternionf(part.rotation()));
            stack.translate(-bone.x(), -bone.y(), -bone.z());
            float factor = scale * VirtualImageYsm.MAIN.scale();
            stack.scale(factor, factor, factor);
            draw(model, bone.bone(), stack, buffer, light, 1);
            draw(model, "armor_" + bone.bone(), stack, buffer, light, 0.2f);
            stack.popPose();
        }
        stack.popPose();
    }

    private void draw(
            AnimatedGeoModel model, String name, PoseStack stack, VertexConsumer buffer, int light, float alpha) {
        var bone = model.bones().get(name);
        if (bone != null) renderCubesOfBone(bone, stack, buffer, light, OverlayTexture.NO_OVERLAY, 1, 1, 1, alpha);
    }

    @Override
    public ResourceLocation getTextureLocation(RagdollCorpseEntity entity) {
        return VirtualImageYsm.MAIN.texture();
    }

    @Override
    public MultiBufferSource getCurrentRTB() {
        return null;
    }
}
