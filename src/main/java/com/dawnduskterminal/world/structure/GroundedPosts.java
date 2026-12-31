package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 群系小屋按承重情况补柱。每次 afterPlace 单独收集柱位，不跨结构或资源代次缓存。 */
final class GroundedPosts {
    private static final int MAX_GAP = 12;
    private static final Set<String> FAMILIES = Set.of(
            "canopy_mining_hut",
            "mangrove_mining_hut",
            "snowy_mining_hut",
            "ice_plains_mining_hut",
            "desert_mining_hut",
            "frozen_mining_hut");
    private final String family;
    private final Set<BlockPos> anchors = new HashSet<>();
    private final Map<BlockPos, Set<BoundingBox>> rooms = new HashMap<>();

    static boolean appliesTo(String family) {
        return FAMILIES.contains(family);
    }

    GroundedPosts(String family, PiecesContainer pieces) {
        this.family = family;
        // 同一房间的空气与实体分两遍放置，按包围盒去重。柱位上方第五格处于房间内。
        Set<BoundingBox> bounds = new HashSet<>();
        for (StructurePiece piece : pieces.pieces()) {
            if (!(piece instanceof PoolElementStructurePiece pool)) {
                continue;
            }
            BoundingBox box = piece.getBoundingBox();
            String id = pool.getElement().toString();
            if (id.contains("/post/column") && box.getXSpan() == 1 && box.getZSpan() == 1 && box.getYSpan() == 1) {
                anchors.add(new BlockPos(box.minX(), box.minY(), box.minZ()));
            } else if (id.contains("/room/") && box.getXSpan() <= 7 && box.getZSpan() <= 7) {
                bounds.add(box);
            }
        }
        for (BoundingBox box : bounds) {
            for (int y = box.minY() - 5; y <= box.maxY() - 5; y++) {
                for (BlockPos corner : corners(box, y)) {
                    if (anchors.contains(corner)) {
                        rooms.computeIfAbsent(corner, k -> new HashSet<>()).add(box);
                    }
                }
            }
        }
    }

    private static List<BlockPos> corners(BoundingBox box, int y) {
        return List.of(
                new BlockPos(box.minX(), y, box.minZ()),
                new BlockPos(box.minX(), y, box.maxZ()),
                new BlockPos(box.maxX(), y, box.minZ()),
                new BlockPos(box.maxX(), y, box.maxZ()));
    }

    void place(WorldGenLevel level, BoundingBox clip, BoundingBox box) {
        BlockPos marker = new BlockPos(box.minX(), box.minY(), box.minZ());
        if (!clip.isInside(marker) || !anchors.contains(marker)) {
            return;
        }
        BlockPos beam = marker.above(3);
        BlockState cap = level.getBlockState(beam);
        if (!cap.getFluidState().isEmpty() || !cap.isCollisionShapeFullBlock(level, beam) || cap.hasBlockEntity()) {
            return;
        }
        BlockPos bracket = marker.above(2);
        BlockState mount = level.getBlockState(bracket);
        if (!mount.isAir()
                && (!mount.isCollisionShapeFullBlock(level, bracket)
                        || mount.hasBlockEntity()
                        || !mount.getFluidState().isEmpty())) {
            return;
        }
        BlockPos first = mount.isAir() ? bracket : marker.above();
        int count = span(level, first);
        if (count == 0 || !clip.isInside(first.below(count - 1))) {
            return;
        }

        // 柱材取自单格模板，通常与梁相同。冰冻小屋的浮冰梁下使用蓝冰柱。
        var template = level.getLevel().getStructureManager().get(DawnDuskTerminal.id(family + "/post/column"));
        if (template.isEmpty()) {
            return;
        }
        var block = family.equals("frozen_mining_hut") && cap.is(Blocks.PACKED_ICE) ? Blocks.BLUE_ICE : cap.getBlock();
        var matches = template.get().filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), block);
        if (matches.size() != 1) {
            return;
        }
        BlockState material = matches.getFirst().state();
        if (material.isAir()
                || material.hasBlockEntity()
                || !material.getFluidState().isEmpty()) {
            return;
        }
        if (!needed(level, marker, material)) {
            return;
        }
        for (int i = count - 1; i >= 0; i--) {
            level.setBlock(first.below(i), material, 2);
        }
    }

    private static boolean foundation(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (!state.getFluidState().isEmpty()
                || state.hasBlockEntity()
                || state.canBeReplaced()
                || !state.isFaceSturdy(level, pos, Direction.UP)
                || !state.isCollisionShapeFullBlock(level, pos)) {
            return false;
        }
        return state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.DIRT)
                || state.is(Blocks.BEDROCK)
                || state.is(Blocks.CALCITE)
                || state.is(Blocks.TUFF)
                || state.is(Blocks.CLAY)
                || state.is(Blocks.DRIPSTONE_BLOCK)
                || state.is(Blocks.SMOOTH_BASALT)
                || state.is(Blocks.SANDSTONE)
                || state.is(Blocks.RED_SANDSTONE);
    }

    /** 先验证整段净空与落脚点，再一次性落柱。零表示贴地或不可接。 */
    private static int span(WorldGenLevel level, BlockPos first) {
        if (!level.getBlockState(first.above()).isFaceSturdy(level, first.above(), Direction.DOWN)) {
            return 0;
        }
        for (int distance = 0; distance <= MAX_GAP; distance++) {
            BlockPos pos = first.below(distance);
            if (level.isOutsideBuildHeight(pos)) {
                return 0;
            }
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()) {
                return foundation(level, pos, state) ? distance : 0;
            }
        }
        return 0;
    }

    private static boolean rock(WorldGenLevel level, int x, int y, int z) {
        var pos = new BlockPos(x, y, z);
        return !level.isOutsideBuildHeight(pos) && foundation(level, pos, level.getBlockState(pos));
    }

    // 评估其余候选点时将先前已落的柱子视为净空，避免先后顺序改变排序。
    private static int depth(WorldGenLevel level, BlockPos first, BlockState material) {
        for (int i = 0; i <= MAX_GAP; i++) {
            var pos = first.below(i);
            if (level.isOutsideBuildHeight(pos)) {
                break;
            }
            var state = level.getBlockState(pos);
            if (state.isAir() || state.is(material.getBlock())) {
                continue;
            }
            if (i > 0 && foundation(level, pos, state)) {
                return i;
            }
            break;
        }
        return -1;
    }

    /** 墙外连续三格高的岩土覆盖墙长的三分之二，才视为这一面嵌入岩壁。 */
    private static int solidSides(WorldGenLevel level, BoundingBox box, int y) {
        int total = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            boolean axisX = side.getAxis() == Direction.Axis.X;
            int startX = side == Direction.EAST ? box.maxX() : box.minX();
            int startZ = side == Direction.SOUTH ? box.maxZ() : box.minZ();
            int length = axisX ? box.getZSpan() : box.getXSpan();
            int hits = 0;
            for (int k = 0; k < length; k++) {
                int x = startX + side.getStepX() + (axisX ? 0 : k);
                int z = startZ + side.getStepZ() + (axisX ? k : 0);
                if (rock(level, x, y + 4, z) && rock(level, x, y + 5, z) && rock(level, x, y + 6, z)) {
                    hits++;
                }
            }
            if (hits * 3 >= length * 2) {
                total++;
            }
        }
        return total;
    }

    private static int budget(int area, int contact, int corners, int sides) {
        if (contact * 2 >= area || corners >= 3 || sides >= 2 || (sides == 1 && contact * 3 >= area)) {
            return 0;
        }
        if (sides > 0 || contact * 5 >= area || corners > 0) {
            return 1;
        }
        return 2;
    }

    private static int separation(BlockPos a, BlockPos b) {
        int dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    private boolean needed(WorldGenLevel level, BlockPos marker, BlockState material) {
        var adjacent = rooms.get(marker);
        if (adjacent == null) {
            return true;
        }
        // 共用角只要有一间房需要就保留，承重面积只计入柱托下连续两层岩土。
        int y = marker.getY();
        for (BoundingBox box : adjacent) {
            List<BlockPos> corners = corners(box, y);
            int supportedCorners = 0;
            var feet = new ArrayList<BlockPos>();
            for (int x = box.minX(); x <= box.maxX(); x++) {
                for (int z = box.minZ(); z <= box.maxZ(); z++) {
                    if (!rock(level, x, y + 1, z) || !rock(level, x, y, z)) {
                        continue;
                    }
                    BlockPos foot = new BlockPos(x, y, z);
                    if (corners.contains(foot)) {
                        supportedCorners++;
                    }
                    feet.add(foot);
                }
            }
            int area = box.getXSpan() * box.getZSpan();
            int count = budget(area, feet.size(), supportedCorners, solidSides(level, box, y));
            BlockPos chosen = null;
            for (int pick = 0; pick < count; pick++) {
                int top = Integer.MIN_VALUE;
                BlockPos best = null;
                // 优先选远离现有承重点的共用角；第二根尽量与第一根分开。
                for (BlockPos corner : corners) {
                    if (!anchors.contains(corner) || corner.equals(chosen)) {
                        continue;
                    }
                    int length = depth(level, corner.above(), material);
                    if (length < 1 && !corner.equals(marker)) {
                        continue;
                    }
                    int nearest = 100;
                    for (var foot : feet) {
                        nearest = Math.min(nearest, separation(corner, foot));
                    }
                    if (nearest <= 2) {
                        continue;
                    }
                    int score = 4 * Math.min(nearest, 20) + rooms.get(corner).size() * 5 - Math.max(length, 1);
                    if (chosen != null) {
                        score += 4 * separation(corner, chosen);
                    }
                    if (score > top) {
                        top = score;
                        best = corner;
                    }
                }
                if (best == null) {
                    break;
                }
                if (marker.equals(best)) {
                    return true;
                }
                chosen = best;
            }
        }
        return false;
    }
}
