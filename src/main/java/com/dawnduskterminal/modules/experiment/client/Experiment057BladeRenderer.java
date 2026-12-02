package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.client.animation.YsmAnimatable;
import com.dawnduskterminal.client.animation.YsmAssets;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.core.molang.context.AnimationContext;
import com.dawnduskterminal.geckolib3.core.util.Color;
import com.dawnduskterminal.geckolib3.geo.IGeoRenderer;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.model.provider.data.EntityModelData;
import com.dawnduskterminal.geckolib3.util.EModelRenderCycle;
import com.dawnduskterminal.geckolib3.util.IRenderCycle;
import com.dawnduskterminal.modules.experiment.content.Experiment057;
import com.dawnduskterminal.modules.experiment.entity.Experiment057BladeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 试验物品 057 那片飞刃的客户端接线
 *
 * <p>三条资源原样放在 jar 里：{@code geo/e_57_blade.geo.json}（几何，两根骨骼 {@code spin1} 与
 * {@code spin2}）、{@code animations/e_57_blade.animation.json}（片段 {@code parallel0}，0.48 秒一圈，
 * 两根骨骼反向转）、{@code textures/entity/e_57_blade.png}。
 *
 * <p>飞刃是投掷物而不是生物，所以不复用 {@code YsmEntityRenderer}（那个基类建立在
 * {@code LivingEntityRenderer} 之上）：这里直接实现 {@link IGeoRenderer}，自己驱动一帧动画再画模型。
 * 动画实例按实体存，{@code parallel0} 由 {@link YsmAnimatable} 的并行层控制器自动接上。
 *
 * <p><b>自发光</b>：渲染时把光照打包值换成 {@link LightTexture#FULL_BRIGHT}，贴图不再被天光与方块光压暗。
 * 渲染类型仍是 {@code entityCutoutNoCull}，透明像素照旧裁掉，不会出现半透明层挡住别的实体。
 */
public final class Experiment057BladeRenderer {
    /** 三份资源共用的名字：几何、动画与贴图都叫 {@code e_57_blade}，与物品的注册名不同 */
    private static final String ID = "e_57_blade";

    private static final ResourceLocation MODEL = YsmAssets.geometry(ID);
    private static final ResourceLocation TEXTURE = YsmAssets.texture(ID);
    private static final ResourceLocation ANIMATIONS = YsmAssets.animation(ID);

    private Experiment057BladeRenderer() {}

    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Experiment057.BLADE.get(), BladeRenderer::new);
    }

    private static final class BladeRenderer extends EntityRenderer<Experiment057BladeEntity>
            implements IGeoRenderer<Experiment057BladeEntity> {
        @Nullable
        private MultiBufferSource renderBuffer;

        private IRenderCycle renderCycle = EModelRenderCycle.INITIAL;

        private BladeRenderer(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.15F;
        }

        @Override
        public void render(
                Experiment057BladeEntity entity,
                float entityYaw,
                float partialTick,
                PoseStack poseStack,
                MultiBufferSource bufferSource,
                int packedLight) {
            Animatable animatable = YsmAnimatable.cached(entity, this, Animatable::new, animation -> true);
            EntityModelData data = new EntityModelData();
            AnimationEvent<Animatable> event =
                    new AnimationEvent<>(animatable, 0.0F, 0.0F, partialTick, false, List.of(data));
            AnimationContext<?> context = new AnimationContext<>(entity, animatable, event, data);
            animatable.setCustomAnimations(context, event);
            AnimatedGeoModel model = animatable.getCurrentModel();
            if (model == null) {
                return;
            }

            // 与投掷物一致：先转向飞行方向，再按俯仰抬头
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, entity.yRotO, entity.getYRot()) - 90.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, entity.xRotO, entity.getXRot())));
            this.setCurrentModelRenderCycle(EModelRenderCycle.INITIAL);
            this.render(
                    model,
                    entity,
                    partialTick,
                    this.getRenderType(entity, partialTick, poseStack, bufferSource, null, packedLight, TEXTURE),
                    poseStack,
                    bufferSource,
                    null,
                    LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY,
                    1.0F,
                    1.0F,
                    1.0F,
                    1.0F);
            poseStack.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(Experiment057BladeEntity entity) {
            return TEXTURE;
        }

        @Override
        public MultiBufferSource getCurrentRTB() {
            return this.renderBuffer;
        }

        @Override
        public void setCurrentRTB(MultiBufferSource bufferSource) {
            this.renderBuffer = bufferSource;
        }

        @Override
        public IRenderCycle getCurrentModelRenderCycle() {
            return this.renderCycle;
        }

        @Override
        public void setCurrentModelRenderCycle(IRenderCycle cycle) {
            this.renderCycle = cycle;
        }

        @Override
        public Color getRenderColor(
                Experiment057BladeEntity animatable,
                float partialTick,
                PoseStack poseStack,
                @Nullable MultiBufferSource bufferSource,
                @Nullable com.mojang.blaze3d.vertex.VertexConsumer buffer,
                int packedLight) {
            return Color.WHITE;
        }
    }

    private static final class Animatable extends YsmAnimatable<Experiment057BladeEntity> {
        private Animatable(Experiment057BladeEntity entity) {
            super(entity, MODEL, ANIMATIONS, TEXTURE);
        }

        /** 片段 {@code parallel0} 由并行层控制器循环播放，没有主动画 */
        @Override
        protected String mainClip(AnimationEvent<YsmAnimatable<Experiment057BladeEntity>> event) {
            return null;
        }
    }
}
