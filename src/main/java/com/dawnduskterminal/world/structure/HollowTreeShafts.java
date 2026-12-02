package com.dawnduskterminal.world.structure;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import twilightforest.world.components.structures.hollowtree.HollowTreeTrunk;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 高大暮色橡树下方的竖井：造不造、井底落在哪一层，都在这里决定
 *
 * <p>树干是暮色森林结构 {@code twilightforest:hollow_tree} 的件 {@code HollowTreeTrunk}。它内部本来就是
 * 一节竖直的空腔，空腔某一边的内壁上挂着一根藤；空腔的形状由下面这条距离式给出，本类按树干件的包围盒把它
 * 复算一遍，好让竖井与树干严丝合缝：
 * <ul>
 *   <li>树干件的包围盒每一边都比树干轮廓宽一格，因此 {@code radius = (跨度 - 3) / 2}</li>
 *   <li>{@code dist = max(ax, az) + min(ax, az) * 0.5}，取整后与树干逐格一致</li>
 *   <li>空腔半径 {@code hollow = radius / 2}；树干填原木的地方是 {@code hollow < dist <= radius}，
 *       所以空腔的第一层壁面就是 {@code dist == hollow + 1}</li>
 *   <li>藤挂在 {@code dist == hollow} 那一圈上，<b>且</b>落在 {@code vineDirection} 那一面：
 *       距离式取整后同一面上有三格满足（正中一格加左右两格），树干挂的就是这一整条，不是一个点</li>
 * </ul>
 * 暮色森林改动 {@code HollowTreeTrunk#postProcess} 时，以上四条要跟着改。
 *
 * <h2>井口的清理高度</h2>
 *
 * <p>件不只盖住井，它还往上多盖 {@link #mouthClearance(int)} 层。
 * 树干的高度取自<b>中心那一列</b>的地表，坡地上的树干轮廓里可能还压着高于树根的地形；
 * 暮色森林自己不动它（树干只填外圈原木），于是树洞里贴着原地表会剩下一截霞草与霞土。
 * 轮廓最宽 {@code 2 * (radius + 1) + 1} 格，坡地最多把它抬高 {@code radius + 1} 格，
 * 因此这几层足够，不必顺着整根树干往上扫。
 *
 * <h2>井底的取值范围</h2>
 *
 * <p>井底用 Y 坐标取：{@code [4, 井口 y - 16]} 上均匀分布，井口那一层是树根所在的地表。
 * 下界 4 是基岩层之上第一格——地表规则把 y=0 铺满基岩、y=1 到 y=3 逐层变稀，井格到 4 为止，一块基岩都不碰。
 * 上界 {@code 井口 y - 16} 保证井深不浅于 16 格。井口离基岩不到 16 格时这一段取不出值，这棵树就不挖井。
 */
public final class HollowTreeShafts {
    /** 地表规则把 y=0 铺满基岩、y=1 到 y=3 逐层变稀，y=4 起才必是普通岩层（见 {@code docs/设定/主要设定.md}） */
    public static final int BEDROCK_TOP_Y = 4;

    /** 井深的下限：井底至少要比井口低这么多格 */
    public static final int MIN_DROP = 16;

    /**
     * 井口往上还要清几层，见 {@link #mouthClearance(int)}
     *
     * <p>树干轮廓最宽 {@code 2 * (radius + 1) + 1} 格，坡地最多把它抬高 {@code radius + 1} 格，
     * 再留三格余量给岩坎与凹槽。井口往上只清这几层，不会把整根树干扫一遍
     */
    private static final int MOUTH_CLEARANCE_EXTRA = 4;

    /** 二分之一的树才有井 */
    public static final int ONE_IN_TWO = 2;

    /** 树干轮廓的跨度是 {@code 2 * radius + 1}，包围盒每一边再宽一格，所以树干件的跨度是 {@code 2 * radius + 3} */
    private static final int TRUNK_SPAN_EXTRA = 3;

    /** 与暮色森林 {@code HollowTreePiece#getInterChunkDecoRNG} 相同的两个乘数，藤的朝向要靠它对齐 */
    private static final long DECO_SEED_X = 321534781L;

    private static final long DECO_SEED_Z = 756839L;

    private HollowTreeShafts() {}

    /** 井口往上要清的层数：坡地在这个轮廓里最多抬高 {@code radius + 1} 格，再留三格余量 */
    public static int mouthClearance(int radius) {
        return radius + MOUTH_CLEARANCE_EXTRA;
    }

    /**
     * 给一棵树造井；这棵树不挖井、或者井口离基岩不到 {@link #MIN_DROP} 格时返回 {@code null}
     *
     * <p>随机数由世界种子与树干包围盒单独生成，既不打乱树干自己的随机流，也保证同一棵树每次算出的结果相同：
     * 区块重新生成、存档读回都不会变卦。
     *
     * @param trunkBox 树干件（{@code HollowTreeTrunk}）的包围盒，{@code minY} 就是井口那一层
     * @param seed 世界种子，与 {@code Structure.GenerationContext#seed} 相同
     */
    @Nullable
    public static HollowTreeShaftPiece maybeBuild(BoundingBox trunkBox, long seed) {
        int span = trunkBox.getXSpan();
        if (span != trunkBox.getZSpan() || (span - TRUNK_SPAN_EXTRA) % 2 != 0) {
            return null;
        }
        int radius = (span - TRUNK_SPAN_EXTRA) / 2;
        if (radius < 1) {
            return null;
        }
        int mouthY = trunkBox.minY();
        int shallowestBottom = mouthY - MIN_DROP;
        if (shallowestBottom < BEDROCK_TOP_Y) {
            return null;
        }
        RandomSource random = decoRandom(seed, trunkBox);
        if (random.nextInt(ONE_IN_TWO) != 0) {
            return null;
        }
        // 井底：从基岩层之上第一格到「井口往下 16 格」之间均匀取
        int bottomY = BEDROCK_TOP_Y + random.nextInt(shallowestBottom - BEDROCK_TOP_Y + 1);
        int centerX = trunkBox.minX() + radius + 1;
        int centerZ = trunkBox.minZ() + radius + 1;
        // 件的上界只到井口往上那几层：井口那一截残留的地形就在这几层里，见 HollowTreeShaftPiece
        BoundingBox box = new BoundingBox(
                centerX - radius,
                bottomY,
                centerZ - radius,
                centerX + radius,
                mouthY + mouthClearance(radius) - 1,
                centerZ + radius);
        return new HollowTreeShaftPiece(box, radius / 2, vineDirection(trunkBox, seed), mouthY - bottomY);
    }

    /**
     * 井里的藤该挂在哪一面：与树干自己挂藤的那一面相同
     *
     * <p>树干在 {@code HollowTreeTrunk#postProcess} 里用装饰随机数的<b>第一次取用</b>挑朝向，
     * 这里按同一条种子式、同样取第一次，因此两边必然落在同一面墙上。暮色森林改这条公式时，这里要跟着改
     */
    public static Direction vineDirection(BoundingBox trunkBox, long seed) {
        return Direction.from2DDataValue(decoRandom(seed, trunkBox).nextInt(4));
    }

    /** 树干那套装饰随机数 */
    private static RandomSource decoRandom(long seed, BoundingBox trunkBox) {
        return new XoroshiroRandomSource((seed + trunkBox.minX() * DECO_SEED_X) ^ (trunkBox.minZ() * DECO_SEED_Z));
    }

    /**
     * 从一件已经装好的树干件造井，把它补进同一份列表
     *
     * <p>拿到的列表里没有树干件（件被别的模组换掉了、或者列表还是空的）时什么也不做。列表为空时连
     * {@code build()} 都不能碰：{@code StructurePiecesBuilder#build} 会去算包围盒，空列表直接抛异常。
     *
     * @return 补进去的井，没有补则返回 {@code null}
     */
    @Nullable
    public static HollowTreeShaftPiece attach(StructurePiecesBuilder builder, long seed) {
        if (builder.isEmpty()) {
            return null;
        }
        HollowTreeShaftPiece shaft = shaftFor(builder.build().pieces(), seed);
        if (shaft != null) {
            builder.addPiece(shaft);
        }
        return shaft;
    }

    /**
     * 在一份件列表里找树干，按它的包围盒造井
     *
     * <p>树苗生长那条路径拿到的是一份已经装好的列表（{@code StructureStart#getPieces}），所以单独留这个入口；
     * 列表里没有树干件时返回 {@code null}
     */
    @Nullable
    public static HollowTreeShaftPiece shaftFor(List<StructurePiece> pieces, long seed) {
        for (StructurePiece piece : pieces) {
            if (piece instanceof HollowTreeTrunk trunk) {
                return maybeBuild(trunk.getBoundingBox(), seed);
            }
        }
        return null;
    }
}
