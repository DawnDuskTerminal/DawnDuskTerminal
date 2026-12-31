package com.dawnduskterminal.modules.creature.ghast.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.YsmAnimatable;
import com.dawnduskterminal.client.animation.YsmEntityRenderer;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.core.molang.context.AnimationContext;
import com.dawnduskterminal.geckolib3.core.processor.IBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.modules.creature.ghast.GhastFruityEntity;
import com.dawnduskterminal.modules.creature.ghast.client.model.GhastFruityHeldBlock;
import com.dawnduskterminal.modules.creature.ghast.content.Ghasbigail;
import com.dawnduskterminal.modules.creature.ghast.content.GhastFruity;
import com.dawnduskterminal.modules.ysm.GhastFruityYsm;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * 「恶果」的客户端接线：模型两套几何、三张脸的切换、持块变体手里那块方块
 *
 * <p>普通形态与持块形态分别使用主几何和持块几何。
 * 加载持块几何时，{@code YsmPacks} 在构建网格前移除原件中的占位立方体。
 * 活体与本地布偶均根据实际持有的方块状态绘制方块模型。
 *
 * <p>恶果和无人机共享并行动画 {@code parallel0}。
 */
public final class GhastFruityRenderer {
    private GhastFruityRenderer() {}

    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(GhastFruity.GHASTFRUITY.get(), Renderer::new);
        event.registerEntityRenderer(Ghasbigail.DRONE.get(), Renderer::new);
    }

    private static final class Renderer extends YsmEntityRenderer<GhastFruityEntity, Animatable> {
        private final GhastFruityHeldBlock heldBlock = new GhastFruityHeldBlock();

        private Renderer(EntityRendererProvider.Context context) {
            super(context, Animatable::new);
        }

        @Override
        protected void renderHeldItems(
                GhastFruityEntity entity,
                AnimatedGeoModel model,
                PoseStack poseStack,
                MultiBufferSource bufferSource,
                int packedLight) {
            super.renderHeldItems(entity, model, poseStack, bufferSource, packedLight);
            if (overridden() || !entity.isBlockVariant()) {
                return;
            }
            BlockState state = heldBlock.state(entity.getHeldBlock(), entity.isIgnited());
            if (state.isAir()) {
                return;
            }

            poseStack.pushPose();
            GhastFruityHeldBlock.applyPose(poseStack);
            Minecraft.getInstance()
                    .getBlockRenderer()
                    .renderSingleBlock(
                            state,
                            poseStack,
                            bufferSource,
                            packedLight,
                            OverlayTexture.NO_OVERLAY,
                            ModelData.EMPTY,
                            null);
            poseStack.popPose();
        }
    }

    private static final class Animatable extends YsmAnimatable<GhastFruityEntity> {
        private Animatable(GhastFruityEntity entity) {
            super(entity);
        }

        @Override
        public ResourceLocation getModelLocation() {
            return !overridden() && entity.isBlockVariant() ? GhastFruityYsm.HELD_BLOCK : super.getModelLocation();
        }

        /** 模型包没有主动画：{@code parallel0} 由并行动画控制器循环播放 */
        @Override
        protected String mainClip(AnimationEvent<YsmAnimatable<GhastFruityEntity>> event) {
            return null;
        }

        /**
         * 三张脸：几何里是「一张底图 + 两片贴在脸前的薄片」
         *
         * <p>立方体的北面用的是贴图 (16,16) 那一张——平静的脸，它永远画；{@code annoyed} 与
         * {@code attack} 是两片薄片，谁可见谁就盖住平静的脸。所以「三张脸」不需要换贴图，
         * 只是把这两片薄片的可见性按状态开关；两片在同一深度上，绝不能同时可见。
         *
         * <p>状态取的是实体自己同步过来的 {@link GhastFruityEntity#getFace()}，不直接读
         * {@code getTarget()}：目标只在服务端有值，客户端读会永远读到 {@code null}。
         *
         * <p>必须在动画写入骨骼之后执行，因此挂在 {@code animate} 的末尾。
         */
        @Override
        protected boolean animate(AnimationContext<?> context, AnimationEvent<?> event) {
            boolean updated = super.animate(context, event);
            if (overridden()) return updated;
            GhastFruityEntity.Face face = this.entity.getFace();
            hideBone("annoyed", face != GhastFruityEntity.Face.ANNOYED);
            hideBone("attack", face != GhastFruityEntity.Face.ATTACK);
            return updated;
        }

        private void hideBone(String name, boolean hidden) {
            IBone bone = this.getAnimationProcessor().getBone(name);
            if (bone != null) {
                bone.setHidden(hidden);
            } else {
                DawnDuskTerminal.LOGGER.debug("恶果的模型里没有骨骼 {}", name);
            }
        }
    }
}
