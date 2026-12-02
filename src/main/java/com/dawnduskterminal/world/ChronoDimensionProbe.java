package com.dawnduskterminal.world;

import com.dawnduskterminal.modules.machine.content.ScorchingTwilight;
import com.dawnduskterminal.modules.portal.content.PortalFluidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * 判断一段世界生成代码是不是在给晨昏线维度干活
 *
 * <p>判据是噪声设置的 {@code default_fluid}：只有 {@code dawnduskterminal:chrono} 把它设成
 * portal_fluid（见 AGENTS.md 的硬约束）。这个判据在 mixin 拿得到的每个作用域里都在——噪声设置本身、
 * 区块生成器、区块生成上下文——而且不需要 level，所以它是全仓库统一的识别方式
 *
 * <p>含水层与流体填充那两处只看得到流体选择器吐出的类型，用 {@link #isChronoFluid} 判断
 */
public final class ChronoDimensionProbe {
    private ChronoDimensionProbe() {}

    public static boolean isChrono(NoiseGeneratorSettings settings) {
        return settings.defaultFluid().is(PortalFluidBlock.BLOCK.get());
    }

    public static boolean isChrono(Structure.GenerationContext context) {
        return isChrono(context.chunkGenerator());
    }

    /** 树苗生长那条路径拿不到 {@code GenerationContext}，只有区块生成器 */
    public static boolean isChrono(ChunkGenerator chunkGenerator) {
        return chunkGenerator instanceof NoiseBasedChunkGenerator generator
                && isChrono(generator.generatorSettings().value());
    }

    /**
     * 含水带与流体选择器那两处只看得到流体类型
     *
     * <p>晨昏线维度的含水带只会是这两种流体。原版 {@code createFluidPicker} 写死的 {@code y < -54}
     * 岩浆带不会落到含水带范围内：{@link ChronoAquifer} 对 y<0 的非含水带位置直接给空气
     */
    public static boolean isChronoFluid(BlockState fluidType) {
        return fluidType.is(PortalFluidBlock.BLOCK.get()) || fluidType.is(ScorchingTwilight.BLOCK.get());
    }
}
