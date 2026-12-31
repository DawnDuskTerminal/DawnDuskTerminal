package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.geckolib3.core.processor.IBone;
import com.dawnduskterminal.geckolib3.model.provider.data.EntityModelData;
import org.jetbrains.annotations.Nullable;

/** 生物的视线偏移只参与最终渲染，下一次骨骼求值仍从动画姿势开始。 */
final class YsmHeadTracking {
    @Nullable
    private IBone head;

    // 保存叠加视线前的动画角度，下一帧求值前先恢复，避免视线偏转逐帧累积。
    private float animatedPitch;
    private float animatedYaw;

    void restore() {
        if (head != null) {
            head.setRotationX(animatedPitch);
            head.setRotationY(animatedYaw);
            head = null;
        }
    }

    void apply(IBone bone, EntityModelData data) {
        head = bone;
        animatedPitch = bone.getRotationX();
        animatedYaw = bone.getRotationY();
        bone.setRotationX(animatedPitch + (float) Math.toRadians(data.headPitch));
        bone.setRotationY(animatedYaw + (float) Math.toRadians(data.netHeadYaw));
    }
}
