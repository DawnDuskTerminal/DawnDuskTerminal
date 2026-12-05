package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.resources.ResourceLocation;

/**
 * Bedrock 模型三类资源的路径约定：几何 {@code geo/<名字>.geo.json}、
 * 动画 {@code animations/<名字>.animation.json}、贴图 {@code textures/entity/<名字>.png}。
 *
 * <p>目录与后缀只在这里写一次。名字由各自的渲染器给：与内容类的 {@code ID} 相同时直接引它，
 * 不同时（比如共用素材、借用别处的贴图）才另写常量
 */
public final class YsmAssets {
    private static final String GEO_DIR = "geo/";
    private static final String GEO_SUFFIX = ".geo.json";
    private static final String ANIMATION_DIR = "animations/";
    private static final String ANIMATION_SUFFIX = ".animation.json";
    private static final String TEXTURE_DIR = "textures/";
    private static final String ENTITY_TEXTURE_DIR = TEXTURE_DIR + "entity/";
    private static final String TEXTURE_SUFFIX = ".png";

    /** 几何：{@code geo/<名字>.geo.json} */
    public static ResourceLocation geometry(String name) {
        return DawnDuskTerminal.id(GEO_DIR + name + GEO_SUFFIX);
    }

    /** 动画：{@code animations/<名字>.animation.json} */
    public static ResourceLocation animation(String name) {
        return DawnDuskTerminal.id(ANIMATION_DIR + name + ANIMATION_SUFFIX);
    }

    /** 实体贴图：{@code textures/entity/<名字>.png} */
    public static ResourceLocation texture(String name) {
        return DawnDuskTerminal.id(ENTITY_TEXTURE_DIR + name + TEXTURE_SUFFIX);
    }

    /** 借用别处的贴图：{@code textures/<路径>.png}，路径含子目录，不含 {@code .png} */
    public static ResourceLocation textureAt(String path) {
        return DawnDuskTerminal.id(TEXTURE_DIR + path + TEXTURE_SUFFIX);
    }

    private YsmAssets() {}
}
