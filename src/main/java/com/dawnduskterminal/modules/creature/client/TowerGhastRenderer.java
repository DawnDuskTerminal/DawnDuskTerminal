package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.client.animation.YsmAnimatable;
import com.dawnduskterminal.client.animation.YsmEntityRenderer;
import com.dawnduskterminal.geckolib3.core.builder.Animation;
import com.dawnduskterminal.geckolib3.core.builder.ILoopType.EDefaultLoopTypes;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.modules.creature.content.TestGhast592;
import com.dawnduskterminal.modules.creature.content.TowerGhast;
import com.dawnduskterminal.modules.creature.entity.TowerGhastEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * 高塔恶魂的客户端接线
 *
 * <p>模型包按 YSM 的原样布局放在 {@code assets/dawnduskterminal/ysm/tower_ghast/} 下，运行时解析，
 * 因此这里没有「几何 / 动画 / 贴图」三条路径要写，也没有转换器要跑：动画文件里的 Molang 表达式
 * 由 {@code client/animation} 那套运行时逐帧求值，包括有状态的物理滤波与 {@code timeline} 程序。
 *
 * <p>模型的显示比例取自包内 {@code ysm.json} 的 {@code properties.height_scale}（0.7）。
 */
public final class TowerGhastRenderer {
    private TowerGhastRenderer() {}

    // 静态绑定不运行 pre_parallel0 和 pre_parallel2，须排除默认人形未显示的服装、发型与表情。
    private static final Set<String> ALTERNATES = Set.of(
            "bra",
            "Tri",
            "Hat",
            "LeftTear",
            "RightTear",
            "X",
            "laugh",
            "v",
            "delta",
            "Read",
            "w",
            "p",
            "ForeType2",
            "Bung");

    static void bindCorpse(AnimatedGeoModel model) {
        // 预览、死亡特效和其他形态使用独立根节点，不能绑定到人形躯干。
        for (var root : model.topLevelBones()) {
            if (!root.getName().equals("Root")) root.setHidden(true);
        }
        // 死亡通知可能迟于 death 片段的末帧，该帧会将 AllBody 缩至零。
        var body = model.bones().get("AllBody");
        if (body != null) body.setScale(1, 1, 1);
        for (var bone : model.bones().values()) {
            if (ALTERNATES.contains(bone.getName()) || bone.getName().startsWith("ysmGlow")) bone.setHidden(true);
        }
    }

    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(TowerGhast.TOWER_GHAST.get(), context -> new Renderer(context, true));
        event.registerEntityRenderer(TestGhast592.ENTITY.get(), context -> new Renderer(context, false));
    }

    private static final class Renderer extends YsmEntityRenderer<TowerGhastEntity, Animatable> {
        private final boolean hasDeathClip;

        private Renderer(EntityRendererProvider.Context context, boolean hasDeathClip) {
            super(context, Animatable::new);
            this.hasDeathClip = hasDeathClip;
        }

        /** 只有 591 的默认模型具有死亡片段。 */
        @Override
        protected boolean suppressDefaultDeathRotation() {
            return hasDeathClip;
        }
    }

    // 状态可能长于动作。停留在末帧，避免同一次受击或死亡重新触发时间轴。
    public static EDefaultLoopTypes mainLoop(@Nullable Animation animation) {
        if (animation == null || animation.loop.isRepeatingAfterEnd()) return EDefaultLoopTypes.LOOP;
        return switch (animation.animationName) {
            case "attacked", "death" -> EDefaultLoopTypes.HOLD_ON_LAST_FRAME;
            default -> EDefaultLoopTypes.LOOP;
        };
    }

    private static final class Animatable extends YsmAnimatable<TowerGhastEntity> {
        private Animatable(TowerGhastEntity entity) {
            super(entity);
        }

        /**
         * 主动画的选择
         *
         * <p>「在不在走」由实体自己判断，<strong>不用 {@code event.isMoving()}</strong>：
         * 这个 fork 里那个标志是 {@code limbSwingAmount <= 阈值}，也就是「几乎没在动」时为真，
         * 直接拿来用会把 walk 与 idle 播反（实测症状是走路时身体不前倾、只有平移）。
         */
        @Override
        protected String mainClip(AnimationEvent<YsmAnimatable<TowerGhastEntity>> event) {
            return this.entity.mainAnimation(isMoving(event.getPartialTick()));
        }

        @Override
        protected EDefaultLoopTypes mainLoop(String clip) {
            return TowerGhastRenderer.mainLoop(getAnimation(clip));
        }

        private boolean isMoving(float partialTick) {
            return this.entity.walkAnimation.speed(partialTick) > 0.05F
                    || this.entity.getDeltaMovement().horizontalDistance() > 0.02D;
        }
    }
}
