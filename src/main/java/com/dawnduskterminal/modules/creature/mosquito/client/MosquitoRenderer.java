package com.dawnduskterminal.modules.creature.mosquito.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.mosquito.MosquitoEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class MosquitoRenderer extends MobRenderer<MosquitoEntity, MosquitoRenderer.MosquitoModel> {
    private static final ResourceLocation TEXTURE = DawnDuskTerminal.id("textures/entity/mosquito.png");

    public MosquitoRenderer(EntityRendererProvider.Context context) {
        super(context, new MosquitoModel(), 0.0675F);
    }

    @Override
    public ResourceLocation getTextureLocation(MosquitoEntity mosquito) {
        return TEXTURE;
    }

    @Override
    protected void scale(MosquitoEntity mosquito, PoseStack pose, float partialTick) {
        pose.scale(0.24F, 0.24F, 0.24F);
    }

    static final class MosquitoModel extends HierarchicalModel<MosquitoEntity> {
        private final ModelPart root;
        private final ModelPart leftWing;
        private final ModelPart rightWing;

        MosquitoModel() {
            super(RenderType::entityCutout);
            var mesh = new MeshDefinition();
            var body = mesh.getRoot()
                    .addOrReplaceChild(
                            "body",
                            CubeListBuilder.create()
                                    .texOffs(0, 8)
                                    .addBox(-1.5F, -1.5F, -2, 3, 3, 4)
                                    .texOffs(16, 8)
                                    .addBox(-1.5F, -1.25F, -4, 3, 2, 2)
                                    .texOffs(16, 0)
                                    .addBox(-0.375F, -0.5F, -8.5F, 0.75F, 0.75F, 4.5F),
                            PartPose.offset(0, 20, 0));
            body.addOrReplaceChild(
                    "abdomen",
                    CubeListBuilder.create()
                            .texOffs(0, 16)
                            .addBox(-1, -1, 0, 2, 2, 6)
                            .texOffs(16, 16)
                            .addBox(-0.5F, -0.5F, 6, 1, 1, 1.5F),
                    PartPose.offsetAndRotation(0, 0, 1.5F, -0.18F, 0, 0));
            for (int side : new int[] {1, -1}) {
                String prefix = side == 1 ? "left_" : "right_";
                body.addOrReplaceChild(
                        prefix + "wing",
                        CubeListBuilder.create()
                                .texOffs(0, 0)
                                .mirror(side == -1)
                                .addBox(side == 1 ? 0 : -8, -1, 0, 8, 4, 0),
                        PartPose.offsetAndRotation(side, -1.3F, -1, Mth.HALF_PI, -side * 0.4F, 0));
                addLeg(body, prefix + "foreleg", side, -1.5F, -0.8F);
                addLeg(body, prefix + "midleg", side, 0, 0.1F);
                addLeg(body, prefix + "hindleg", side, 1.5F, 0.95F);
            }
            root = LayerDefinition.create(mesh, 32, 32).bakeRoot();
            ModelPart thorax = root.getChild("body");
            leftWing = thorax.getChild("left_wing");
            rightWing = thorax.getChild("right_wing");
        }

        private static void addLeg(PartDefinition body, String name, int side, float z, float sweep) {
            var thigh = body.addOrReplaceChild(
                    name,
                    CubeListBuilder.create().texOffs(22, 16).addBox(-0.375F, 0, -0.375F, 0.75F, 3, 0.75F),
                    PartPose.offsetAndRotation(side, 0.25F, z, sweep, 0, -side));
            thigh.addOrReplaceChild(
                    "shin",
                    CubeListBuilder.create().texOffs(26, 16).addBox(-0.3F, 0, -0.3F, 0.6F, 4, 0.6F),
                    PartPose.offsetAndRotation(0, 3, 0, 0, 0, side * 0.75F));
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(MosquitoEntity mosquito, float swing, float amount, float age, float yaw, float pitch) {
            leftWing.zRot = 0.1F + 0.65F * Mth.cos(age * 2.7F + mosquito.getId());
            rightWing.zRot = -leftWing.zRot;
        }
    }
}
