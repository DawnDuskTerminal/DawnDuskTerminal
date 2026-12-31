package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.world.ChronoLine;
import com.dawnduskterminal.world.ChronoLineState;
import com.dawnduskterminal.world.PaletteBiomeSource;
import com.dawnduskterminal.world.PolarBandLayout;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.SplittableRandom;

/** 每个种子在两侧各记录一次最近的极带陆地，避免以固定半径代替统计目标。 */
@GameTestHolder("dawnduskterminalworldgensurvey")
@PrefixGameTestTemplate(false)
public final class PolarBandSurveyTests {
    private static final int SEEDS = 32;
    private static final int TARGET_DISTANCE = 2625;
    private static final int RANGE = 8192;
    private static final int STEP = 32;

    private PolarBandSurveyTests() {}

    @GameTest(template = "ddt_empty", timeoutTicks = 2400)
    public static void nearestPolarLandAcrossSeeds(GameTestHelper helper) {
        var source = WorldgenTests.readChronoBiomeSource(helper);
        var settings = WorldgenTests.chronoSettings(helper);
        var noises = helper.getLevel().registryAccess().lookupOrThrow(Registries.NOISE);
        ChronoLine previous = ChronoLineState.hasServerLine() ? ChronoLineState.serverLine() : null;
        int[][] distances = new int[2][SEEDS];
        try {
            for (int i = 0; i < SEEDS; i++) {
                long seed = new SplittableRandom(224L + i).nextLong();
                var line = ChronoLine.create(RandomSource.create(seed));
                ChronoLineState.setServerLine(line);
                var base = RandomState.create(settings, noises, seed).sampler();
                var surface = new Climate.Sampler(
                        base.temperature(),
                        base.humidity(),
                        base.continentalness(),
                        base.erosion(),
                        DensityFunctions.constant(0.0D),
                        base.weirdness(),
                        base.spawnTarget());
                for (int side = 0; side < 2; side++) {
                    distances[side][i] = nearest(source, surface, line, side);
                }
            }
        } finally {
            WorldgenTests.restoreLine(previous);
        }
        for (int side = 0; side < 2; side++) {
            int[] samples = distances[side];
            Arrays.sort(samples);
            int median = (samples[SEEDS / 2 - 1] + samples[SEEDS / 2]) / 2;
            String label = side == PolarBandLayout.DAWN ? "极昼" : "极夜";
            DawnDuskTerminal.LOGGER.info("{}最近陆地距离的中位数为 {} 格，样本为 {}。", label, median, Arrays.toString(samples));
            helper.assertTrue(Math.abs(median - TARGET_DISTANCE) <= 350, label + "最近陆地距离的中位数偏离目标，实测为 " + median);
            helper.assertTrue(
                    samples[0] < TARGET_DISTANCE && samples[SEEDS - 1] > TARGET_DISTANCE, label + "的最近陆地应允许越过统计分界。");
        }
        helper.succeed();
    }

    private static int nearest(PaletteBiomeSource source, Climate.Sampler sampler, ChronoLine line, int side) {
        Set<ResourceLocation> land = new HashSet<>();
        for (int cell = 0; cell < 16; cell++) {
            land.add(DawnDuskTerminal.id(PolarBandLayout.biomePath(side, cell)));
        }
        for (int distance = 0; distance <= RANGE; distance += STEP) {
            int d = side == PolarBandLayout.DAWN ? distance : -distance;
            for (int t = -RANGE; t < RANGE; t += STEP) {
                int x = QuartPos.fromBlock((int) Math.round(d * line.normalX() - t * line.normalZ()));
                int z = QuartPos.fromBlock((int) Math.round(d * line.normalZ() + t * line.normalX()));
                if (PaletteBiomeSource.polarBandAt(sampler, x, 16, z) != side) continue;
                var biome = source.getNoiseBiome(x, 16, z, sampler);
                if (land.contains(biome.unwrapKey().orElseThrow().location())) return distance;
            }
        }
        return RANGE + STEP;
    }
}
