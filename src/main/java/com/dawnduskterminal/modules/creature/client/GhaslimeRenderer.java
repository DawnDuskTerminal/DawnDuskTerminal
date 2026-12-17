package com.dawnduskterminal.modules.creature.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.entity.GhaslimeEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

public final class GhaslimeRenderer extends MobRenderer<Mob, GhaslimeRenderer.Head> {
    private static final ResourceLocation SMALL = DawnDuskTerminal.id("textures/entity/ghaslime_small.png");
    private static final ResourceLocation MEDIUM = DawnDuskTerminal.id("textures/entity/ghaslime_medium.png");
    private static final ResourceLocation LARGE = DawnDuskTerminal.id("textures/entity/ghaslime_large.png");

    public GhaslimeRenderer(EntityRendererProvider.Context context) {
        super(context, new Head(), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(Mob mob) {
        return mob instanceof GhaslimeEntity slime ? (slime.getSize() == 2 ? MEDIUM : LARGE) : SMALL;
    }

    @Override
    protected void scale(Mob mob, PoseStack pose, float partial) {
        float width = mob.getBbWidth();
        shadowRadius = width * 0.45F;
        float stretch = mob instanceof GhaslimeEntity slime
                ? 1 + Mth.lerp(partial, slime.oSquish, slime.squish) / (slime.getSize() * 0.5F + 1)
                : 1;
        pose.scale(width / stretch, width * stretch, width / stretch);
    }

    static final class Head extends HierarchicalModel<Mob> {
        private final ModelPart root;

        Head() {
            var mesh = new MeshDefinition();
            mesh.getRoot()
                    .addOrReplaceChild(
                            "head",
                            CubeListBuilder.create().texOffs(0, 0).addBox(-8, 8, -8, 16, 16, 16),
                            PartPose.ZERO);
            root = LayerDefinition.create(mesh, 64, 32).bakeRoot();
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(Mob entity, float swing, float amount, float age, float yaw, float pitch) {}
    }
}
