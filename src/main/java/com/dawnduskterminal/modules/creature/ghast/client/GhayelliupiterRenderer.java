package com.dawnduskterminal.modules.creature.ghast.client;

import com.dawnduskterminal.client.animation.YsmAnimatable;
import com.dawnduskterminal.client.animation.YsmEntityRenderer;
import com.dawnduskterminal.geckolib3.core.PlayState;
import com.dawnduskterminal.geckolib3.core.builder.AnimationBuilder;
import com.dawnduskterminal.geckolib3.core.builder.ILoopType;
import com.dawnduskterminal.geckolib3.core.controller.AnimationController;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.core.molang.context.AnimationContext;
import com.dawnduskterminal.geckolib3.core.processor.IBone;
import com.dawnduskterminal.modules.creature.ghast.GhayelliupiterEntity;
import com.dawnduskterminal.modules.creature.ghast.content.Ghayelliupiter;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

public final class GhayelliupiterRenderer {
    private GhayelliupiterRenderer() {}

    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Ghayelliupiter.MOTHER.get(), Renderer::new);
        // 火球必须注册渲染器：缺失时 EntityRenderDispatcher 取到 null，客户端将抛出空指针异常并崩溃
        event.registerEntityRenderer(
                Ghayelliupiter.FIREBALL.get(), context -> new ThrownItemRenderer<>(context, 3.0F, true));
    }

    private static final class Renderer extends YsmEntityRenderer<GhayelliupiterEntity, Animatable> {
        private Renderer(EntityRendererProvider.Context context) {
            super(context, Animatable::new);
            // 碰撞箱为 8 格见方，影子半径取其一半
            this.shadowRadius = 4.0F;
        }
    }

    private static final class Animatable extends YsmAnimatable<GhayelliupiterEntity> {
        private Animatable(GhayelliupiterEntity entity) {
            super(entity);
        }

        @Override
        protected void registerHostControllers() {
            for (int i = 0; i < 4; i++) {
                int arm = i;
                String clip = "spawns" + (i + 1);
                addAnimationController(new AnimationController<>(this, clip, 0, event -> {
                    if (!entity.animating(arm)) {
                        event.getController().markNeedsReload();
                        return PlayState.STOP;
                    }
                    event.getController()
                            .setAnimation(
                                    new AnimationBuilder().addAnimation(clip, ILoopType.EDefaultLoopTypes.PLAY_ONCE));
                    return PlayState.CONTINUE;
                }));
            }
        }

        @Override
        protected String mainClip(AnimationEvent<YsmAnimatable<GhayelliupiterEntity>> event) {
            return null;
        }

        @Override
        protected boolean animate(AnimationContext<?> context, AnimationEvent<?> event) {
            boolean updated = super.animate(context, event);
            if (overridden()) return updated;
            IBone feuer = getAnimationProcessor().getBone("feuer");
            if (feuer != null) feuer.setHidden(!entity.isCharging());
            return updated;
        }
    }
}
