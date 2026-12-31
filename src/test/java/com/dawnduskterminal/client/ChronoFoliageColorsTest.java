package com.dawnduskterminal.client;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.world.ChronoPlantTints;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.neoforged.fml.loading.LoadingModList;

import java.util.List;
import java.util.Map;

public final class ChronoFoliageColorsTest {
    private static final int ORIGINAL = 0x123456;

    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        Bootstrap.bootStrap();
        Biome oldBiome = biome();
        Biome newBiome = biome();

        // 在旧查询返回前完成断开与重连，以固定两个会话的执行顺序。
        ChronoFoliageColors.bind(biome -> {
            assert biome == oldBiome;
            ChronoFoliageColors.unbind();
            assertOriginal(oldBiome);
            ChronoFoliageColors.bind(current -> current == newBiome ? DawnDuskTerminal.id("dark_forest") : null);
            return DawnDuskTerminal.id("river");
        });
        int oldColor = ChronoFoliageColors.resolveGrass(ORIGINAL, oldBiome, 0, 0);
        assert oldColor == ChronoPlantTints.PURPLE;
        assertOriginal(oldBiome);
        assert ChronoFoliageColors.resolve(ORIGINAL, newBiome, 0, 0) == ChronoPlantTints.DARK_FOREST_FOLIAGE;
        ChronoFoliageColors.unbind();
        assertOriginal(newBiome);
    }

    private static void assertOriginal(Biome biome) {
        assert ChronoFoliageColors.resolve(ORIGINAL, biome, 0, 0) == ORIGINAL;
        assert ChronoFoliageColors.resolveGrass(ORIGINAL, biome, 0, 0) == ORIGINAL;
    }

    private static Biome biome() {
        return new Biome.BiomeBuilder()
                .temperature(0.5F)
                .downfall(0.5F)
                .specialEffects(new BiomeSpecialEffects.Builder()
                        .fogColor(0)
                        .waterColor(0)
                        .waterFogColor(0)
                        .skyColor(0)
                        .build())
                .mobSpawnSettings(MobSpawnSettings.EMPTY)
                .generationSettings(BiomeGenerationSettings.EMPTY)
                .build();
    }
}
