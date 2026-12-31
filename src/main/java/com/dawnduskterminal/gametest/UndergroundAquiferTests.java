package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import com.dawnduskterminal.world.ChronoDimensionProbe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("dawnduskterminalworldgensurvey")
@PrefixGameTestTemplate(false)
public final class UndergroundAquiferTests {
    private static final ResourceKey<NoiseGeneratorSettings> CHRONO =
            ResourceKey.create(Registries.NOISE_SETTINGS, DawnDuskTerminal.id("chrono"));

    @GameTest(template = "ddt_empty")
    public static void undergroundFluidIsSparserThanOverworld(GameTestHelper helper) {
        var chrono = survey(helper, CHRONO);
        var overworld = survey(helper, NoiseGeneratorSettings.OVERWORLD);
        DawnDuskTerminal.LOGGER.info("Underground aquifer survey: chrono={}, overworld={}", chrono, overworld);
        helper.assertTrue(
                chrono.fluid() < overworld.fluid() && chrono.water() <= overworld.water() * 110 / 100,
                "expected fewer underground fluid blocks than in the overworld and at most 110% of its water blocks");
        helper.assertTrue(
                chrono.wetColumns() > 58 && chrono.wetColumns() <= overworld.wetColumns() * 110 / 100,
                "expected more than 58 wet columns and at most 110% as many as in the overworld");
        helper.assertTrue(
                chrono.minY() >= -37 && chrono.maxY() <= -17 && chrono.maxRun() <= 11,
                "expected underground water in thin bands below bedrock");
        helper.succeed();
    }

    private static Survey survey(GameTestHelper helper, ResourceKey<NoiseGeneratorSettings> key) {
        boolean chrono = CHRONO.equals(key);
        var registries = helper.getLevel().registryAccess();
        var settings = registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(key);
        var generator = new NoiseBasedChunkGenerator(
                new FixedBiomeSource(helper.getLevel().getBiome(BlockPos.ZERO)), settings);
        var heights = LevelHeightAccessor.create(-64, 384);
        int fluid = 0;
        int water = 0;
        int minY = 0;
        int maxY = -64;
        int maxRun = 0;
        int wetColumns = 0;
        for (long seed : new long[] {1, 2, 1592614637L}) {
            var state = RandomState.create(settings.value(), registries.lookupOrThrow(Registries.NOISE), seed);
            for (int x = -1152; x <= 1152; x += 96) {
                for (int z = -1152; z <= 1152; z += 96) {
                    var column = generator.getBaseColumn(x, z, heights, state);
                    int run = 0;
                    boolean wet = false;
                    for (int y = -63; y < 0; y++) {
                        var block = column.getBlock(y);
                        var stateAtY = block.getFluidState();
                        if (!stateAtY.isEmpty()) {
                            if (chrono && (!ChronoDimensionProbe.isChronoFluid(block) || y < -37 || y > -17)) {
                                helper.fail("Unexpected chrono fluid for seed %d at (%d, %d, %d): %s"
                                        .formatted(seed, x, y, z, block));
                            }
                            fluid++;
                        }
                        if (block.is(UnstableLiquid.BLOCK.get()) || stateAtY.is(FluidTags.WATER)) {
                            water++;
                            wet = true;
                            minY = Math.min(minY, y);
                            maxY = Math.max(maxY, y);
                            maxRun = Math.max(maxRun, ++run);
                        } else {
                            run = 0;
                        }
                    }
                    if (wet) {
                        wetColumns++;
                    }
                }
            }
        }
        return new Survey(fluid, water, minY, maxY, maxRun, wetColumns);
    }

    private record Survey(int fluid, int water, int minY, int maxY, int maxRun, int wetColumns) {}
}
