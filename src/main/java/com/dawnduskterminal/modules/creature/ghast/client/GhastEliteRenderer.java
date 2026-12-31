package com.dawnduskterminal.modules.creature.ghast.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.animation.YsmAnimatable;
import com.dawnduskterminal.client.animation.YsmEntityRenderer;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.core.molang.context.AnimationContext;
import com.dawnduskterminal.geckolib3.core.processor.IBone;
import com.dawnduskterminal.modules.creature.ghast.GhastEliteEntity;
import com.dawnduskterminal.modules.creature.ghast.content.GhastElite;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * 「大恶魂」的客户端注册
 *
 * <p>动画共两段，均由并行动画控制器逐帧求值，没有主动画：
 * {@code parallel0} 为七根触手与四肢的柏林噪声摆动；
 * {@code parallel1} 为每帧执行的 {@code timeline} 程序（布条与触手的链式物理，
 * 以 {@code ysm.bone_pivot_abs} 读取各段当前位置，以 {@code fn.*} 的四元数函数计算朝向，
 * 以 {@code ysm.first_order} 做一阶滤波）。
 */
public final class GhastEliteRenderer {
    private GhastEliteRenderer() {}

    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(GhastElite.GHAST_ELITE.get(), Renderer::new);
        // 火球必须注册渲染器：缺失时 EntityRenderDispatcher 取到 null，客户端将抛出空指针异常并崩溃
        event.registerEntityRenderer(
                GhastElite.GHAST_ELITE_FIREBALL.get(), context -> new ThrownItemRenderer<>(context, 3.0F, true));
    }

    private static final class Renderer extends YsmEntityRenderer<GhastEliteEntity, Animatable> {
        private Renderer(EntityRendererProvider.Context context) {
            super(context, Animatable::new);
            // 碰撞箱为 8 格见方，影子半径取其一半
            this.shadowRadius = 4.0F;
        }
    }

    private static final class Animatable extends YsmAnimatable<GhastEliteEntity> {
        private Animatable(GhastEliteEntity entity) {
            super(entity);
        }

        /** 不存在主动画：全部通道均由并行动画层写入 */
        @Override
        protected String mainClip(AnimationEvent<YsmAnimatable<GhastEliteEntity>> event) {
            return null;
        }

        /**
         * 三种面部状态：几何由「一张底图 {@code thehead} 与两片位于脸前的薄片」构成
         *
         * <p>{@code annoyed} 与 {@code atack} 是两片薄片，名称取自模型包。可见的薄片将遮盖底图，
         * 因此切换面部状态无须更换贴图，只需依据 {@link GhastEliteEntity#getFace()} 设置可见性。
         * 两片薄片处于同一深度，不得同时可见。
         *
         * <p>状态取自实体同步数据 {@code DATA_FACE}，不直接读取 {@code getTarget()}：后者仅在服务端有值。
         * 该逻辑位于 {@code animate} 的末尾，因此于动画写入骨骼之后、读取骨骼矩阵之前生效。
         */
        @Override
        protected boolean animate(AnimationContext<?> context, AnimationEvent<?> event) {
            boolean updated = super.animate(context, event);
            if (overridden()) return updated;
            GhastEliteEntity.Face face = this.entity.getFace();
            hideBone("annoyed", face != GhastEliteEntity.Face.ANNOYED);
            hideBone("atack", face != GhastEliteEntity.Face.ATTACK);
            return updated;
        }

        private void hideBone(String name, boolean hidden) {
            IBone bone = this.getAnimationProcessor().getBone(name);
            if (bone != null) {
                bone.setHidden(hidden);
            } else if (DawnDuskTerminal.LOGGER.isDebugEnabled()) {
                // 该方法每帧执行：仅在调试级别启用时才构造日志文本，避免逐帧产生无用字符串
                DawnDuskTerminal.LOGGER.debug("大恶魂的模型缺少骨骼 {}", name);
            }
        }
    }
}
