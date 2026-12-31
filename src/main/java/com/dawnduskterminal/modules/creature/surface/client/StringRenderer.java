package com.dawnduskterminal.modules.creature.surface.client;

import com.dawnduskterminal.client.animation.AnimatedStripTexture;
import com.dawnduskterminal.client.animation.YsmAnimatable;
import com.dawnduskterminal.client.animation.YsmEntityRenderer;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.modules.creature.surface.StringEntity;
import com.dawnduskterminal.modules.creature.surface.content.Strings;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * 「弦」的客户端接线
 *
 * <p>小型与大型是两个不同的 geo 模型，贴图直接指向流体方块的两张图：
 * {@code textures/block/unstable_liquid_still.png} 与 {@code textures/block/unstable_liquid_flow.png}。
 * geo 里的 texture_width/height 是单帧尺寸 16x16 与 32x32。
 *
 * <p>大小形态分别使用作者提供的动画文件，两条片段 {@code parallel0} / {@code parallel1}
 * 由并行动画控制器循环播放，里面用的 {@code ysm.bone_pivot_abs}、{@code ysm.perlin_noise}、
 * {@code math.random} 都是运行时真算的，不做任何替换。
 *
 * <p>这两张贴图是 32 帧的竖条，由 {@link AnimatedStripTexture} 按 {@code .mcmeta} 逐帧上传。
 *
 * <p>渲染类型用半透明的自发光实体层：流体贴图的 alpha 是 230/255，默认的 cutout 会把它当成不透明；
 * 自发光让整张贴图不受天光与方块光压暗，全身一直亮。
 *
 * <p><b>为什么不用原版的 {@code RenderType.entityTranslucentEmissive}</b>：那个类型的写掩码是
 * {@code COLOR_WRITE}，<strong>不写深度</strong>。1.21 的绘制顺序是「实体 → 半透明区块层（流体就这一层）
 * → 云」，流体与云都在实体之后画、按深度测试混合；实体一旦不进深度缓冲，这两层就会整片盖在它身上，
 * 看起来就是被流体和天上的云挡在后面。这里按 {@code entityTranslucent} 的配方自己配一个：
 * 自发光 shader、不挂光图、保留半透明，写掩码用默认的 {@code COLOR_DEPTH_WRITE}。
 *
 * <p>模型里没有死亡片段，死亡时姿态层照旧按动画摆动，只是不再位移。
 */
public final class StringRenderer {
    private StringRenderer() {}

    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Strings.STRING.get(), Renderer::new);
    }

    private static final class Renderer extends YsmEntityRenderer<StringEntity, Animatable> {
        private Renderer(EntityRendererProvider.Context context) {
            super(context, Animatable::new);
        }

        @Override
        protected boolean suppressDefaultDeathRotation() {
            return true;
        }

        @Override
        protected float scaleOf(StringEntity entity) {
            return entity.getRenderScale();
        }
    }

    private static final class Animatable extends YsmAnimatable<StringEntity> {
        private Animatable(StringEntity entity) {
            super(entity);
        }

        /** 模型里没有 main 片段：姿态全在 parallel0 / parallel1 里，由并行动画控制器循环播放 */
        @Override
        protected String mainClip(AnimationEvent<YsmAnimatable<StringEntity>> event) {
            return null;
        }
    }
}
