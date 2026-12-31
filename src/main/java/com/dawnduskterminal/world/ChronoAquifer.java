package com.dawnduskterminal.world;

import com.dawnduskterminal.modules.fluid.content.PassionateTwilight;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.List;

/**
 * 在原版或 c2me 的含水层求值之前处理晨昏线的净空区域与底层岩浆层
 *
 * <p>y=0 到 y=9 的实心块以外的位置一律填热情的暮光，这就是这个维度的岩浆层；y=0 本身是基岩隔层，
 * 不参与填充。空置域在判定最前面，保持净空
 *
 * <p>这里直接给出方块而不是转交原版含水层，因此 {@link #shouldScheduleFluidUpdate()} 为 false：
 * {@code NoiseBasedChunkGenerator} 只在这个方法返回 true 时排 postprocessing，于是这一层的流体在
 * 区块生成时不产生流动 tick，只有被扰动之后才按流体规则继续
 */
public final class ChronoAquifer implements Aquifer {
    /** 底层岩浆层的顶面（含）：y=0 到 y=9 的非实心格是热情的暮光 */
    public static final int LAVA_TOP_Y = 9;

    private final Aquifer delegate;
    private final ChronoTerrain terrain;
    private final BlockState defaultBlock;
    private final BlockState passionateTwilight;
    private final WildVoidDensity voidShape;
    private final List<WildVoidDensity.Region> voidRegions;
    private final boolean cacheWetnessByColumn;
    // 零表示该列尚未采样，负一表示无含水带，其余值按高、低字节分别保存带底和带顶相对世界底部的高度。
    private int[] aquiferBands;
    // 流体更新标志只对最近一次采样有效，提前返回时不得沿用底层含水层在上一格留下的结果。
    private boolean usedDelegate;

    public ChronoAquifer(Aquifer delegate, ChronoTerrain terrain, BlockState defaultBlock, int minX, int minZ) {
        this.delegate = delegate;
        this.terrain = terrain;
        this.defaultBlock = defaultBlock;
        this.passionateTwilight = PassionateTwilight.BLOCK.get().defaultBlockState();
        this.voidShape = terrain.wildVoidShape();
        this.voidRegions = this.voidShape == null ? List.of() : this.voidShape.regionsInChunk(minX, minZ);
        this.cacheWetnessByColumn = terrain.hasColumnWetness();
    }

    @Override
    public BlockState computeSubstance(DensityFunction.FunctionContext context, double density) {
        int y = context.blockY();
        this.usedDelegate = false;
        if (y <= ChronoTerrain.BOTTOM_Y || insideVoid(context)) {
            return Blocks.AIR.defaultBlockState();
        }
        if (ChronoTerrain.protectsBedrock(y)) {
            return this.defaultBlock;
        }
        if (density > 0) {
            return null;
        }
        if (y >= 0 && y <= LAVA_TOP_Y) {
            return this.passionateTwilight;
        }
        if (y < 0 && !allowsUndergroundFluid(context, y)) {
            return Blocks.AIR.defaultBlockState();
        }
        this.usedDelegate = true;
        return this.delegate.computeSubstance(context, density);
    }

    private boolean allowsUndergroundFluid(DensityFunction.FunctionContext context, int y) {
        if (y < ChronoTerrain.MIN_AQUIFER_Y || y > ChronoTerrain.MAX_AQUIFER_Y) {
            return false;
        }
        int band;
        if (this.cacheWetnessByColumn) {
            if (this.aquiferBands == null) {
                this.aquiferBands = new int[256];
            }
            // 每个 NoiseChunk 的含水层至多处理一个区块范围内的水平坐标。
            int column = (context.blockZ() & 15) * 16 + (context.blockX() & 15);
            band = this.aquiferBands[column];
            if (band == 0) {
                band = this.terrain.undergroundAquiferBand(context);
                this.aquiferBands[column] = band;
            }
        } else {
            band = this.terrain.undergroundAquiferBand(context);
        }
        int height = y - ChronoTerrain.BOTTOM_Y;
        return band != -1 && height >= (band >>> 8) && height <= (band & 255);
    }

    private boolean insideVoid(DensityFunction.FunctionContext context) {
        return this.voidShape == null
                ? this.terrain.voidDensity(context) < 0
                : !this.voidRegions.isEmpty() && this.voidShape.contains(context, this.voidRegions);
    }

    @Override
    public boolean shouldScheduleFluidUpdate() {
        return this.usedDelegate && this.delegate.shouldScheduleFluidUpdate();
    }
}
