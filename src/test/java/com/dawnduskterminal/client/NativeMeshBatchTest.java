package com.dawnduskterminal.client;

import com.dawnduskterminal.client.animation.YsmAnimatable;
import com.dawnduskterminal.client.animation.YsmEntityRenderer;
import com.dawnduskterminal.client.animation.YsmPacks;
import com.dawnduskterminal.geckolib3.geo.IGeoRenderer;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoBone;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.geo.raw.pojo.Converter;
import com.dawnduskterminal.geckolib3.geo.raw.tree.RawGeometryTree;
import com.dawnduskterminal.geckolib3.geo.render.GeoBuilder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.neoforged.fml.loading.FMLPaths;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** 在独立进程中逐顶点比较实际 JNI 批次与 Java 渲染器，最后验证提交失败时的回退。 */
public final class NativeMeshBatchTest implements IGeoRenderer<Object> {
    private static final int LIGHT = 0x00B00070;
    private static final int OVERLAY = 0x000A0003;
    private static final int COLOR = 0xCC336699;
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
            checkInputs(previous, mesh);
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
        checkFallback(model);
    }

    private static void checkFallback(AnimatedGeoModel model) {
        var expected = new Sink();
        var reference = new NativeMeshBatchTest();
        for (var root : model.topLevelBones()) {
            reference.renderRecursively(root, new PoseStack(), expected, LIGHT, OVERLAY, 0.2f, 0.4f, 0.6f, 0.8f);
        }
        var renderer = new FailingRenderer(model.topLevelBones().getFirst());
        for (int frame = 1; frame <= 2; frame++) {
            var actual = new Sink();
            var pose = new PoseStack();
            renderer.render(model, null, 0, null, pose, null, actual, LIGHT, OVERLAY, 0.2f, 0.4f, 0.6f, 0.8f);
            if (renderer.passes != frame + 1 || NativeMesh.isAvailable()) {
                throw new AssertionError("Fallback frame " + frame + ": " + NativeMesh.failureDescription());
            }
            compareVertices(expected, actual, "fallback frame " + frame);
        }
    }

    private static final class FailingRenderer extends YsmEntityRenderer<Mob, YsmAnimatable<Mob>> {
        private final AnimatedGeoBone root;
        private int passes;

        FailingRenderer(AnimatedGeoBone root) {
            super(context(), entity -> null);
            this.root = root;
        }

        private static EntityRendererProvider.Context context() {
            var models = new EntityModelSet() {
                @Override
                public ModelPart bakeLayer(ModelLayerLocation layer) {
                    return HumanoidModel.createMesh(CubeDeformation.NONE, 0)
                            .getRoot()
                            .bake(64, 64);
                }
            };
            return new EntityRendererProvider.Context(null, null, null, null, null, models, null);
        }

        @Override
        public float getWidthScale(Mob entity) {
            return 1;
        }

        @Override
        public float getHeightScale(Mob entity) {
            return 1;
        }

        @Override
        public void renderRecursively(
                AnimatedGeoBone bone,
                PoseStack poseStack,
                VertexConsumer buffer,
                int packedLight,
                int packedOverlay,
                float red,
                float green,
                float blue,
                float alpha) {
            super.renderRecursively(bone, poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
            if (bone == root && ++passes == 1) {
                if (!NativeMesh.isAvailable() || !((Sink) buffer).vertices.isEmpty()) {
                    throw new AssertionError("Expected an unsubmitted native batch");
                }
                YsmPacks.invalidate();
            }
        }
    }

    private final NativeMeshBatch batch = new NativeMeshBatch();

    private static void checkInputs(NativeGeoMesh closed, NativeGeoMesh mesh) throws ReflectiveOperationException {
        for (String name : List.of("matrixBuffer", "normalBuffer", "pieceIdBuffer")) {
            var field = NativeMeshBatch.class.getDeclaredField(name);
            field.setAccessible(true);
            var batch = new NativeMeshBatch();
            if (field.get(batch) != null) {
                throw new AssertionError("Premature allocation: " + name);
            }
            batch.flush(null);
            batch.discard();
            try {
                batch.begin(closed);
                throw new AssertionError("Accepted a closed mesh");
            } catch (NativeMesh.NativeMeshException error) {
                if (error.code() != NativeMesh.ERROR_INVALID_HANDLE || batch.isActive() || field.get(batch) != null) {
                    throw new AssertionError(error);
                }
            }
            batch.begin(mesh);
            if (!(field.get(batch) instanceof ByteBuffer input) || !input.isDirect()) {
                throw new AssertionError("Missing direct input: " + name);
            }
            batch.end();
            batch.flush(null);
            batch.begin(mesh);
            if (field.get(batch) != input) {
                throw new AssertionError("Reallocated input: " + name);
            }
            batch.discard();
        }
    }

    private void compare(AnimatedGeoModel model, NativeGeoMesh mesh, PoseStack pose, String input) {
        var expected = new Sink();
        var actual = new Sink();
        batch.begin(mesh);
        for (var bone : model.bones().values()) {
            renderCubesOfBone(bone, pose, expected, LIGHT, OVERLAY, 0.2f, 0.4f, 0.6f, 0.8f);
            if (bone.isHidden() || bone.cubesAreHidden()) {
                continue;
            }
            var cubes = bone.geoBone().cubes();
            for (int i = 0; i < cubes.getCubeCount(); i++) {
                if (!batch.add(cubes, i, pose, actual, LIGHT, OVERLAY, COLOR)) {
                    throw new AssertionError("Missing cube " + i);
                }
            }
        }
        batch.end();
        batch.flush(actual);
        // 隐藏父骨骼的 24 个顶点仍占用输出区间，子骨骼包含五个完整立方体和一个单面立方体。
        if (mesh.vertexCount() != 148) {
            throw new AssertionError("Unexpected vertex count: " + input);
        }
        compareVertices(expected, actual, input);
    }

    private static void compareVertices(Sink expected, Sink actual, String input) {
        if (expected.vertices.size() != 124 || actual.vertices.size() != 124) {
            throw new AssertionError("Unexpected vertex count: " + input);
        }
        for (int i = 0; i < expected.vertices.size(); i++) {
            var a = expected.vertices.get(i);
            var b = actual.vertices.get(i);
            boolean defined = a.normal.isFinite() && a.normal.lengthSquared() > 0;
            if (!b.position.isFinite()
                    || a.position.distance(b.position) > 2e-6f
                    || a.color != COLOR
                    || a.light != LIGHT
                    || a.overlay != OVERLAY
                    || a.color != b.color
                    || a.light != b.light
                    || a.overlay != b.overlay
                    || a.u != b.u
                    || a.v != b.v
                    || !b.normal.isFinite()
                    || Math.abs(b.normal.length() - 1) > 1e-4f
                    || (defined && a.normal.distance(b.normal) > 1e-4f)) {
                throw new AssertionError(input + ", vertex " + i + ": expected " + a + ", got " + b);
            }
        }
    }

    private record Vertex(Vector3f position, float u, float v, Vector3f normal, int color, int light, int overlay) {}

    private static final class Sink implements VertexConsumer {
        final List<Vertex> vertices = new ArrayList<>();
        private Vector3f position;
        private float u;
        private float v;
        private int color;
        private int light;
        private int overlay;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            position = new Vector3f(x, y, z);
            color = light = overlay = 0;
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
            vertices.add(new Vertex(position, u, v, new Vector3f(x, y, z), color, light, overlay));
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            color = alpha << 24 | red << 16 | green << 8 | blue;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            overlay = v << 16 | u;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            light = v << 16 | u;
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
