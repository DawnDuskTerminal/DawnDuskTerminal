package com.dawnduskterminal.client.model;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** 按面选择 2×2 纵向连接图集中的一格，保留其他贴图的原始 UV。 */
public final class VerticalConnectedModel extends BakedModelWrapper<BakedModel> {
    private static final int SHEET_SIZE = 2;
    private static final int VERTEX_STRIDE = 8;
    private static final int U_OFFSET = 4;
    private static final int V_OFFSET = 5;
    private static final ModelProperty<VerticalConnection> CONNECTION = new ModelProperty<>();

    private final ResourceLocation sheet;
    private final boolean connectEnds;

    public VerticalConnectedModel(BakedModel original, ResourceLocation id, boolean connectEnds) {
        super(original);
        this.sheet = DawnDuskTerminal.id("block/" + id.getPath() + "_connected");
        this.connectEnds = connectEnds;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData modelData) {
        return ModelData.of(CONNECTION, VerticalConnection.at(level, pos, state.getBlock(), connectEnds));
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
        VerticalConnection connection = data.get(CONNECTION);
        List<BakedQuad> out = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            if (quad.getSprite().contents().name().equals(sheet)) {
                Direction face = quad.getDirection();
                // 双面笼板的正反面共享同一段纹理。顶板和底板按实际高度判断，避免背面选反上下段。
                if (connectEnds && side == null && face.getAxis().isVertical()) {
                    face = Float.intBitsToFloat(quad.getVertices()[1]) > 0.5F ? Direction.UP : Direction.DOWN;
                }
                out.add(remap(quad, connection == null ? 0 : connection.tile(face)));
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
