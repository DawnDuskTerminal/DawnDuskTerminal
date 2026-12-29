package com.dawnduskterminal.modules.ysm;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 双端共用的资源键。动画列表按同名片段的优先级排列，不含客户端的解析结果。 */
public record YsmModel(
        ResourceLocation id,
        ResourceLocation geometry,
        ResourceLocation texture,
        List<ResourceLocation> animations,
        float scale,
        Lighting lighting,
        List<String> hiddenBones) {
    public enum Lighting {
        NORMAL,
        FULL_BRIGHT,
        FLUID_STRIP
    }

    static ResourceLocation file(String id, String path) {
        return DawnDuskTerminal.id("ysm/" + id + "/" + path);
    }

    static ResourceLocation animation(String id, String name) {
        return file(id, "animations/" + name + ".animation.json");
    }

    static ResourceLocation texture(String id, String name) {
        return file(id, "textures/" + name + ".png");
    }

    YsmModel(
            String id,
            String variant,
            ResourceLocation texture,
            List<ResourceLocation> animations,
            float scale,
            Lighting lighting,
            String... hiddenBones) {
        this(
                DawnDuskTerminal.id(id),
                file(id, "models/" + variant + ".json"),
                texture,
                animations,
                scale,
                lighting,
                List.of(hiddenBones));
    }

    YsmModel(String id, Lighting lighting, String... hiddenBones) {
        this(id, "main", texture(id, "main"), List.of(animation(id, "main")), 1, lighting, hiddenBones);
    }

    /** 延迟建立索引，以免从任一实体首先加载绑定时发生静态初始化循环。 */
    private static final class Defaults {
        static final Map<ResourceLocation, YsmModel> BY_ID = List.of(
                        ForestRangerYsm.MAIN,
                        GoblinKnightYsm.MAIN,
                        GhastEliteYsm.MAIN,
                        GhastFruityYsm.MAIN,
                        GhasbigailYsm.MAIN,
                        GhayelliupiterYsm.MAIN,
                        TowerGhastYsm.MAIN,
                        TestGhast592Ysm.MAIN,
                        StringYsm.MAIN,
                        VirtualImageYsm.MAIN,
                        Experiment057BladeYsm.MAIN,
                        ExpowheelYsm.MAIN)
                .stream()
                .collect(Collectors.toUnmodifiableMap(YsmModel::id, Function.identity()));
    }

    @Nullable
    public static YsmModel builtIn(ResourceLocation id) {
        return Defaults.BY_ID.get(id);
    }
}
