package com.dawnduskterminal.modules.creature.ghast.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.ghast.client.model.GhaslimeModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;

import java.util.ArrayList;

public final class GhaslimeModelTest {
    private GhaslimeModelTest() {}

    public static void check() {
        var live = new GhaslimeRenderer.Head().root();
        var corpse = new GhaslimeModel().root();
        var head = corpse.getChild("head");
        if (live == corpse || live.getChild("head") == head) throw new AssertionError("活体与遗体共用了模型部件。");

        var cubes = new ArrayList<ModelPart.Cube>();
        head.visit(new PoseStack(), (pose, path, index, cube) -> cubes.add(cube));
        if (!corpse.isEmpty() || corpse.getAllParts().count() != 2 || cubes.size() != 1)
            throw new AssertionError("恶魂史莱姆模型应当仅包含一个头部立方体。");
        var cube = cubes.getFirst();
        if (cube.minX != -8 || cube.minY != 8 || cube.minZ != -8 || cube.maxX != 8 || cube.maxY != 24 || cube.maxZ != 8)
            throw new AssertionError("恶魂史莱姆头部边界错误。");

        var large = DawnDuskTerminal.id("textures/entity/ghaslime_large.png");
        if (!GhaslimeModel.HATCHLING_TEXTURE.equals(DawnDuskTerminal.id("textures/entity/ghaslime_small.png"))
                || !GhaslimeModel.adultTexture(1).equals(large)
                || !GhaslimeModel.adultTexture(2).equals(DawnDuskTerminal.id("textures/entity/ghaslime_medium.png"))
                || !GhaslimeModel.adultTexture(4).equals(large)) {
            throw new AssertionError("恶魂史莱姆或其幼体的贴图选择错误。");
        }
    }
}
