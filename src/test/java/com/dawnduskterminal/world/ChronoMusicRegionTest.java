package com.dawnduskterminal.world;

import static com.dawnduskterminal.world.ChronoMusicRegion.*;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.resources.ResourceLocation;

public final class ChronoMusicRegionTest {
    private ChronoMusicRegionTest() {}

    public static void check() {
        for (int cell = 0; cell < 16; cell++) {
            expect(named(PolarBandLayout.biomePath(PolarBandLayout.DAWN, cell)), POLAR_DAWN);
            expect(named(PolarBandLayout.biomePath(PolarBandLayout.DUSK, cell)), POLAR_DUSK);
        }
        expect(named("polar_dawn_coast_shore"), POLAR_DAWN);
        expect(named("polar_dusk_coast_shore"), POLAR_DUSK);
        expect(named("polar_dusk_coast_beach"), POLAR_DUSK);
        expect(biome(ResourceLocation.withDefaultNamespace("polar_dawn_coast_shore"), GENERAL), GENERAL);
        expect(named("dark_forest"), GENERAL);
        expect(named("old_growth_birch_forest"), GENERAL);
        var forest = DawnDuskTerminal.id("forest");
        expect(biome(forest, GENERAL), GENERAL);
        expect(biome(forest, CALM_SURFACE), CALM_SURFACE);
        expect(biome(DawnDuskTerminal.id("plains"), CALM_SURFACE), CALM_SURFACE);
        expect(biome(ResourceLocation.withDefaultNamespace("forest"), CALM_SURFACE), GENERAL);
        expect(biome(ResourceLocation.withDefaultNamespace("snowy_plains"), SNOWY_SURFACE), GENERAL);
        expect(biome(DawnDuskTerminal.id("polar_dusk_coast_beach"), SNOWY_SURFACE), POLAR_DUSK);
        expect(biome(DawnDuskTerminal.id("blue_desert"), SNOWY_SURFACE), POLAR_DUSK);
        expect(select(72, SNOWY_SURFACE, 72, y -> false), SNOWY_SURFACE);
        expect(select(128, SNOWY_SURFACE, 150, y -> false), SKY);
        expect(select(42, SNOWY_SURFACE, 80, y -> y >= 70), UNDERGROUND);
        expect(select(72, CALM_SURFACE, 82, y -> false), CALM_SURFACE);
        expect(select(128, CALM_SURFACE, 150, y -> false), SKY);
        expect(select(42, CALM_SURFACE, 80, y -> y >= 70), UNDERGROUND);
        expect(select(128, POLAR_DAWN, 180, y -> true), SKY);
        expect(select(127, POLAR_DUSK, 180, y -> y >= 150), POLAR_DUSK);
        expect(select(72, POLAR_DAWN, 207, y -> y >= 150), POLAR_DAWN);
        expect(select(72, GENERAL, 84, y -> y == 79 || y == 80 || y == 83), GENERAL);
        expect(select(50, POLAR_DAWN, 78, y -> y >= 75), UNDERGROUND);
        expect(select(1, named("lush_caves"), 1, y -> false), UNDERGROUND);
        expect(select(0, POLAR_DAWN, 73, y -> true), GENERAL);
        expect(select(-1, POLAR_DUSK, 73, y -> false), DEEP);
    }

    private static ChronoMusicRegion named(String path) {
        return biome(DawnDuskTerminal.id(path), GENERAL);
    }

    private static void expect(ChronoMusicRegion actual, ChronoMusicRegion expected) {
        if (actual != expected) throw new AssertionError("预期曲库为 " + expected + "，实际为 " + actual + "。");
    }
}
