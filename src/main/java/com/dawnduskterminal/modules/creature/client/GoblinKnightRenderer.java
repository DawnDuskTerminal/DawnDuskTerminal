package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.client.animation.YsmAnimatable;
import com.dawnduskterminal.client.animation.YsmEntityRenderer;
import com.dawnduskterminal.geckolib3.core.builder.ILoopType.EDefaultLoopTypes;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.core.molang.context.AnimationContext;
import com.dawnduskterminal.modules.creature.content.GoblinKnight;
import com.dawnduskterminal.modules.creature.entity.GoblinKnightEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

public final class GoblinKnightRenderer {
    private GoblinKnightRenderer() {}

    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(GoblinKnight.ENTITY.get(), Renderer::new);
    }

    private static final class Renderer extends YsmEntityRenderer<GoblinKnightEntity, Animatable> {
        private Renderer(EntityRendererProvider.Context context) {
            super(context, Animatable::new);
        }

        @Override
        protected void setupRotations(
                GoblinKnightEntity entity, PoseStack stack, float age, float yaw, float partialTick, float scale) {
            if (currentAnimatable instanceof Animatable animation) {
                animation.waiting = animation.sampled
                        && entity.isDeadOrDying()
                        && animation.getEntity() == entity
                        && DeathRagdoll.serverRoute(entity)
                        && RangerDeathPose.hold(entity, animation.getCurrentModel(), partialTick, stack);
                if (animation.waiting) return;
            }
            super.setupRotations(entity, stack, age, yaw, partialTick, scale);
        }
    }

    static final class Animatable extends YsmAnimatable<GoblinKnightEntity> {
        // 仅在本实例当前骨骼已成功采样且此后未再次求值时，才能直接复用模型。
        boolean sampled;
        private boolean waiting;

        private Animatable(GoblinKnightEntity entity) {
            super(entity);
        }

        @Override
        protected boolean animate(AnimationContext<?> context, AnimationEvent<?> event) {
            // 同一帧只在 setupRotations 判定一次，避免等待期限恰在持物姿态求值前届满。
            if (waiting) {
                waiting = false;
                return false;
            }
            sampled = false;
            return super.animate(context, event);
        }

        @Override
        protected String mainClip(AnimationEvent<YsmAnimatable<GoblinKnightEntity>> event) {
            if (entity.hurtTime > 0) return "attacked";
            if (entity.isInWater() && !entity.onGround()) return "swim_stand";
            if (!entity.onGround() && !entity.isInWater()) return "jump";
            boolean moving = event.getLimbSwingAmount() > 0.05F;
            if (!moving) return "idle";
            return entity.isSprinting() ? "run" : "walk";
        }

        @Override
        protected EDefaultLoopTypes mainLoop(String clip) {
            return "attacked".equals(clip) ? EDefaultLoopTypes.PLAY_ONCE : EDefaultLoopTypes.LOOP;
        }
    }
}
