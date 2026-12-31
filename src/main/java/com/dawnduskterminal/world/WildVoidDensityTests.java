package com.dawnduskterminal.world;

import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class WildVoidDensityTests {
    private WildVoidDensityTests() {}

    @GameTest(template = "ddt_empty")
    public static void overlappingCavitiesExcludeBuriedWalls(GameTestHelper helper) {
        // 未绑定的噪声恒为零。此时两个洞腔的中心分别为 (36253, 75405) 和 (36461, 75355)。
        var noise = new DensityFunction.NoiseHolder(Holder.direct(new NormalNoise.NoiseParameters(0, 1.0)));
        var shape = new WildVoidDensity(noise, DensityFunctions.constant(0));
        var exposed = new DensityFunction.SinglePointContext(36056, 0, 75404);
        var buried = new DensityFunction.SinglePointContext(36448, 0, 75404);
        helper.assertTrue(shape.inBiomeBand(exposed), "The exposed wall must retain its biome");
        helper.assertTrue(shape.compute(buried) == shape.minValue(), "The second cavity must engulf the first wall");
        helper.assertTrue(!shape.inBiomeBand(buried), "The buried wall must not retain its biome");
        helper.succeed();
    }
}
