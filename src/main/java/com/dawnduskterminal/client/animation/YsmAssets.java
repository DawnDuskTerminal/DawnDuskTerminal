package com.dawnduskterminal.client.animation;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.resources.ResourceLocation;

/** 普通贴图的路径助手；模型包资源由各实体的 YSM 绑定指定。 */
public final class YsmAssets {
    private static final String TEXTURE_DIR = "textures/";
    private static final String ENTITY_TEXTURE_DIR = TEXTURE_DIR + "entity/";
    private static final String TEXTURE_SUFFIX = ".png";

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
