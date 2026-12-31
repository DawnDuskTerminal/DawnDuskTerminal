package com.dawnduskterminal.modules.creature.goblinknight.client;

import com.dawnduskterminal.client.animation.YsmAnimatable;
import com.dawnduskterminal.client.animation.YsmEntityRenderer;
import com.dawnduskterminal.geckolib3.core.builder.ILoopType.EDefaultLoopTypes;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.modules.creature.goblinknight.GoblinKnightEntity;
import com.dawnduskterminal.modules.creature.goblinknight.content.GoblinKnight;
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
    }

    static final class Animatable extends YsmAnimatable<GoblinKnightEntity> {
        private Animatable(GoblinKnightEntity entity) {
            super(entity);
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
