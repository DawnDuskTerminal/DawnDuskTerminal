package com.dawnduskterminal.modules.experiment.e115.client;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import twilightforest.block.Experiment115Block;

import java.util.List;

/** 只有直接承托完整试验物品115的柱节使用贴图上半部的过渡纹理。 */
public final class Experiment115PillarModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Boolean> CAPPED = new ModelProperty<>();
    private final List<BakedQuad> capped;

    public Experiment115PillarModel(BakedModel original) {
        super(original);
        capped = original.getQuads(null, null, RandomSource.create(115), ModelData.EMPTY, null).stream()
                .map(quad -> quad.getDirection().getAxis().isHorizontal() ? shoulder(quad) : quad)
                .toList();
    }

    private static BakedQuad shoulder(BakedQuad quad) {
        var sprite = quad.getSprite();
        int[] vertices = quad.getVertices().clone();
        float shift = (sprite.getV1() - sprite.getV0()) / 2;
        for (int i = 5; i < vertices.length; i += vertices.length / 4) {
            vertices[i] = Float.floatToRawIntBits(Float.intBitsToFloat(vertices[i]) - shift);
        }
        return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), sprite, quad.isShade());
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        var above = level.getBlockState(pos.above());
        return ModelData.of(
                CAPPED,
                above.getBlock() instanceof Experiment115Block && above.getValue(Experiment115Block.BITES_TAKEN) == 0);
    }

    @Override
    public List<BakedQuad> getQuads(
            BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        if (side == null && Boolean.TRUE.equals(data.get(CAPPED))) return capped;
        return super.getQuads(state, side, random, data, type);
    }
}
