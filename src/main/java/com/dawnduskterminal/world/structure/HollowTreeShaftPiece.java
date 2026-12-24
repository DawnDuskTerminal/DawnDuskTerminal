package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.registry.StructureRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import twilightforest.init.TFBlocks;

/**
 * 高大暮色橡树树干内部与下方向下延伸的一口竖井
 *
 * <p>井口那一格就是树干内部的地板：井腔的横截面、井壁与藤的位置全部照抄树干的几何，因此玩家从树干里爬下来
 * 时看到的是一条连续的通道。几何的出处与公式见 {@link HollowTreeShafts}。
 *
 * <p>件的包围盒从井底一路伸到树干顶，逐格规矩按层分两种：
 * <ul>
 *   <li>井口以下的每一层（{@link #depth()} 层）：井腔（{@code dist <= hollow}）清成空气，
 *       井壁（{@code dist == hollow + 1}）砌一层暮色橡木原木</li>
 *   <li>井口往上、直到树干顶那几层：只清井腔，不砌壁——那一段的原木圈是树干自己的</li>
 * </ul>
 * 井口往上那一段并非可有可无。树干的高度取自<b>中心那一列</b>的地表，坡地上的树干轮廓里可能还压着高于
 * 树根的地形，暮色森林自己不会去动它（树干只填外圈原木），于是树洞里贴着原地表会剩下一截霞草与霞土。
 * 这里把井腔一直清到树干顶，残留因此不会出现在洞里。
 *
 * <p>另外两条逐格规矩：
 * <ul>
 *   <li>藤：只摆在井腔的空气处，朝向与位置照抄树干——{@code dist == hollow} 且落在朝向上那一面，
 *       同一面横着三格；井道被水截断的地方就断在那里</li>
 *   <li>只替换<b>非空气、非流体</b>的方块：井道穿过洞穴时既不凭空补壁，也不把水抽干或填平；
 *       只往可写范围（当前区块）里落笔，与原版 {@code StructureStart#placeInChunk} 的约定一致</li>
 * </ul>
 */
public final class HollowTreeShaftPiece extends StructurePiece {
    private static final String HOLLOW_TAG = "hollow";

    private static final String VINE_TAG = "vine";

    private static final String DEPTH_TAG = "depth";

    /** 落笔标记，与原版结构件一致：只通知客户端 */
    private static final int PLACE_FLAGS = 2;

    /** 空腔半径，即树干里那节空腔的 {@code radius / 2} */
    private final int hollow;

    /** 藤挂在哪一面墙上，取值范围是四个水平朝向 */
    private final Direction vineDirection;

    /** 井口以下的层数，也就是井深；这一段带井壁，再往上是树干内部的空腔 */
    private final int depth;

    public HollowTreeShaftPiece(BoundingBox box, int hollow, Direction vineDirection, int depth) {
        super(StructureRegistry.HOLLOW_TREE_SHAFT.get(), 0, box);
        // 与原版结构件同一套朝向约定：件内的局部坐标从包围盒的 minX/minY/minZ 起算
        this.setOrientation(Direction.SOUTH);
        this.hollow = Math.max(0, hollow);
        this.vineDirection = vineDirection.getAxis().isHorizontal() ? vineDirection : Direction.SOUTH;
        this.depth = Mth.clamp(depth, 0, box.getYSpan());
    }

    public HollowTreeShaftPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(StructureRegistry.HOLLOW_TREE_SHAFT.get(), tag);
        this.hollow = Math.max(0, tag.getInt(HOLLOW_TAG));
        this.vineDirection = Direction.from2DDataValue(Mth.clamp(tag.getInt(VINE_TAG), 0, 3));
        this.depth = Mth.clamp(tag.getInt(DEPTH_TAG), 0, this.boundingBox.getYSpan());
    }

    /** 树干轮廓的半径。井的包围盒跨度是 {@code 2 * radius + 1} */
    public int radius() {
        return (this.boundingBox.getXSpan() - 1) / 2;
    }

    /** 井深，也就是井口以下、带井壁的层数 */
    public int depth() {
        return this.depth;
    }

    /** 井口那一格，也就是树干内部地板所在的高度 */
    public int mouthY() {
        return this.boundingBox.minY() + this.depth - 1;
    }

    /** 空腔半径，见 {@link HollowTreeShafts} */
    public int hollow() {
        return this.hollow;
    }

    /** 藤挂在哪一面墙上 */
    public Direction vineDirection() {
        return this.vineDirection;
    }

    /** 树干那套距离式：切比雪夫距离与曼哈顿距离各取一半，与 {@code HollowTreeTrunk} 逐格相同 */
    private static int trunkDistance(int ax, int az) {
        return (int) (Math.max(ax, az) + Math.min(ax, az) * 0.5D);
    }

    private static BlockState wallState() {
        // 树干本体用的就是这一种原木，井壁跟着用，井道才不显得是另一个人挖的
        return TFBlocks.TWILIGHT_OAK_LOG.get().defaultBlockState();
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt(HOLLOW_TAG, this.hollow);
        tag.putInt(VINE_TAG, this.vineDirection.get2DDataValue());
        tag.putInt(DEPTH_TAG, this.depth);
    }

    @Override
    public void postProcess(
            WorldGenLevel level,
            StructureManager manager,
            ChunkGenerator generator,
            RandomSource random,
            BoundingBox writeableBounds,
            ChunkPos chunkPos,
            BlockPos pivot) {
        int radius = this.radius();
        int clearance = HollowTreeShafts.mouthClearance(radius);
        int rows = Math.min(this.boundingBox.getYSpan(), this.depth + clearance);
        BlockState vineState =
                Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(this.vineDirection), true);
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int dy = 0; dy < rows; dy++) {
            boolean underMouth = dy < this.depth;
            boolean touched = false;
            for (int dx = 0; dx <= 2 * radius; dx++) {
                for (int dz = 0; dz <= 2 * radius; dz++) {
                    int dist = trunkDistance(Math.abs(dx - radius), Math.abs(dz - radius));
                    BlockState placed;
                    if (dist <= this.hollow) {
                        placed = air;
                    } else if (underMouth && dist == this.hollow + 1) {
                        placed = wallState();
                    } else {
                        placed = null;
                    }
                    if (placed != null) {
                        BlockPos pos = this.getWorldPos(dx, dy, dz);
                        if (writeableBounds.isInside(pos)) {
                            BlockState current = level.getBlockState(pos);
                            if (!current.isAir()
                                    && current.getFluidState().isEmpty()
                                    // 树冠的叶子会伸进树干上部，清掉就等于在树洞里开一个通天的洞
                                    && !current.is(BlockTags.LEAVES)) {
                                level.setBlock(pos, placed, PLACE_FLAGS);
                                touched = true;
                            }
                        }
                    }
                    if (this.isVineCell(dx, dz, dist, radius)) {
                        touched |= this.placeVine(level, writeableBounds, dx, dz, vineState, dy);
                    }
                }
            }
            if (!underMouth && !touched) {
                // 井口往上这几层就是为坡地残留的地形而清的：这一层已经干净，再往上一格不剩
                return;
            }
        }
    }

    /** 接住树干里那根藤：藤只摆在井腔的空气处，井道被水或洞穴截断的地方就断在那里 */
    private boolean placeVine(
            WorldGenLevel level, BoundingBox writeableBounds, int dx, int dz, BlockState vineState, int dy) {
        BlockPos pos = this.getWorldPos(dx, dy, dz);
        if (!writeableBounds.isInside(pos) || !level.getBlockState(pos).isAir()) {
            return false;
        }
        level.setBlock(pos, vineState, PLACE_FLAGS);
        return true;
    }

    /**
     * 这一格是不是树干挂藤的那一格
     *
     * <p>照抄 {@code HollowTreeTrunk#postProcess} 的那条条件：{@code dist == hollow}
     * <b>且</b>落在 {@code vineDirection} 那一面。距离式 {@code max + min * 0.5} 取整之后，
     * 同一面上有三格满足 {@code dist == hollow}（正中一格，外加左右两格斜邻），
     * 树干挂的就是这三格，因此井里的藤也必须横着三格，少一格就与树干接不上
     */
    private boolean isVineCell(int dx, int dz, int dist, int radius) {
        if (dist != this.hollow) {
            return false;
        }
        return this.vineDirection.getAxis() == Direction.Axis.X
                ? dx == radius + this.hollow * this.vineDirection.getStepX()
                : dz == radius + this.hollow * this.vineDirection.getStepZ();
    }
}
