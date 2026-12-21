package com.dawnduskterminal.modules.terrain.client;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * 塔木窗户的竖直连接纹理，对应 Create 原版金合欢木窗户的竖向 2x2 连接图集。
 *
 * <p>只重映射使用 {@code towerwood_window_connected} 的侧面；顶面与底面使用
 * {@code towerwood_window_top}，与物品栏图标的顶底面一致。
 * 邻居只认同一种窗户方块，上方连通取第 1 格，下方连通取第 2 格，上下都连通取第 3 格。
 */
public class TowerWoodWindowModel extends BakedModelWrapper<BakedModel> {
    private static final int SHEET_SIZE = 2;
    private static final int VERTEX_STRIDE = 8;
    private static final int U_OFFSET = 4;
    private static final int V_OFFSET = 5;
    private static final ResourceLocation SHEET = DawnDuskTerminal.id("block/towerwood_window_connected");
    private static final ModelProperty<Integer> TILE_INDEX = new ModelProperty<>();

    public TowerWoodWindowModel(BakedModel original) {
        super(original);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData modelData) {
        Block block = state.getBlock();
        boolean above = level.getBlockState(pos.above()).is(block);
        boolean below = level.getBlockState(pos.below()).is(block);
        return ModelData.of(TILE_INDEX, (above ? 1 : 0) + (below ? 2 : 0));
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
        Integer stored = data.get(TILE_INDEX);
        int sideIndex = stored == null ? 0 : stored;
        List<BakedQuad> out = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            if (quad.getSprite().contents().name().equals(SHEET)) {
                // 只有侧面用连接图集，按上下邻居取竖向连接格；顶面与底面走独立贴图，原样输出
                out.add(remap(quad, sideIndex));
            } else {
                out.add(quad);
            }
        }
        return out;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
        return getQuads(state, side, rand, ModelData.EMPTY, null);
    }

    private static BakedQuad remap(BakedQuad quad, int index) {
        int col = index % SHEET_SIZE;
        int row = index / SHEET_SIZE;
        var sprite = quad.getSprite();
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        float tileU = u0 + col * (u1 - u0) / SHEET_SIZE;
        float tileV = v0 + row * (v1 - v0) / SHEET_SIZE;
        int[] vertices = quad.getVertices().clone();
        for (int vertex = 0; vertex < 4; vertex++) {
            int offset = vertex * VERTEX_STRIDE;
            float u = Float.intBitsToFloat(vertices[offset + U_OFFSET]);
            float v = Float.intBitsToFloat(vertices[offset + V_OFFSET]);
            vertices[offset + U_OFFSET] = Float.floatToRawIntBits(tileU + (u - u0) / SHEET_SIZE);
            vertices[offset + V_OFFSET] = Float.floatToRawIntBits(tileV + (v - v0) / SHEET_SIZE);
        }
        return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), sprite, quad.isShade());
    }
}
