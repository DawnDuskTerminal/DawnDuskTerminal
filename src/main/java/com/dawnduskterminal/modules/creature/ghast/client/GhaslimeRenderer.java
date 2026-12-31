package com.dawnduskterminal.modules.creature.ghast.client;

import com.dawnduskterminal.modules.creature.client.DeathRagdoll;
import com.dawnduskterminal.modules.creature.ghast.GhaslimeEntity;
import com.dawnduskterminal.modules.creature.ghast.client.model.GhaslimeModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

public final class GhaslimeRenderer extends MobRenderer<Mob, GhaslimeRenderer.Head> {
    public GhaslimeRenderer(EntityRendererProvider.Context context) {
        super(context, new Head(), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(Mob mob) {
        return mob instanceof GhaslimeEntity slime
                ? GhaslimeModel.adultTexture(slime.getSize())
                : GhaslimeModel.HATCHLING_TEXTURE;
    }

    @Override
    protected void setupRotations(Mob mob, PoseStack pose, float age, float yaw, float partial, float scale) {
        if (DeathRagdoll.active(mob)) {
            DeathRagdoll.pose(mob, partial).transform(mob, pose);
        } else {
            super.setupRotations(mob, pose, age, yaw, partial, scale);
        }
    }

    @Override
    protected void scale(Mob mob, PoseStack pose, float partial) {
        float width = mob.getBbWidth();
        shadowRadius = width * 0.45F;
        float stretch = mob instanceof GhaslimeEntity slime && !DeathRagdoll.active(mob)
                ? 1 + Mth.lerp(partial, slime.oSquish, slime.squish) / (slime.getSize() * 0.5F + 1)
                : 1;
        pose.scale(width / stretch, width * stretch, width / stretch);
    }

    static final class Head extends GhaslimeModel {
        private boolean ragdoll;

        @Override
        public void setupAnim(Mob entity, float swing, float amount, float age, float yaw, float pitch) {
            ragdoll = DeathRagdoll.active(entity);
        }

        @Override
        public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay, int color) {
            super.renderToBuffer(pose, buffer, light, ragdoll ? OverlayTexture.NO_OVERLAY : overlay, color);
        }
    }
}
