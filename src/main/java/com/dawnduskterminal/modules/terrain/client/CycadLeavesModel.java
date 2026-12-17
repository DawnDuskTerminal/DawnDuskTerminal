package com.dawnduskterminal.modules.terrain.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public final class CycadLeavesModel extends BakedModelWrapper<BakedModel> {
    private final List<List<BakedQuad>> crowns = new ArrayList<>();

    public CycadLeavesModel(BakedModel original) {
        super(original);
        var random = RandomSource.create(743564L);
        var sprite = original.getParticleIcon(ModelData.EMPTY);
        for (int i = 0; i < 32; i++) {
            var quads = new ArrayList<>(original.getQuads(null, null, random, ModelData.EMPTY, null));
            for (int layer = 0; layer < 3; layer++) {
                int count = 2 + layer + random.nextInt(3);
                float start = random.nextFloat() * 360;
                for (int n = 0; n < count; n++) {
                    float yaw = start + 360F * n / count + random.nextFloat() * 24 - 12;
                    float pitch = 57 - layer * 22 + random.nextFloat() * 16 - 8;
                    frond(quads, sprite, yaw, pitch);
                }
            }
            crowns.add(List.copyOf(quads));
        }
    }

    private static void frond(List<BakedQuad> quads, TextureAtlasSprite sprite, float yaw, float pitch) {
        float angle = (float) Math.toRadians(yaw);
        Vector3f center = new Vector3f(0.5F, 0.375F, 0.5F);
        Vector3f half = new Vector3f(0.5F, 0, 0).rotateY(angle);
        // 每段对应 16×12 像素，四段沿叶轴首尾相接。
        for (int segment = 0; segment < 4; segment++) {
            float bend = (float) Math.toRadians(pitch - segment * segment * 4);
            var end = new Vector3f(0, (float) Math.sin(bend), (float) Math.cos(bend))
                    .rotateY(angle)
                    .mul(0.75F)
                    .add(center);
            Vector3f[] corners = {
                new Vector3f(center).sub(half),
                new Vector3f(end).sub(half),
                new Vector3f(end).add(half),
                new Vector3f(center).add(half)
            };
            for (int side = 0; side < 2; side++) {
                int stride = DefaultVertexFormat.BLOCK.getVertexSize() / 4;
                int[] vertices = new int[4 * stride];
                var normal = new Vector3f(end).sub(center).cross(half).normalize();
                if (side == 1) normal.negate();
                for (int v = 0; v < 4; v++) {
                    int k = side == 0 ? v : 3 - v;
                    int index = v * stride;
                    var point = corners[k];
                    vertices[index] = Float.floatToRawIntBits(point.x);
                    vertices[index + 1] = Float.floatToRawIntBits(point.y);
                    vertices[index + 2] = Float.floatToRawIntBits(point.z);
                    vertices[index + 3] = -1;
                    vertices[index + 4] = Float.floatToRawIntBits(sprite.getU(k < 2 ? 0F : 1F));
                    vertices[index + 5] =
                            Float.floatToRawIntBits(sprite.getV(1 - (segment + (k == 1 || k == 2 ? 1 : 0)) / 4F));
                    vertices[index + 7] = (Math.round(normal.x * 127) & 255)
                            | ((Math.round(normal.y * 127) & 255) << 8)
                            | ((Math.round(normal.z * 127) & 255) << 16);
                }
                quads.add(
                        new BakedQuad(vertices, -1, Direction.getNearest(normal.x, normal.y, normal.z), sprite, true));
            }
            center = end;
        }
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        return side == null ? crowns.get(random.nextInt(crowns.size())) : List.of();
    }

    @Override
    public List<BakedQuad> getQuads(
            BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        return getQuads(state, side, random);
    }
}
