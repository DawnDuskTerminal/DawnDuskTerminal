package com.dawnduskterminal.modules.creature.ghast.client.model;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

public class GhaslimeModel extends HierarchicalModel<Mob> {
    public static final ResourceLocation HATCHLING_TEXTURE = DawnDuskTerminal.id("textures/entity/ghaslime_small.png");
    private static final ResourceLocation MEDIUM = DawnDuskTerminal.id("textures/entity/ghaslime_medium.png");
    private static final ResourceLocation LARGE = DawnDuskTerminal.id("textures/entity/ghaslime_large.png");

    private final ModelPart root;

    public GhaslimeModel() {
        var mesh = new MeshDefinition();
        mesh.getRoot()
                .addOrReplaceChild(
                        "head", CubeListBuilder.create().texOffs(0, 0).addBox(-8, 8, -8, 16, 16, 16), PartPose.ZERO);
        root = LayerDefinition.create(mesh, 64, 32).bakeRoot();
    }

    public static ResourceLocation adultTexture(int size) {
        return size == 2 ? MEDIUM : LARGE;
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Mob entity, float swing, float amount, float age, float yaw, float pitch) {}
}
