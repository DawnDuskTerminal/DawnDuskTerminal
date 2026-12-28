package com.dawnduskterminal.modules.portal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.FaceInfo;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.Direction;

/** 在局部坐标原点绘制罐内物体。侧面的纹理随液面裁切。 */
public final class CanocanContents {
    private static final Direction[] FACES = Direction.values();

    private CanocanContents() {}

    public static int light(int packed, int emission) {
        return LightTexture.pack(Math.max(LightTexture.block(packed), emission), LightTexture.sky(packed));
    }

    public static void draw(
            PoseStack.Pose pose, VertexConsumer out, float width, float height, int color, int light, int overlay) {
        float radius = width / 2;
        float halfHeight = height / 2;
        for (Direction normal : FACES) {
            FaceInfo face = FaceInfo.fromFacing(normal);
            float topV = normal.getAxis().isVertical() ? 0 : 1 - height / width;
            for (int i = 0; i < 4; i++) {
                var corner = face.getVertexInfo(i);
                float x = corner.xFace == FaceInfo.Constants.MIN_X ? -radius : radius;
                float y = corner.yFace == FaceInfo.Constants.MIN_Y ? -halfHeight : halfHeight;
                float z = corner.zFace == FaceInfo.Constants.MIN_Z ? -radius : radius;
                out.addVertex(pose, x, y, z)
                        .setColor(color)
                        .setUv(i < 2 ? 0 : 1, i == 0 || i == 3 ? topV : 1)
                        .setOverlay(overlay)
                        .setLight(light)
                        .setNormal(pose, normal.getStepX(), normal.getStepY(), normal.getStepZ());
            }
        }
    }
}
