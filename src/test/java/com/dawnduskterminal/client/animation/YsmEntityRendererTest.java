package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.geckolib3.core.event.predicate.AnimationEvent;
import com.dawnduskterminal.geckolib3.file.AnimationFile;
import com.dawnduskterminal.geckolib3.resource.GeckoLibCache;
import com.dawnduskterminal.geckolib3.util.json.JsonAnimationUtils;
import com.dawnduskterminal.modules.ysm.StringYsm;
import com.dawnduskterminal.modules.ysm.TowerGhastYsm;
import com.dawnduskterminal.modules.ysm.YsmModel;
import com.google.gson.JsonParser;
import net.minecraft.world.entity.Entity;

import java.nio.file.Files;
import java.nio.file.Path;

public final class YsmEntityRendererTest {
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
