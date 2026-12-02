package com.dawnduskterminal.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.logging.LogUtils;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;

/** 保留方块纹理图集在异常开始时的画面。 */
final class FrozenBlockAtlas extends AbstractTexture {
    static final ResourceLocation ID = DawnDuskTerminal.id("textures/internal/frozen_block_atlas");
    private static final Logger LOGGER = LogUtils.getLogger();

    private FrozenBlockAtlas() {}

    @Nullable
    static FrozenBlockAtlas capture(TextureAtlas source) {
        int texture = GlStateManager._getInteger(GL11.GL_TEXTURE_BINDING_2D);
        int readFramebuffer = GlStateManager._getInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int framebuffer = GlStateManager.glGenFramebuffers();
        FrozenBlockAtlas snapshot = new FrozenBlockAtlas();
        boolean copied = false;
        try {
            source.bind();
            int width = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            int height = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (width <= 0 || height <= 0) {
                return null;
            }
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, framebuffer);
            GlStateManager._glFramebufferTexture2D(
                    GL30.GL_READ_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, source.getId(), 0);
            if (GlStateManager.glCheckFramebufferStatus(GL30.GL_READ_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
                LOGGER.warn("Could not capture the block atlas for the chasm effect");
                return null;
            }

            TextureUtil.prepareImage(snapshot.getId(), width, height);
            snapshot.setFilter(false, false);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            GlStateManager._glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, width, height);
            copied = true;
            return snapshot;
        } finally {
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
            GlStateManager._glDeleteFramebuffers(framebuffer);
            GlStateManager._bindTexture(texture);
            if (!copied) {
                snapshot.releaseId();
            }
        }
    }

    @Override
    public void load(ResourceManager resourceManager) {
        // 纹理来自图集快照。资源重载后，本次异常仍使用这份画面。
    }
}
