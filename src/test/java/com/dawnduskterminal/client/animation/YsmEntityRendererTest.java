package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.file.AnimationFile;
import com.dawnduskterminal.geckolib3.geo.animated.AnimatedGeoModel;
import com.dawnduskterminal.geckolib3.resource.GeckoLibCache;
import com.dawnduskterminal.geckolib3.util.json.JsonAnimationUtils;
import com.dawnduskterminal.modules.creature.virtualimage.client.VirtualImageRenderer;
import com.dawnduskterminal.modules.ysm.StringYsm;
import com.dawnduskterminal.modules.ysm.TowerGhastYsm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.Entity;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class YsmEntityRendererTest {
    public static void checkLayers(AnimatedGeoModel model) {
        var arm = model.bones().get("left_arm");
        var armor = model.bones().get("armor_left_arm");
        var body = model.bones().get("body");
        var failure = new RuntimeException();
        for (boolean second : new boolean[] {false, true}) {
            arm.setRotationX(0.25F);
            try {
                VirtualImageRenderer.renderLayers(model, 1.0F, opacity -> {
                    if ((opacity < 1.0F) == second) throw failure;
                });
                throw new AssertionError("虚像未绘制指定层。");
            } catch (RuntimeException e) {
                if (e != failure) throw e;
            }
            if (arm.getRotationX() != 0.25F || body.cubesAreHidden() || !armor.isHidden())
                throw new AssertionError("虚像绘制中断后未恢复左臂姿态或图层可见性。");
        }
        var hand = List.of(arm, armor);
        for (var bone : hand) {
            for (int axis = 0; axis < 3; axis++) {
                bone.setScale(axis == 0 ? 0 : 1, axis == 1 ? 0 : 1, axis == 2 ? 0 : 1);
                var plane = new PoseStack();
                if (!YsmEntityRenderer.prepareHeldItemPose(plane, hand)) throw new AssertionError("仅有一个轴缩放为零时，持物仍应可见。");
                if (!plane.last().pose().isFinite() || !plane.last().normal().isFinite())
                    throw new AssertionError("单轴缩放为零时，持物姿态或法线矩阵含有非有限值。");
            }
            bone.setScale(0, 0, 1);
            var stack = new PoseStack();
            if (YsmEntityRenderer.prepareHeldItemPose(stack, hand)
                    || !stack.last().normal().isFinite()) {
                throw new AssertionError("骨骼退化为线时不得绘制持物或破坏法线矩阵。");
            }
            bone.setScale(1, 1, 1);
        }
    }

    public static void checkDeathRotation() throws Exception {
        var tower = animation(TowerGhastYsm.MAIN);
        var ring = animation(StringYsm.MAIN);
        for (boolean suppressDefault : new boolean[] {false, true}) {
            if (YsmEntityRenderer.suppressDeathRotation(suppressDefault, null, true) != suppressDefault)
                throw new AssertionError("默认模型的倒地规则发生变化。");
            if (!YsmEntityRenderer.suppressDeathRotation(suppressDefault, tower, true))
                throw new AssertionError("覆盖模型的死亡动作与原版倒地旋转叠加。");
            if (YsmEntityRenderer.suppressDeathRotation(suppressDefault, tower, false)
                    || YsmEntityRenderer.suppressDeathRotation(suppressDefault, ring, true))
                throw new AssertionError("未选择死亡片段时不应抑制原版倒地旋转。");
        }
    }

    private static YsmAnimatable<Entity> animation(YsmModel binding) throws Exception {
        var file = binding.animations().getFirst();
        var path = Path.of("src/main/resources/assets/dawnduskterminal").resolve(file.getPath());
        var json = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
        var cache = GeckoLibCache.getInstance();
        var clips = new AnimationFile();
        for (var clip : JsonAnimationUtils.getAnimations(json)) {
            clips.putAnimation(clip.getKey(), JsonAnimationUtils.deserializeJsonToAnimation(clip, cache.parser));
        }
        cache.getAnimations().put(file, clips);
        return new YsmAnimatable<>(null, binding.geometry(), file, binding.texture()) {
            @Override
            protected String mainClip(AnimationEvent<YsmAnimatable<Entity>> event) {
                return null;
            }
        };
    }
}
