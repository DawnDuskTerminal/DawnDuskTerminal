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
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.server.packs.resources.ResourceProvider;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

/**
 * 晨昏线按贴图分批绘制降水。各批共用同一顶点缓冲区，须逐批上传。
 * 同一列使用固定种子选择雪片贴图。
 */
public final class ChronoWeatherRenderer {
    /** 与原版一致的 32×32 降水偏移表 */
    private static final float[] RAIN_SIZE_X = new float[1024];

    private static final float[] RAIN_SIZE_Z = new float[1024];

    private static final int FANCY_RADIUS = 10;
    private static final int MAX_COLUMNS = (2 * FANCY_RADIUS + 1) * (2 * FANCY_RADIUS + 1);
    private static final Batch RAIN = new Batch(ChronoRainTextures.RAIN);
    private static final Batch TEARS = new Batch(ChronoRainTextures.TEARS);
    private static final Batch[] SNOW = ChronoSnowPalette.VARIANTS.stream()
            .map(variant -> new Batch(variant.texture()))
            .toArray(Batch[]::new);

    // 渲染线程复用偏移表的索引。每帧只读取本帧已分组的列。
    private static final int[] LOWER = new int[1024];
    private static final float[] U_JITTER = new float[1024];
    private static final float[] V_OFFSET = new float[1024];

    private static final class Batch {
        final ResourceLocation texture;
        final int[] columns = new int[MAX_COLUMNS];
        int size;

        Batch(ResourceLocation texture) {
            this.texture = texture;
        }
    }

    static {
        for (int i = 0; i < 32; i++) {
            for (int j = 0; j < 32; j++) {
                float f = j - 16;
                float f1 = i - 16;
                float f2 = Mth.sqrt(f * f + f1 * f1);
                if (f2 == 0.0F) continue;
                RAIN_SIZE_X[i << 5 | j] = -f1 / f2;
                RAIN_SIZE_Z[i << 5 | j] = f / f2;
            }
        }
    }

    private record TextureAvailability(boolean rain, boolean all) {}

    private static volatile TextureAvailability availability = new TextureAvailability(false, false);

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
        int radius = Minecraft.useFancyGraphics() ? FANCY_RADIUS : 5;
        try {
            collect(level, ticks, partialTick, radius, Mth.floor(camX), Mth.floor(camY), Mth.floor(camZ));
            draw(level, rainLevel, radius, camX, camY, camZ, RAIN, 0.0F);
            draw(level, rainLevel, radius, camX, camY, camZ, TEARS, 0.0F);
            float snowScroll = -((float) (ticks & 511) + partialTick) / 512.0F;
            for (Batch batch : SNOW) {
                draw(level, rainLevel, radius, camX, camY, camZ, batch, snowScroll);
            }
        } finally {
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            lightTexture.turnOffLightLayer();
        }
        return true;
    }

    private static void collect(ClientLevel level, int ticks, float partialTick, int radius, int x0, int y0, int z0) {
        RAIN.size = TEARS.size = 0;
        for (Batch batch : SNOW) {
            batch.size = 0;
        }
        float time = (float) ticks + partialTick;
        RandomSource random = RandomSource.create(0L);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int z = z0 - radius; z <= z0 + radius; z++) {
            for (int x = x0 - radius; x <= x0 + radius; x++) {
                int index = (z - z0 + 16) * 32 + x - x0 + 16;
                if (x == x0 && z == z0) continue;
                int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                if (surface >= y0 + radius) continue;
                int lower = Math.max(y0 - radius, surface);
                ChronoRain.Weather weather = ChronoRain.weatherAt(level, pos.set(x, lower, z));
                if (weather == ChronoRain.Weather.NONE) continue;

                random.setSeed(x * x * 3121 + x * 45238971 ^ z * z * 418711 + z * 13761);
                Batch batch;
                if (weather == ChronoRain.Weather.SNOW) {
                    batch = snowBatch(ChronoSnowPalette.pick(random));
                    U_JITTER[index] = (float) (random.nextDouble() + time * 0.01 * random.nextGaussian());
                    V_OFFSET[index] =
                            (float) (random.nextDouble() + (double) (time * (float) random.nextGaussian()) * 0.001);
                } else {
                    batch = weather == ChronoRain.Weather.TEARS ? TEARS : RAIN;
                    int scroll = ticks & 131071;
                    int jitter = x * x * 3121 + x * 45238971 + z * z * 418711 + z * 13761 & 0xFF;
                    float speed = 3.0F + random.nextFloat();
                    float v = -((float) (scroll + jitter) + partialTick) / 32.0F * speed;
                    U_JITTER[index] = 0.0F;
                    V_OFFSET[index] = v % 32.0F;
                }
                LOWER[index] = lower;
                batch.columns[batch.size++] = index;
            }
        }
    }

    private static Batch snowBatch(ResourceLocation texture) {
        for (Batch batch : SNOW) {
            if (batch.texture.equals(texture)) return batch;
        }
        throw new IllegalArgumentException(texture.toString());
    }

    private static void draw(
            ClientLevel level,
            float rainLevel,
            int radius,
            double camX,
            double camY,
            double camZ,
            Batch batch,
            float snowScroll) {
        if (batch.size == 0) return;
        boolean snow = batch != RAIN && batch != TEARS;
        int x0 = Mth.floor(camX);
        int y0 = Mth.floor(camY);
        int z0 = Mth.floor(camZ);
        int upper = y0 + radius;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
        for (int i = 0; i < batch.size; i++) {
            int index = batch.columns[i];
            int x = x0 + (index & 31) - 16;
            int z = z0 + (index >> 5) - 16;
            int lower = LOWER[index];
            float jitterX = jitterX(index);
            float jitterZ = jitterZ(index);
            double dx = (double) x + 0.5 - camX;
            double dz = (double) z + 0.5 - camZ;
            float alpha = alpha(dx, dz, radius, snow, rainLevel);
            int light = LevelRenderer.getLightColor(level, pos.set(x, Math.max(lower, y0), z));
            if (snow) {
                int sky = (light >> 16 & 65535) * 3 + 240 >> 2;
                int block = (light & 65535) * 3 + 240 >> 2;
                light = sky << 16 | block;
            }
            float u0 = 0.0F + U_JITTER[index];
            float u1 = 1.0F + U_JITTER[index];
            float vLower = (float) lower * 0.25F + snowScroll + V_OFFSET[index];
            float vUpper = (float) upper * 0.25F + snowScroll + V_OFFSET[index];
            float leftX = (float) ((double) x - camX - jitterX + 0.5);
            float leftZ = (float) ((double) z - camZ - jitterZ + 0.5);
            float rightX = (float) ((double) x - camX + jitterX + 0.5);
            float rightZ = (float) ((double) z - camZ + jitterZ + 0.5);
            float top = (float) ((double) upper - camY);
            float bottom = (float) ((double) lower - camY);
            buffer.addVertex(leftX, top, leftZ)
                    .setUv(u0, vLower)
                    .setColor(1.0F, 1.0F, 1.0F, alpha)
                    .setLight(light);
            buffer.addVertex(rightX, top, rightZ)
                    .setUv(u1, vLower)
                    .setColor(1.0F, 1.0F, 1.0F, alpha)
                    .setLight(light);
            buffer.addVertex(rightX, bottom, rightZ)
                    .setUv(u1, vUpper)
                    .setColor(1.0F, 1.0F, 1.0F, alpha)
                    .setLight(light);
            buffer.addVertex(leftX, bottom, leftZ)
                    .setUv(u0, vUpper)
                    .setColor(1.0F, 1.0F, 1.0F, alpha)
                    .setLight(light);
        }
        RenderSystem.setShaderTexture(0, batch.texture);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }

    static float jitterX(int index) {
        return RAIN_SIZE_X[index] * 0.5F;
    }

    static float jitterZ(int index) {
        return RAIN_SIZE_Z[index] * 0.5F;
    }

    static float alpha(double dx, double dz, int radius, boolean snow, float rainLevel) {
        float fade = (float) Math.sqrt(dx * dx + dz * dz) / (float) radius;
        float alpha = ((1.0F - fade * fade) * (snow ? 0.3F : 0.5F) + 0.5F) * rainLevel;
        return Mth.clamp(alpha, 0.0F, 1.0F);
    }

    static void register(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) ChronoWeatherRenderer::reload);
    }

    static void reload(ResourceProvider resources) {
        boolean rain = resources.getResource(RAIN.texture).isPresent();
        boolean all = rain & resources.getResource(TEARS.texture).isPresent();
        for (Batch batch : SNOW) {
            all &= resources.getResource(batch.texture).isPresent();
        }
        availability = new TextureAvailability(rain, all);
        if (!all) {
            DawnDuskTerminal.LOGGER.warn(
                    "DawnDuskTerminal weather textures are missing from the resource pack, vanilla weather stays");
        }
    }

    static boolean available() {
        return availability.all();
    }

    static boolean rainAvailable() {
        return availability.rain();
    }
}
