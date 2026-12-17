package com.dawnduskterminal.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.world.ChronoRain;
import com.dawnduskterminal.world.ChronoSnowPalette;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * 晨昏线按贴图分批绘制降水。各批共用同一顶点缓冲区，须逐批上传。
 * 同一列使用固定种子选择雪片贴图。
 */
public final class ChronoWeatherRenderer {
    /** 与原版一致的 32×32 降水偏移表 */
    private static final float[] RAIN_SIZE_X = new float[1024];

    private static final float[] RAIN_SIZE_Z = new float[1024];

    static {
        for (int i = 0; i < 32; i++) {
            for (int j = 0; j < 32; j++) {
                float f = j - 16;
                float f1 = i - 16;
                float f2 = Mth.sqrt(f * f + f1 * f1);
                RAIN_SIZE_X[i << 5 | j] = -f1 / f2;
                RAIN_SIZE_Z[i << 5 | j] = f / f2;
            }
        }
    }

    /** 贴图是否齐全，第一次用到时查一次 */
    private static Boolean available;

    private ChronoWeatherRenderer() {}

    public static boolean render(
            ClientLevel level,
            int ticks,
            float partialTick,
            LightTexture lightTexture,
            double camX,
            double camY,
            double camZ) {
        if (!available()) {
            return false;
        }
        float rainLevel = level.getRainLevel(partialTick);
        if (rainLevel <= 0.0F) {
            return true;
        }
        lightTexture.turnOnLightLayer();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(Minecraft.useShaderTransparency());
        RenderSystem.setShader(GameRenderer::getParticleShader);
        int radius = Minecraft.useFancyGraphics() ? 10 : 5;
        try {
            pass(
                    level,
                    ticks,
                    partialTick,
                    rainLevel,
                    radius,
                    camX,
                    camY,
                    camZ,
                    ChronoRainTextures.RAIN,
                    ChronoRain.Weather.PORTAL_RAIN);
            pass(
                    level,
                    ticks,
                    partialTick,
                    rainLevel,
                    radius,
                    camX,
                    camY,
                    camZ,
                    ChronoRainTextures.TEARS,
                    ChronoRain.Weather.TEARS);
            for (ChronoSnowPalette.Variant variant : ChronoSnowPalette.VARIANTS) {
                pass(
                        level,
                        ticks,
                        partialTick,
                        rainLevel,
                        radius,
                        camX,
                        camY,
                        camZ,
                        variant.texture(),
                        ChronoRain.Weather.SNOW);
            }
        } finally {
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            lightTexture.turnOffLightLayer();
        }
        return true;
    }

    /**
     * 画一趟：只收本趟贴图对应的列
     *
     * @param texture 当前降水使用的贴图。
     * @param weather 当前绘制的降水类型。
     */
    private static void pass(
            ClientLevel level,
            int ticks,
            float partialTick,
            float rainLevel,
            int radius,
            double camX,
            double camY,
            double camZ,
            ResourceLocation texture,
            ChronoRain.Weather weather) {
        int x0 = Mth.floor(camX);
        int y0 = Mth.floor(camY);
        int z0 = Mth.floor(camZ);
        float time = (float) ticks + partialTick;
        Tesselator tesselator = Tesselator.getInstance();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BufferBuilder buffer = null;

        for (int z = z0 - radius; z <= z0 + radius; z++) {
            for (int x = x0 - radius; x <= x0 + radius; x++) {
                int index = (z - z0 + 16) * 32 + x - x0 + 16;
                float jitterX = RAIN_SIZE_X[index] * 0.5F;
                float jitterZ = RAIN_SIZE_Z[index] * 0.5F;
                int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                int lower = y0 - radius;
                if (lower < surface) {
                    lower = surface;
                }
                int upper = y0 + radius;
                if (upper < surface) {
                    upper = surface;
                }
                int lightY = surface;
                if (surface < y0) {
                    lightY = y0;
                }
                if (lower == upper) {
                    continue;
                }
                RandomSource random = RandomSource.create((x * x * 3121 + x * 45238971 ^ z * z * 418711 + z * 13761));
                pos.set(x, lower, z);
                if (ChronoRain.weatherAt(level, pos) != weather) continue;
                if (weather == ChronoRain.Weather.SNOW) {
                    if (!ChronoSnowPalette.pick(random).equals(texture)) {
                        continue;
                    }
                    if (buffer == null) {
                        buffer = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
                    }
                    float vScroll = -((float) (ticks & 511) + partialTick) / 512.0F;
                    float uJitter = (float) (random.nextDouble() + time * 0.01 * random.nextGaussian());
                    float vJitter =
                            (float) (random.nextDouble() + (double) (time * (float) random.nextGaussian()) * 0.001);
                    double dx = (double) x + 0.5 - camX;
                    double dz = (double) z + 0.5 - camZ;
                    float fade = (float) Math.sqrt(dx * dx + dz * dz) / (float) radius;
                    float alpha = ((1.0F - fade * fade) * 0.3F + 0.5F) * rainLevel;
                    pos.set(x, lightY, z);
                    int packed = LevelRenderer.getLightColor(level, pos);
                    int sky = (packed >> 16 & 65535) * 3 + 240 >> 2;
                    int block = (packed & 65535) * 3 + 240 >> 2;
                    float u0 = 0.0F + uJitter;
                    float u1 = 1.0F + uJitter;
                    float vLower = (float) lower * 0.25F + vScroll + vJitter;
                    float vUpper = (float) upper * 0.25F + vScroll + vJitter;
                    buffer.addVertex(
                                    (float) ((double) x - camX - jitterX + 0.5),
                                    (float) ((double) upper - camY),
                                    (float) ((double) z - camZ - jitterZ + 0.5))
                            .setUv(u0, vLower)
                            .setColor(1.0F, 1.0F, 1.0F, alpha)
                            .setUv2(block, sky);
                    buffer.addVertex(
                                    (float) ((double) x - camX + jitterX + 0.5),
                                    (float) ((double) upper - camY),
                                    (float) ((double) z - camZ + jitterZ + 0.5))
                            .setUv(u1, vLower)
                            .setColor(1.0F, 1.0F, 1.0F, alpha)
                            .setUv2(block, sky);
                    buffer.addVertex(
                                    (float) ((double) x - camX + jitterX + 0.5),
                                    (float) ((double) lower - camY),
                                    (float) ((double) z - camZ + jitterZ + 0.5))
                            .setUv(u1, vUpper)
                            .setColor(1.0F, 1.0F, 1.0F, alpha)
                            .setUv2(block, sky);
                    buffer.addVertex(
                                    (float) ((double) x - camX - jitterX + 0.5),
                                    (float) ((double) lower - camY),
                                    (float) ((double) z - camZ - jitterZ + 0.5))
                            .setUv(u0, vUpper)
                            .setColor(1.0F, 1.0F, 1.0F, alpha)
                            .setUv2(block, sky);
                } else {
                    if (buffer == null) {
                        buffer = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
                    }
                    int scroll = ticks & 131071;
                    int jitter = x * x * 3121 + x * 45238971 + z * z * 418711 + z * 13761 & 0xFF;
                    float speed = 3.0F + random.nextFloat();
                    float v = -((float) (scroll + jitter) + partialTick) / 32.0F * speed;
                    float vScroll = v % 32.0F;
                    double dx = (double) x + 0.5 - camX;
                    double dz = (double) z + 0.5 - camZ;
                    float fade = (float) Math.sqrt(dx * dx + dz * dz) / (float) radius;
                    float alpha = ((1.0F - fade * fade) * 0.5F + 0.5F) * rainLevel;
                    pos.set(x, lightY, z);
                    int light = LevelRenderer.getLightColor(level, pos);
                    float vLower = (float) lower * 0.25F + vScroll;
                    float vUpper = (float) upper * 0.25F + vScroll;
                    buffer.addVertex(
                                    (float) ((double) x - camX - jitterX + 0.5),
                                    (float) ((double) upper - camY),
                                    (float) ((double) z - camZ - jitterZ + 0.5))
                            .setUv(0.0F, vLower)
                            .setColor(1.0F, 1.0F, 1.0F, alpha)
                            .setLight(light);
                    buffer.addVertex(
                                    (float) ((double) x - camX + jitterX + 0.5),
                                    (float) ((double) upper - camY),
                                    (float) ((double) z - camZ + jitterZ + 0.5))
                            .setUv(1.0F, vLower)
                            .setColor(1.0F, 1.0F, 1.0F, alpha)
                            .setLight(light);
                    buffer.addVertex(
                                    (float) ((double) x - camX + jitterX + 0.5),
                                    (float) ((double) lower - camY),
                                    (float) ((double) z - camZ + jitterZ + 0.5))
                            .setUv(1.0F, vUpper)
                            .setColor(1.0F, 1.0F, 1.0F, alpha)
                            .setLight(light);
                    buffer.addVertex(
                                    (float) ((double) x - camX - jitterX + 0.5),
                                    (float) ((double) lower - camY),
                                    (float) ((double) z - camZ - jitterZ + 0.5))
                            .setUv(0.0F, vUpper)
                            .setColor(1.0F, 1.0F, 1.0F, alpha)
                            .setLight(light);
                }
            }
        }

        if (buffer != null) {
            RenderSystem.setShaderTexture(0, texture);
            BufferUploader.drawWithShader(buffer.buildOrThrow());
        }
    }

    /** 五张雪片与雨丝都在资源包里？缺任何一张就整体退回原版 */
    private static boolean available() {
        Boolean cached = available;
        if (cached == null) {
            var resources = Minecraft.getInstance().getResourceManager();
            boolean all = resources.getResource(ChronoRainTextures.RAIN).isPresent();
            all &= resources.getResource(ChronoRainTextures.TEARS).isPresent();
            for (ChronoSnowPalette.Variant variant : ChronoSnowPalette.VARIANTS) {
                all &= resources.getResource(variant.texture()).isPresent();
            }
            cached = all;
            available = cached;
            if (!cached) {
                DawnDuskTerminal.LOGGER.warn(
                        "DawnDuskTerminal weather textures are missing from the resource pack, vanilla weather stays");
            }
        }
        return cached;
    }
}
