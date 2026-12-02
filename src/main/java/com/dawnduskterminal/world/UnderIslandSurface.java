package com.dawnduskterminal.world;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * 竖直遮挡下的地表层：一列里的每一层地表都该有自己的地物
 *
 * <p>高度图只给一列最上面那一层。空岛带里一层压着一层——岛压岛、岛压地面、岛自身上沿压它的下沿——
 * 被压住的那些层于是收不到任何候选点，整片光秃。本类把「一列」看成若干层地表：
 * 顶端原样保留，然后沿着未落地面的浮空体逐层往下走，每走出一层就交出去一个落点
 *
 * <p>语义与 {@code minecraft:count_on_every_layer} 一致：计数按层算，每层各得一份，
 * 而不是把顶端那一份摊给各层。区别只是这里按高度图的判据取层，并且只走空岛带里的浮空体
 *
 * <p>主地形内部的洞底（洞穴、空置域）不算层：往下走的每一步都要求「浮空体下方有一段连续空气」，
 * 而这段空气必须整体在 {@link #BODY_FLOOR_Y} 以上。地面与其内部的洞因此在一格之内终止，不会被翻开
 *
 * <p>{@link #findGround} 与 {@link #lowerLayers} 只看调用方递进来的方块列与群系归属，
 * 不读世界状态，可以喂合成地形直接断言；{@link #resolve} 只负责把 {@code PlacementContext} 拆成入参
 */
public final class UnderIslandSurface {
    /** 列顶低于这个高度的列按普通地表处理，与云层共用同一个空岛带 */
    public static final int MIN_TOP_Y = SkyIslandClouds.ISLAND_MIN_TOP_Y;

    /** 浮空体往下越过这里仍连续实心就是主地形，不是浮空片 */
    public static final int BODY_FLOOR_Y = SkyIslandClouds.ISLAND_SCAN_FLOOR_Y;

    /** 一段空气至少这么深才算浮空体与下一层之间的空腔，浮空体内部的薄夹层不算 */
    public static final int MIN_GAP = 4;

    /** 一列最多往下揭几层，防止地形噪声造出病态深叠 */
    public static final int MAX_LAYERS = 8;

    /** 没有落点 */
    public static final int NONE = Integer.MIN_VALUE;

    /** 一列的方块读取器；按世界坐标取，避免为逐格判定分配对象 */
    @FunctionalInterface
    public interface ColumnReader {
        BlockState stateAt(int x, int y, int z);
    }

    private UnderIslandSurface() {}

    /**
     * 当前这一层底下紧挨着的下一层地表
     *
     * <p>先找浮空体下方第一段长度达到 {@link #MIN_GAP} 的连续空气，再从这段空气的底部往下走，
     * 取同一种高度图第一个命中的方块，其上第一格就是下一层的落点。命中格之上泡在流体里时不算落点，
     * 否则树会长到岛下的水里
     *
     * @param topY 这一层的高度图值，即这一层之上第一格
     * @return 下一层的 y；不是浮空体、下方没有足够深的空腔、下方没有地面、或者落点泡在流体里时返回
     *     {@link #NONE}
     */
    public static int findGround(ColumnReader reader, Heightmap.Types type, int minY, int x, int z, int topY) {
        if (topY < MIN_TOP_Y) {
            return NONE;
        }
        int floor = Math.max(minY, BODY_FLOOR_Y);
        int gapBottom = NONE;
        int run = 0;
        for (int y = topY - 1; y >= floor; y--) {
            if (reader.stateAt(x, y, z).isAir()) {
                run++;
                if (run >= MIN_GAP) {
                    gapBottom = y;
                    break;
                }
            } else {
                run = 0;
            }
        }
        if (gapBottom == NONE) {
            return NONE;
        }
        Predicate<BlockState> hits = type.isOpaque();
        for (int y = gapBottom; y > minY; y--) {
            if (hits.test(reader.stateAt(x, y, z))) {
                int above = y + 1;
                return reader.stateAt(x, above, z).getFluidState().isEmpty() ? above : NONE;
            }
        }
        return NONE;
    }

    /**
     * 顶端以下那些层的落点
     *
     * <p>只要下一层所属群系确实铺这条特征就收下，否则跳过它继续往下——被跳过的层保持原样，
     * 与不装本模组时一致。判据与 {@code BiomeFilter} 相同，收下的层在原来的过滤器那里才会放行
     *
     * @param topY 顶端的高度图值
     * @param ownedAt 某层的 y 所属群系是否铺这条特征
     * @return 自上而下的各层 y，可能为空
     */
    public static List<Integer> lowerLayers(
            ColumnReader reader, Heightmap.Types type, int minY, int x, int z, int topY, Predicate<Integer> ownedAt) {
        List<Integer> layers = new ArrayList<>(2);
        int y = topY;
        for (int layer = 0; layer < MAX_LAYERS; layer++) {
            int next = findGround(reader, type, minY, x, z, y);
            if (next == NONE) {
                break;
            }
            if (ownedAt.test(next)) {
                layers.add(next);
            }
            y = next;
        }
        return layers;
    }

    /**
     * 一条高度图候选点对应的全部落点
     *
     * <p>第一个永远是原样的顶端，其余是 {@link #lowerLayers} 收下的各层
     *
     * @param at 高度图给出的位置
     * @return 至少一项
     */
    public static List<BlockPos> resolve(PlacementContext context, Heightmap.Types type, BlockPos at) {
        if (at.getY() < MIN_TOP_Y) {
            return List.of(at);
        }
        boolean chrono = context.generator() instanceof NoiseBasedChunkGenerator generator
                && ChronoDimensionProbe.isChrono(generator.generatorSettings().value());
        PlacedFeature feature = context.topFeature().orElse(null);
        if (!chrono || feature == null) {
            return List.of(at);
        }
        WorldGenLevel level = context.getLevel();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int x = at.getX();
        int z = at.getZ();
        List<Integer> lower = lowerLayers(
                (cx, cy, cz) -> level.getBlockState(cursor.set(cx, cy, cz)),
                type,
                context.getMinBuildHeight(),
                x,
                z,
                at.getY(),
                y -> owns(level.getBiome(cursor.set(x, y, z)), feature));
        if (lower.isEmpty()) {
            return List.of(at);
        }
        List<BlockPos> out = new ArrayList<>(lower.size() + 1);
        out.add(at);
        for (int y : lower) {
            out.add(new BlockPos(x, y, z));
        }
        if (DawnDuskTerminal.LOGGER.isTraceEnabled()) {
            DawnDuskTerminal.LOGGER.trace(
                    "{} gained {} lower layers under the island top {}", feature, lower.size(), at.getY());
        }
        return out;
    }

    private static boolean owns(Holder<Biome> biome, PlacedFeature feature) {
        return biome.value().getGenerationSettings().hasFeature(feature);
    }
}
