package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.client.animation.YsmAnimatable;
import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.core.molang.context.AnimationContext;
import com.dawnduskterminal.geckolib3.geo.IGeoRenderer;
import com.dawnduskterminal.geckolib3.model.provider.data.EntityModelData;
import com.dawnduskterminal.modules.ysm.YsmPackUser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.Projectile;

import java.util.List;

/** 投掷物不经过生物渲染器，仍须使用同一动画实例选择贴图、光照和比例。 */
public abstract class YsmProjectileRenderer<T extends Projectile & YsmPackUser> extends EntityRenderer<T>
        implements IGeoRenderer<T> {
    protected YsmProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.15F;
    }

    private Animatable<T> animation(T entity) {
        return YsmAnimatable.cached(entity, this, Animatable::new);
    }

    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack stack, MultiBufferSource buffers, int light) {
        var animation = animation(entity);
        EntityModelData data = new EntityModelData();
        var event = new AnimationEvent<>(animation, 0.0F, 0.0F, partialTick, false, List.of(data));
        animation.setCustomAnimations(new AnimationContext<>(entity, animation, event, data), event);
        var model = animation.getCurrentModel();
        if (model == null) return;
        stack.pushPose();
        orient(entity, stack, partialTick);
        render(
                model,
                entity,
                partialTick,
                animation.renderType(),
                stack,
                buffers,
                null,
                animation.modelLight(light),
                OverlayTexture.NO_OVERLAY,
                1,
                1,
                1,
                1);
        stack.popPose();
    }

    protected void orient(T entity, PoseStack stack, float partialTick) {
        stack.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partialTick, entity.yRotO, entity.getYRot()) - 90.0F));
        stack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partialTick, entity.xRotO, entity.getXRot())));
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return animation(entity).getTextureLocation();
    }

    @Override
    public float getHeightScale(T entity) {
        return animation(entity).pack().heightScale();
    }

    @Override
    public float getWidthScale(T entity) {
        return animation(entity).pack().widthScale();
    }

    @Override
    public MultiBufferSource getCurrentRTB() {
        return null;
    }

    private static final class Animatable<T extends Projectile & YsmPackUser> extends YsmAnimatable<T> {
        private Animatable(T entity) {
            super(entity);
        }

        @Override
        protected String mainClip(AnimationEvent<YsmAnimatable<T>> event) {
            return null;
        }
    }
}
