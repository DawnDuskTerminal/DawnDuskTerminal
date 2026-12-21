package com.dawnduskterminal.modules.terrain.client;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * 给普通方块模型的所有面补上 tintindex 0。
 *
 * <p>塔木木板原版由暮色森林按坐标着色，项目里的塔木台阶与塔木墙沿用同一张塔木木板贴图，
 * 模型本身没有 tintindex，因此用这个包装器统一补 0，再由 {@link TowerWoodColors} 给出同一套颜色。
 */
public class TintIndexModel extends BakedModelWrapper<BakedModel> {
    public TintIndexModel(BakedModel original) {
        super(original);
    }

    @Override
    public List<BakedQuad> getQuads(
            @Nullable BlockState state,
            @Nullable Direction side,
            RandomSource rand,
            ModelData data,
            @Nullable RenderType renderType) {
        List<BakedQuad> quads = super.getQuads(state, side, rand, data, renderType);
        if (quads.isEmpty()) {
            return quads;
        }
        List<BakedQuad> out = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            if (quad.getTintIndex() == 0) {
                out.add(quad);
            } else {
                out.add(new BakedQuad(
                        quad.getVertices().clone(), 0, quad.getDirection(), quad.getSprite(), quad.isShade()));
            }
        }
        return out;
    }
}
