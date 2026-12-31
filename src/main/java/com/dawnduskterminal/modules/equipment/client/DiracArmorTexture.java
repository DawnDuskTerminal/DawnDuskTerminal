package com.dawnduskterminal.modules.equipment.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.registry.ArmorMaterialRegistry;
import com.google.gson.JsonParseException;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.Codec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.Tickable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.FastColor;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

import java.io.IOException;

/** 在原版护甲材质指定的路径上更新像素，模型、纹饰和附魔光效仍由原版渲染。 */
public final class DiracArmorTexture extends DynamicTexture implements Tickable {
    private static final MetadataSectionType<Integer> FRAME_TICKS = MetadataSectionType.fromCodec(
            DawnDuskTerminal.MOD_ID + ":dirac",
            Codec.intRange(1, 200).fieldOf("frametime").codec());

    // 每帧均从原始像素计算颜色，避免上一帧的变色结果累积到下一帧。
    private final int[] base;
    private final int frameTicks;
    private int ticks;
    private int frame;

    private DiracArmorTexture(int[] base, int frameTicks) {
        super(64, 32, false);
        this.base = base;
        this.frameTicks = frameTicks;
        updateFrame();
    }

    public static void register(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            var layer = ArmorMaterialRegistry.DIRAC.value().layers().getFirst();
            var textures = Minecraft.getInstance().getTextureManager();
            reload(resources, textures, layer.texture(false));
            reload(resources, textures, layer.texture(true));
        });
    }

    private static void reload(ResourceManager resources, TextureManager textures, ResourceLocation path) {
        if (textures.getTexture(path, null) instanceof DiracArmorTexture) {
            textures.release(path);
        }
        try {
            var source = resources.getResourceOrThrow(path);
            // 资源包可以直接用静态图替换任意一层，只有显式声明动画的贴图才参与计算。
            var interval = source.metadata().getSection(FRAME_TICKS);
            if (interval.isEmpty()) return;
            try (var stream = source.open();
                    var image = NativeImage.read(stream)) {
                if (image.getWidth() != 64 || image.getHeight() != 32) return;
                textures.register(path, new DiracArmorTexture(image.getPixelsRGBA(), interval.get()));
            }
        } catch (IOException | JsonParseException error) {
            DawnDuskTerminal.LOGGER.warn("无法读取狄拉克护甲动画 {}，将使用静态贴图。", path, error);
        }
    }

    @Override
    public void tick() {
        if (++ticks < frameTicks) return;
        ticks = 0;
        frame = (frame + 1) % DiracFlow.FRAMES;
        updateFrame();
    }

    private void updateFrame() {
        var pixels = getPixels();
        if (pixels == null) return;
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 64; x++) {
                // NativeImage 使用 ABGR，交换红蓝通道即可与 ARGB 相互转换。
                int argb = FastColor.ABGR32.fromArgb32(base[y * 64 + x]);
                int color = DiracFlow.pixel(x, y, argb, frame);
                pixels.setPixelRGBA(x, y, FastColor.ABGR32.fromArgb32(color));
            }
        }
        upload();
    }
}
