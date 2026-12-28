package com.dawnduskterminal.modules.equipment.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.client.EmissiveRenderTypes;
import com.dawnduskterminal.modules.equipment.entity.NightMothEntity;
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

public final class NightMothRenderer extends MobRenderer<NightMothEntity, NightMothRenderer.MothModel> {
    private static final ResourceLocation TEXTURE = DawnDuskTerminal.id("textures/entity/night_moth.png");

    public NightMothRenderer(EntityRendererProvider.Context context) {
        super(context, new MothModel(), 0.08F);
    }

    @Override
    public ResourceLocation getTextureLocation(NightMothEntity moth) {
        return TEXTURE;
    }

    @Override
    protected void scale(NightMothEntity moth, PoseStack pose, float partialTick) {
        pose.scale(0.5F, 0.5F, 0.5F);
    }

    static final class MothModel extends HierarchicalModel<NightMothEntity> {
        private final ModelPart root;
        private final ModelPart body;
        private final ModelPart leftWing;
        private final ModelPart rightWing;

        MothModel() {
            super(EmissiveRenderTypes::of);
            var mesh = new MeshDefinition();
            var thorax = mesh.getRoot()
                    .addOrReplaceChild(
                            "body",
                            CubeListBuilder.create()
                                    .texOffs(0, 8)
                                    .addBox(-1, -1, -3, 2, 2, 6)
                                    .texOffs(14, 0)
                                    .addBox(-2, -3, -3, 1, 3, 0)
                                    .texOffs(14, 0)
                                    .addBox(1, -3, -3, 1, 3, 0),
                            PartPose.offset(0, 20, 0));
            // 翅面沿局部纵轴展开，绕胸部两侧的翼根上下振动。
            thorax.addOrReplaceChild(
                    "left_wing",
                    CubeListBuilder.create().texOffs(0, 0).addBox(0, -4, 0, 7, 8, 0),
                    PartPose.offsetAndRotation(0.75F, -0.5F, 0, Mth.HALF_PI, 0, 0));
            thorax.addOrReplaceChild(
                    "right_wing",
                    CubeListBuilder.create().texOffs(0, 0).mirror().addBox(-7, -4, 0, 7, 8, 0),
                    PartPose.offsetAndRotation(-0.75F, -0.5F, 0, Mth.HALF_PI, 0, 0));
            root = LayerDefinition.create(mesh, 16, 16).bakeRoot();
            body = root.getChild("body");
            leftWing = body.getChild("left_wing");
            rightWing = body.getChild("right_wing");
        }

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(NightMothEntity moth, float swing, float amount, float age, float yaw, float pitch) {
            body.xRot = pitch * Mth.DEG_TO_RAD;
            leftWing.zRot = -0.3F + 0.85F * Mth.cos(age * 1.9F + moth.getId());
            rightWing.zRot = -leftWing.zRot;
        }
    }
}
