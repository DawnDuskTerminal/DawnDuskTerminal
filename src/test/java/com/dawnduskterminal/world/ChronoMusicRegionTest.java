package com.dawnduskterminal.world;

import static com.dawnduskterminal.world.ChronoMusicRegion.*;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.resources.ResourceLocation;

public final class ChronoMusicRegionTest {
    private ChronoMusicRegionTest() {}

    public static void check() {
        for (int cell = 0; cell < 16; cell++) {
            expect(biome(DawnDuskTerminal.id(PolarBandLayout.biomePath(PolarBandLayout.DAWN, cell))), POLAR_DAWN);
            expect(biome(DawnDuskTerminal.id(PolarBandLayout.biomePath(PolarBandLayout.DUSK, cell))), POLAR_DUSK);
        }
        expect(biome(DawnDuskTerminal.id("polar_dawn_coast_shore")), POLAR_DAWN);
        expect(biome(DawnDuskTerminal.id("polar_dusk_coast_shore")), POLAR_DUSK);
        expect(biome(DawnDuskTerminal.id("polar_dusk_coast_beach")), POLAR_DUSK);
        expect(biome(ResourceLocation.withDefaultNamespace("polar_dawn_coast_shore")), GENERAL);
        expect(biome(DawnDuskTerminal.id("plains")), GENERAL);
        expect(select(128, POLAR_DAWN, 180, y -> true), SKY);
        expect(select(127, POLAR_DUSK, 180, y -> y >= 150), POLAR_DUSK);
        expect(select(72, POLAR_DAWN, 207, y -> y >= 150), POLAR_DAWN);
        expect(select(72, GENERAL, 84, y -> y == 79 || y == 80 || y == 83), GENERAL);
        expect(select(50, POLAR_DAWN, 78, y -> y >= 75), UNDERGROUND);
        expect(select(1, biome(DawnDuskTerminal.id("lush_caves")), 1, y -> false), UNDERGROUND);
        expect(select(0, POLAR_DAWN, 73, y -> true), GENERAL);
        expect(select(-1, POLAR_DUSK, 73, y -> false), DEEP);
    }

    private static void expect(ChronoMusicRegion actual, ChronoMusicRegion expected) {
        if (actual != expected) throw new AssertionError("预期曲库为 " + expected + "，实际为 " + actual + "。");
    }
}
