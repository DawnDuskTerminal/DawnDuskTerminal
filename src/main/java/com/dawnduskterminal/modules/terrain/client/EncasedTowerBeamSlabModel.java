package com.dawnduskterminal.modules.terrain.client;

import com.dawnduskterminal.client.model.ConnectedTexture47;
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
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 「封装塔木梁台阶」的上下两面连接纹理
 *
 * <p>侧面使用固定裁切贴图，不参与连接；只有顶面与底面使用 {@code encased_towerbeam_connected} 图集。
 * 与 {@link MountedTowerWoodModel} 相同，邻居在渲染时从世界读取。
 */
public class EncasedTowerBeamSlabModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<int[]> CT_INDICES = new ModelProperty<>();

    public EncasedTowerBeamSlabModel(BakedModel original) {
        super(original);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData modelData) {
        int[] indices = new int[6];
        Arrays.fill(indices, -1);
        for (Direction face : new Direction[] {Direction.UP, Direction.DOWN}) {
            indices[face.ordinal()] =
                    ConnectedTexture47.index(level, pos, face, neighbour -> neighbour.is(state.getBlock()));
        }
        return ModelData.of(CT_INDICES, indices);
    }

    @Override
    public List<BakedQuad> getQuads(
            @Nullable BlockState state,
            @Nullable Direction side,
            RandomSource rand,
            ModelData data,
            @Nullable RenderType renderType) {
        List<BakedQuad> quads = super.getQuads(state, side, rand, data, renderType);
        int[] indices = data.get(CT_INDICES);
        if (indices == null || quads.isEmpty()) {
            return quads;
        }

        List<BakedQuad> out = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            Direction direction = quad.getDirection();
            int index = indices[direction.ordinal()];
            if (index < 0 || (direction != Direction.UP && direction != Direction.DOWN)) {
                out.add(quad);
            } else {
                out.add(MountedTowerWoodModel.remap(quad, index));
            }
        }
        return out;
    }
}
