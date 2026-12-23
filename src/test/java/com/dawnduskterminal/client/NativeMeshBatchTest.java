package com.dawnduskterminal.client;

import com.dawnduskterminal.client.animation.YsmPacks;
import com.dawnduskterminal.geckolib3.geo.IGeoRenderer;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Converter;
import com.dawnduskterminal.geckolib3.geo.raw.tree.RawGeometryTree;
import com.dawnduskterminal.geckolib3.geo.render.GeoBuilder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** 在独立进程中逐顶点比较实际 JNI 批次与 Java 渲染器，不允许回退。 */
public final class NativeMeshBatchTest implements IGeoRenderer<Object> {
    private static final String GEOMETRY = """
            {"format_version":"1.12.0","minecraft:geometry":[{
              "description":{"identifier":"geometry.normals","texture_width":64,"texture_height":64},
              "bones":[
                {"name":"hidden","pivot":[0,0,0],"cubes":[{"origin":[0,0,0],"size":[1,2,3],"uv":[0,0]}]},
                {"name":"visible","parent":"hidden","pivot":[0,0,0],"cubes":[
                  {"origin":[1,2,3],"size":[3,4,5],"uv":[0,0]},
                  {"origin":[1,2,3],"size":[0,4,5],"uv":[0,0]},
                  {"origin":[1,2,3],"size":[3,0,5],"uv":[0,0]},
                  {"origin":[1,2,3],"size":[3,4,0],"uv":[0,0],"mirror":true,"pivot":[1,2,3],"rotation":[27,-37,15]},
                  {"origin":[1,2,3],"size":[0,0,5],"uv":[0,0]},
                  {"origin":[1,2,3],"size":[3,4,5],"mirror":true,"uv":{"east":{"uv":[1,2],"uv_size":[3,4]}}}
                ]}
              ]
            }]}
            """;

    public static void main(String[] args) throws Exception {
        FMLPaths.loadAbsolutePaths(Files.createTempDirectory("native-mesh-test"));
        RenderSystem.initRenderThread();
        if (!NativeMesh.isAvailable()) {
            throw new AssertionError(NativeMesh.failureDescription());
        }
        var raw = RawGeometryTree.parseHierarchy(Converter.fromJsonString(GEOMETRY));
        var model = new AnimatedGeoModel(GeoBuilder.getGeoBuilder().constructGeoModel(raw));
        model.bones().get("hidden").setCubesHidden(true);
        var previous = YsmPacks.buildNativeMesh(model.geoModel());
        var offscreen = YsmPacks.buildNativeMesh(model.geoModel());
        CompletableFuture.runAsync(() -> {
                    try {
                        YsmPacks.invalidate();
                        throw new AssertionError("Background reload closed render-thread meshes");
                    } catch (IllegalStateException expected) {
                        if (previous.handle() == 0 || offscreen.handle() == 0) {
                            throw new AssertionError("Thread check ran after mesh destruction");
                        }
                    }
                })
                .join();
        YsmPacks.invalidate();
        if (previous.handle() != 0 || offscreen.handle() != 0) {
            throw new AssertionError("Reload retained an offscreen YSM mesh");
        }
        var mesh = YsmPacks.buildNativeMesh(model.geoModel());
        previous.close();
        try {
            var test = new NativeMeshBatchTest();
            for (float z : new float[] {0, -2.5f}) {
                RenderSystem.getModelViewMatrix().identity().translate(0, 0, z);
                for (float x : new float[] {1, -1, 0.5f, -0.5f, 1e-4f, 1e-12f, 0}) {
                    var pose = new PoseStack();
                    pose.mulPose(new Quaternionf().rotateZYX(0.47f, -0.67f, 0.28f));
                    pose.scale(x, x == -0.5f ? -1.7f : 1.7f, 2.3f);
                    test.compare(model, mesh, pose, "m32=" + z + ", x=" + x);
                }
                var pose = new PoseStack();
                pose.last().normal().rotateX(0.93f);
                test.compare(model, mesh, pose, "m32=" + z + ", rotated normal");
                pose.last().normal().m00(Float.NaN);
                test.compare(model, mesh, pose, "m32=" + z + ", invalid normal");
            }
        } finally {
            YsmPacks.invalidate();
        }
        if (mesh.handle() != 0) {
            throw new AssertionError("Second generation not released");
        }
    }

    private final NativeMeshBatch batch = new NativeMeshBatch();

    private void compare(AnimatedGeoModel model, NativeGeoMesh mesh, PoseStack pose, String input) {
        var expected = new Sink();
        var actual = new Sink();
        batch.begin(mesh);
        for (var bone : model.bones().values()) {
            renderCubesOfBone(bone, pose, expected, 0, 0, 1, 1, 1, 1);
            if (bone.isHidden() || bone.cubesAreHidden()) {
                continue;
            }
            var cubes = bone.geoBone().cubes();
            for (int i = 0; i < cubes.getCubeCount(); i++) {
                if (!batch.add(cubes, i, pose, actual, 0, 0, -1)) {
                    throw new AssertionError("Missing cube " + i);
                }
            }
        }
        batch.end();
        batch.flush(actual);
        // 隐藏父骨骼的 24 个顶点仍占用输出区间，子骨骼包含五个完整立方体和一个单面立方体。
        if (mesh.vertexCount() != 148 || expected.vertices.size() != 124 || actual.vertices.size() != 124) {
            throw new AssertionError("Unexpected vertex count: " + input);
        }
        for (int i = 0; i < expected.vertices.size(); i++) {
            var a = expected.vertices.get(i);
            var b = actual.vertices.get(i);
            boolean defined = a.normal.isFinite() && a.normal.lengthSquared() > 0;
            if (!b.position.isFinite()
                    || a.position.distance(b.position) > 2e-6f
                    || a.u != b.u
                    || a.v != b.v
                    || !b.normal.isFinite()
                    || Math.abs(b.normal.length() - 1) > 1e-4f
                    || (defined && a.normal.distance(b.normal) > 1e-4f)) {
                throw new AssertionError(input + ", vertex " + i + ": expected " + a + ", got " + b);
            }
        }
    }

    private record Vertex(Vector3f position, float u, float v, Vector3f normal) {}

    private static final class Sink implements VertexConsumer {
        final List<Vertex> vertices = new ArrayList<>();
        private Vector3f position;
        private float u;
        private float v;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            position = new Vector3f(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.u = u;
            this.v = v;
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            vertices.add(new Vertex(position, u, v, new Vector3f(x, y, z)));
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }
    }

    @Override
    public MultiBufferSource getCurrentRTB() {
        throw new AssertionError();
    }

    @Override
    public ResourceLocation getTextureLocation(Object object) {
        throw new AssertionError();
    }
}
