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

import java.util.EnumMap;
import java.util.List;
import java.util.stream.IntStream;

public final class JupitroomsModel extends BakedModelWrapper<BakedModel> {
    private record Cap(int top, int bottom, int clearance, long seed) {}

    private static final ModelProperty<Cap> CAP = new ModelProperty<>();
    private static final Cap SINGLE = new Cap(0, 0, 0, 0);

    private final EnumMap<Direction, List<List<BakedQuad>>> tiles = new EnumMap<>(Direction.class);

    public JupitroomsModel(BakedModel original) {
        super(original);
        var random = RandomSource.create(115);
        for (var face : Direction.values()) {
            var quads = original.getQuads(null, face, random, ModelData.EMPTY, null);
            // 所有方向共用图集规格。侧面第 32 至 63 格只映射到伸至方块下方的双面条带。
            tiles.put(
                    face,
                    IntStream.range(0, 64)
                            .mapToObj(index -> quads.stream()
                                    .filter(q -> face.getAxis().isVertical() || hanging(q) == (index >= 32))
                                    .map(q -> tile(q, face, index))
                                    .toList())
                            .toList());
        }
    }

    // 模型文件的顶点最低只能到 -16。长垂带的下半段由同一对面片下移一格得到。
    private static BakedQuad tile(BakedQuad quad, Direction face, int index) {
        var mapped = MountedTowerWoodModel.remap(quad, index);
        if (face.getAxis().isHorizontal() && index >= 48) {
            int[] vertices = mapped.getVertices();
            int stride = vertices.length / 4;
            for (int i = 1; i < vertices.length; i += stride)
                vertices[i] = Float.floatToRawIntBits(Float.intBitsToFloat(vertices[i]) - 1F);
        }
        return mapped;
    }

    private static boolean hanging(BakedQuad quad) {
        int[] vertices = quad.getVertices();
        int stride = vertices.length / 4;
        for (int i = 0; i < 4; i++) if (Float.intBitsToFloat(vertices[i * stride + 1]) < 0) return true;
        return false;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return getQuads(state, side, random, ModelData.EMPTY, null);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        var block = state.getBlock();
        var below = level.getBlockState(pos.below());
        return ModelData.of(
                CAP,
                new Cap(
                        ConnectedTexture47.index(level, pos, Direction.UP, s -> s.is(block)),
                        ConnectedTexture47.index(level, pos, Direction.DOWN, s -> s.is(block)),
                        !below.isAir() ? 0 : level.getBlockState(pos.below(2)).isAir() ? 2 : 1,
                        state.getSeed(pos)));
    }

    @Override
    public List<BakedQuad> getQuads(
            BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        if (side == null) return List.of();
        var cap = data.get(CAP);
        if (cap == null) cap = SINGLE;
        var quads = tiles.get(side);
        if (side.getAxis().isVertical()) {
            return quads.get(side == Direction.UP ? cap.top() : cap.bottom());
        }
        int hash = Long.hashCode(cap.seed()) + side.ordinal() * 0x9e3779b9;
        hash = (hash ^ (hash >>> 16)) * 0x45d9f3b;
        hash ^= hash >>> 16;
        // 侧面只在同一张循环底纹与其红斑版本之间选择，四边像素相同。
        int wall = (hash & 0x1f00) == 0 ? 1 : 0;
        if (cap.clearance() == 0) return quads.get(wall);
        int fringe = 32 + ((hash >>> 4) & 15);
        var result = new java.util.ArrayList<BakedQuad>(5);
        result.addAll(quads.get(wall));
        result.addAll(quads.get(fringe));
        if (cap.clearance() == 2) result.addAll(quads.get(fringe + 16));
        return result;
    }
}
