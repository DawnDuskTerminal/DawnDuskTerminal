package com.dawnduskterminal.modules.creature.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;
import org.joml.Vector3f;

/** 原版人形四肢是长方体。沿肘或膝切分侧面并插值纹理坐标，切口共用两段变换的中点。 */
final class HumanoidLimbVertices extends VertexConsumerWrapper {
    private final PoseStack.Pose upper;
    private final PoseStack.Pose lower;
    private final float joint;
    private final Vector3f[] quad = {new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f()};
    private final float[] u = new float[4];
    private final float[] v = new float[4];
    private final Vector3f position = new Vector3f();
    private final Vector3f other = new Vector3f();
    private final Vector3f normal = new Vector3f();
    private int count;

    HumanoidLimbVertices(VertexConsumer parent, PoseStack.Pose upper, PoseStack.Pose lower, float joint) {
        super(parent);
        this.upper = upper;
        this.lower = lower;
        this.joint = joint;
    }

    @Override
    public void addVertex(
            float x,
            float y,
            float z,
            int color,
            float s,
            float t,
            int overlay,
            int light,
            float nx,
            float ny,
            float nz) {
        quad[count].set(x, y, z);
        u[count] = s;
        v[count] = t;
        if (++count != 4) return;
        count = 0;
        boolean above = false;
        boolean below = false;
        for (var vertex : quad) {
            above |= vertex.y < joint;
            below |= vertex.y > joint;
        }
        if (above) emit(upper, color, overlay, light, nx, ny, nz);
        if (below) emit(lower, color, overlay, light, nx, ny, nz);
    }

    private void emit(PoseStack.Pose pose, int color, int overlay, int light, float nx, float ny, float nz) {
        pose.transformNormal(nx, ny, nz, normal);
        for (int i = 0; i < 4; i++) {
            var vertex = quad[i];
            float s = u[i];
            float t = v[i];
            if (pose == upper ? vertex.y > joint : vertex.y < joint) {
                int j = (i + 1) % 4;
                if (quad[j].y == vertex.y) j = (i + 3) % 4;
                float ratio = (joint - vertex.y) / (quad[j].y - vertex.y);
                s += ratio * (u[j] - s);
                t += ratio * (v[j] - t);
                upper.pose().transformPosition(vertex.x, joint, vertex.z, position);
                lower.pose().transformPosition(vertex.x, joint, vertex.z, other);
                position.lerp(other, 0.5f);
            } else {
                pose.pose().transformPosition(vertex, position);
            }
            parent.addVertex(
                    position.x, position.y, position.z, color, s, t, overlay, light, normal.x, normal.y, normal.z);
        }
    }
}
