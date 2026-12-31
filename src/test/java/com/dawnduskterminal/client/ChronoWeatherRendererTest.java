package com.dawnduskterminal.client;

import com.dawnduskterminal.world.ChronoSnowPalette;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Optional;

public final class ChronoWeatherRendererTest {
    public static void main(String[] args) {
        checkColumns(5);
        checkColumns(10);
        checkReload();
    }

    private static void checkColumns(int radius) {
        double[] offsets = {-0.5, 0.0, 0.5};
        for (int z = -radius; z <= radius; z++) {
            for (int x = -radius; x <= radius; x++) {
                int index = (z + 16) * 32 + x + 16;
                float jitterX = ChronoWeatherRenderer.jitterX(index);
                float jitterZ = ChronoWeatherRenderer.jitterZ(index);
                double width = Math.hypot(jitterX, jitterZ);
                assert Math.abs(width - (x == 0 && z == 0 ? 0.0 : 0.5)) < 1e-6;
                for (double ox : offsets) {
                    for (double oz : offsets) {
                        checkAlpha(x + ox, z + oz, radius, false);
                        checkAlpha(x + ox, z + oz, radius, true);
                    }
                }
            }
        }
    }

    private static void checkAlpha(double dx, double dz, int radius, boolean snow) {
        double distanceSquared = (dx * dx + dz * dz) / (radius * radius);
        double expected = Math.max(0.0, 0.5 + (1.0 - distanceSquared) * (snow ? 0.3 : 0.5));
        for (float level : new float[] {0.0F, 0.5F, 1.0F}) {
            float alpha = ChronoWeatherRenderer.alpha(dx, dz, radius, snow, level);
            assert alpha >= 0.0F && alpha <= 1.0F;
            assert Math.abs(alpha - expected * level) < 1e-6;
        }
    }

    private static void checkReload() {
        var textures = new ArrayList<ResourceLocation>();
        textures.add(ChronoRainTextures.RAIN);
        textures.add(ChronoRainTextures.TEARS);
        ChronoSnowPalette.VARIANTS.forEach(variant -> textures.add(variant.texture()));
        var present = Optional.of(new Resource(null, InputStream::nullInputStream));
        ResourceProvider complete = id -> present;
        assert !ChronoWeatherRenderer.rainAvailable();
        ChronoWeatherRenderer.reload(complete);
        assert ChronoWeatherRenderer.available();
        assert ChronoWeatherRenderer.rainAvailable();
        for (ResourceLocation missing : textures) {
            ChronoWeatherRenderer.reload(id -> id.equals(missing) ? Optional.empty() : present);
            assert !ChronoWeatherRenderer.available() : missing;
            assert ChronoWeatherRenderer.rainAvailable() == !missing.equals(ChronoRainTextures.RAIN) : missing;
            ChronoWeatherRenderer.reload(complete);
            assert ChronoWeatherRenderer.available();
            assert ChronoWeatherRenderer.rainAvailable();
        }
    }
}
