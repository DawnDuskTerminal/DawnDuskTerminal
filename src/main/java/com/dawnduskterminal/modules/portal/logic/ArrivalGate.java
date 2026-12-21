package com.dawnduskterminal.modules.portal.logic;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.portal.content.PortalFluidBlock;
import com.dawnduskterminal.modules.terrain.content.RosyGround;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import twilightforest.data.tags.BlockTagGenerator;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * 进入晨昏线维度时的到达门
 *
 * <p>结构与落点选择照暮色森林 4.8.3345 的 {@code twilightforest.world.TFTeleporter}：
 * 先复用附近可用的已有门，再依次按 {@code isIdealForPortal}、{@code isOkayForPortal}、
 * {@code isOkayForFallbackPortal} 选点建门，落点取门旁草圈的一格。
 * 门体是 4 乘 4 的草地台面，中心 2 乘 2 为门池，门池正下方补土，台面上方 4 乘 4 乘 5 清空，
 * 草圈顶面补植随机自然装饰。
 * 方块换成本维度的调色板对应物：草方块换成霞草，土换成霞土，门池为传送门流体。
 */
final class ArrivalGate {
    /** 选点扫描的水平半径，与 TFTeleporter.findPortalCoords 的 16 一致 */
    private static final int RANGE = 16;

    /**
     * 目标维度与来源维度的高度尺度一致，纵向权重取 1。暮色森林在目标不是主世界时取 0.5，
     * 会把纵向距离的零点移到来源高度的一半，洞穴里的候选因此比地表更近，入口会落到地下。
     */
    private static final double Y_FACTOR = 1.0D;

    private static final int FALLBACK_LAND_RANGE = 64;

    private ArrivalGate() {}

    record BuildResult(Vec3 landing, BlockPos portal) {}

    /**
     * 在 {@code origin} 所在位置附近建出到达门，返回实体的落脚点与门位
     *
     * @param origin 来源维度里实体的方块坐标
     */
    static BuildResult build(ServerLevel level, LivingEntity entity, BlockPos origin) {
        BlockPos clamped = level.getWorldBorder().clampToBounds(origin);
        Vec3 loc = Vec3.atCenterOf(clamped);
        Set<BlockPos> rejected = new HashSet<>();
        BlockPos existing = findPortal(
                level, loc, pos -> !rejected.contains(pos) && isUsablePool(level, pos, rejected), false, false);
        if (existing != null) {
            return new BuildResult(boundaryLanding(level, entity, existing), existing);
        }
        BlockPos spot = findPortal(level, loc, pos -> isIdealForPortal(level, pos));
        if (spot == null) {
            spot = findPortal(level, loc, pos -> isOkayForPortal(level, pos));
        }
        if (spot == null) {
            spot = findPortal(level, loc, pos -> isOkayForFallbackPortal(level, pos), true);
        }
        if (spot == null) {
            spot = findLandFallback(level, clamped);
        }
        if (spot == null) {
            spot = buildFallbackPlatform(level, clamped);
        }
        makePortalAt(level, spot);
        return new BuildResult(boundaryLanding(level, entity, spot), spot);
    }

    static Vec3 landingAt(ServerLevel level, LivingEntity entity, BlockPos portal) {
        return boundaryLanding(level, entity, portal);
    }

    private static BlockPos findPortal(ServerLevel level, Vec3 loc, Predicate<BlockPos> predicate) {
        return findPortal(level, loc, predicate, false, true);
    }

    private static BlockPos findPortal(ServerLevel level, Vec3 loc, Predicate<BlockPos> predicate, boolean inAir) {
        return findPortal(level, loc, predicate, inAir, true);
    }

    /**
     * 照 TFTeleporter.findPortalCoords：在半径 16 的方阵里逐列自上而下找候选，
     * 取与 {@code loc} 加权距离最近且通过判定的一格
     *
     * <p>{@code inAir} 为真时按 TFTeleporter 的回退分支在空气里下行，候选是空气格；
     * 为假时候选是空气段正下方那一格。{@code skipSea} 用于新门选点，跳过顶格为流体的海面列；
     * 已有门搜索必须关闭它，因为到达门本身就是传送门流体。
     */
    private static BlockPos findPortal(
            ServerLevel level, Vec3 loc, Predicate<BlockPos> predicate, boolean inAir, boolean skipSea) {
        int originX = Mth.floor(loc.x);
        int originZ = Mth.floor(loc.z);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        double best = -1.0D;
        BlockPos spot = null;
        for (int rx = originX - RANGE; rx <= originX + RANGE; rx++) {
            double xWeight = rx + 0.5D - loc.x;
            for (int rz = originZ - RANGE; rz <= originZ + RANGE; rz++) {
                double zWeight = rz + 0.5D - loc.z;
                // 先取区块再读高度图：未加载区块的 getHeight 会直接返回 minBuildHeight
                int scan = scanHeight(level, rx, rz);
                int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, rx, rz);
                if (surface <= level.getMinBuildHeight() || surface >= level.getMaxBuildHeight()) {
                    continue;
                }
                // 海面、湖面与含水层的顶格是流体；顶格下方也是流体的悬浮平台同样不算陆地
                BlockPos top = new BlockPos(rx, surface - 1, rz);
                if (skipSea
                        && (!level.getBlockState(top).getFluidState().isEmpty()
                                || !level.getBlockState(top.below())
                                        .getFluidState()
                                        .isEmpty())) {
                    continue;
                }
                for (int ry = scan; ry >= surface; ry--) {
                    pos.set(rx, ry, rz);
                    if (!inAir && !level.isEmptyBlock(pos)) {
                        continue;
                    }
                    if (inAir) {
                        while (ry > surface - 1 && level.isEmptyBlock(pos.set(rx, ry - 1, rz)) && predicate.test(pos)) {
                            ry--;
                        }
                        pos.set(rx, ry, rz);
                    } else {
                        while (ry > surface - 1 && level.isEmptyBlock(pos.set(rx, ry - 1, rz))) {
                            ry--;
                        }
                    }
                    double yWeight = ry + 0.5D - loc.y * Y_FACTOR;
                    double weight = xWeight * xWeight + yWeight * yWeight + zWeight * zWeight;
                    if ((best < 0.0D || weight < best) && predicate.test(pos)) {
                        best = weight;
                        spot = pos.immutable();
                    }
                }
            }
        }
        return spot;
    }

    /**
     * 三档选点都失败时，在较大范围内按高度图寻找一块可用的陆地。
     * 找不到陆地时返回 {@code null}，由 {@link #buildFallbackPlatform} 铺实心地基兜底。
     */
    private static BlockPos findLandFallback(ServerLevel level, BlockPos origin) {
        int step = 4;
        for (int ring = 0; ring <= FALLBACK_LAND_RANGE; ring += step) {
            for (int dx = -ring; dx <= ring; dx += step) {
                for (int dz = -ring; dz <= ring; dz += step) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    int x = origin.getX() + dx;
                    int z = origin.getZ() + dz;
                    level.getChunk(x >> 4, z >> 4);
                    int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    if (surface <= level.getMinBuildHeight() || surface >= level.getMaxBuildHeight()) {
                        continue;
                    }
                    BlockPos top = new BlockPos(x, surface - 1, z);
                    BlockState state = level.getBlockState(top);
                    if (!state.getFluidState().isEmpty() || !state.isSolid()) {
                        continue;
                    }
                    if (isIdealForPortal(level, top) || isOkayForPortal(level, top)) {
                        return top;
                    }
                }
            }
        }
        return null;
    }

    /**
     * 找不到陆地时的保底位置：取来源列的地表高度，在 4 乘 4 门座下铺一层实心地基。
     * 与 {@code PortalForcer.createPortal} 的兜底平台同一思路，任何情况下都返回可用门位。
     */
    private static BlockPos buildFallbackPlatform(ServerLevel level, BlockPos origin) {
        level.getChunk(origin.getX() >> 4, origin.getZ() >> 4);
        BlockPos height = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin);
        int targetY = height.getY() <= level.getMinBuildHeight() ? origin.getY() : height.getY();
        int y = Mth.clamp(targetY, level.getMinBuildHeight() + 2, level.getMaxBuildHeight() - 6);
        BlockPos base = new BlockPos(origin.getX(), y, origin.getZ());
        BlockState foundation = RosyGround.ROSY_DIRT.get().defaultBlockState();
        for (int dz = -1; dz <= 2; dz++) {
            for (int dx = -1; dx <= 2; dx++) {
                level.setBlockAndUpdate(base.offset(dx, -1, dz), foundation);
            }
        }
        return base;
    }

    /**
     * 扫描起点取最高非空小节之上的一格。暮色森林只到该小节顶格，地表恰好压在小节顶格时，
     * 那一列的地表会落在扫描范围之外，已有的到达门因而找不到、三档选点也会绕开这列。
     */
    private static int scanHeight(ServerLevel level, int x, int z) {
        LevelChunk chunk = level.getChunk(x >> 4, z >> 4);
        int index = chunk.getHighestFilledSectionIndex();
        int chunkHeight = index < 0 ? level.getMinBuildHeight() : level.getSectionYFromSectionIndex(index) * 16 + 16;
        return Math.min(level.getMaxBuildHeight() - 1, chunkHeight);
    }

    /** 照 TFTeleporter.isIdealForPortal：4 乘 4 的地面全是土类方块，上方全是可替换方块，且不含流体 */
    private static boolean isIdealForPortal(ServerLevel level, BlockPos pos) {
        for (int dz = -1; dz <= 2; dz++) {
            for (int dx = -1; dx <= 2; dx++) {
                for (int dy = 0; dy <= 5; dy++) {
                    BlockState state = level.getBlockState(pos.offset(dx, dy, dz));
                    if (state.is(BlockTags.FEATURES_CANNOT_REPLACE)
                            || !state.getFluidState().isEmpty()
                            || (dy == 0 && !state.is(BlockTags.DIRT))
                            || (dy >= 1 && !state.canBeReplaced())) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** 与暮色森林的 isOkayForPortal 相同，但入口只落在地表：地面必须是固体，不能是海面或水下 */
    private static boolean isOkayForPortal(ServerLevel level, BlockPos pos) {
        for (int dz = -1; dz <= 2; dz++) {
            for (int dx = -1; dx <= 2; dx++) {
                for (int dy = 0; dy <= 5; dy++) {
                    BlockState state = level.getBlockState(pos.offset(dx, dy, dz));
                    if (state.is(BlockTags.FEATURES_CANNOT_REPLACE)
                            || !state.getFluidState().isEmpty()
                            || (dy == 0 && !state.isSolid())
                            || (dy >= 1 && !state.canBeReplaced())) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** 回退选点只在空气格上建门，因此 4 乘 4 乘 6 的范围内不得有流体或不可替换方块 */
    private static boolean isOkayForFallbackPortal(ServerLevel level, BlockPos pos) {
        for (int dz = -1; dz <= 2; dz++) {
            for (int dx = -1; dx <= 2; dx++) {
                for (int dy = 0; dy <= 5; dy++) {
                    BlockState state = level.getBlockState(pos.offset(dx, dy, dz));
                    if (state.is(BlockTags.FEATURES_CANNOT_REPLACE)
                            || !state.getFluidState().isEmpty()
                            || !state.canBeReplaced()) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * 照 TFTeleporter.makePortalAt 的门体结构：草圈铺在 4 乘 4 台面上，门池占中心 2 乘 2，
     * 门池正下方只在原方块为土类、可替换方块或空气时补土，上方清出 4 乘 4 乘 5 的净空，
     * 草圈顶面补植自然装饰
     */
    private static void makePortalAt(ServerLevel level, BlockPos pos) {
        BlockState grass = RosyGround.ROSY_GRASS.get().defaultBlockState();
        for (int dz = -1; dz <= 2; dz++) {
            for (int dx = -1; dx <= 2; dx++) {
                if (inPool(dx, dz)) {
                    continue;
                }
                level.setBlockAndUpdate(pos.offset(dx, 0, dz), grass);
            }
        }
        BlockState dirt = RosyGround.ROSY_DIRT.get().defaultBlockState();
        for (int dz = 0; dz <= 1; dz++) {
            for (int dx = 0; dx <= 1; dx++) {
                BlockPos below = pos.offset(dx, -1, dz);
                if (below.getY() < level.getMinBuildHeight()) {
                    continue;
                }
                BlockState state = level.getBlockState(below);
                if (state.is(BlockTags.DIRT)
                        || state.is(BlockTags.REPLACEABLE)
                        || state.isAir()
                        || !state.getFluidState().isEmpty()) {
                    level.setBlockAndUpdate(below, dirt);
                }
            }
        }
        // 池边与池底一样不得直接压在流体上；缺支撑或下方是流体时补一层霞土
        for (int dz = -1; dz <= 2; dz++) {
            for (int dx = -1; dx <= 2; dx++) {
                if (inPool(dx, dz)) {
                    continue;
                }
                BlockPos below = pos.offset(dx, -1, dz);
                if (below.getY() < level.getMinBuildHeight()) {
                    continue;
                }
                BlockState state = level.getBlockState(below);
                if (!state.isFaceSturdy(level, below, Direction.UP)
                        || !state.getFluidState().isEmpty()) {
                    level.setBlockAndUpdate(below, dirt);
                }
            }
        }
        BlockState portal = PortalFluidBlock.BLOCK.get().defaultBlockState();
        for (int dz = 0; dz <= 1; dz++) {
            for (int dx = 0; dx <= 1; dx++) {
                level.setBlock(pos.offset(dx, 0, dz), portal, Block.UPDATE_CLIENTS);
            }
        }
        for (int dz = -1; dz <= 2; dz++) {
            for (int dx = -1; dx <= 2; dx++) {
                for (int dy = 1; dy <= 5; dy++) {
                    level.removeBlock(pos.offset(dx, dy, dz), false);
                }
            }
        }
        for (int dz = -1; dz <= 2; dz++) {
            for (int dx = -1; dx <= 2; dx++) {
                if (inPool(dx, dz)) {
                    continue;
                }
                level.setBlock(pos.offset(dx, 1, dz), randNatureBlock(level.getRandom()), Block.UPDATE_CLIENTS);
            }
        }
        DawnDuskTerminal.LOGGER.info(
                "DawnDuskTerminal arrival portal built at {} {} {}", pos.getX(), pos.getY(), pos.getZ());
    }

    private static boolean inPool(int dx, int dz) {
        return dx >= 0 && dx <= 1 && dz >= 0 && dz <= 1;
    }

    /** 照 TFTeleporter.randNatureBlock：从暮色森林的生成门装饰标签里随机取，缺省短草 */
    private static BlockState randNatureBlock(RandomSource random) {
        return BuiltInRegistries.BLOCK
                .getTag(BlockTagGenerator.GENERATED_PORTAL_DECO)
                .flatMap(tag -> tag.getRandomElement(random))
                .map(holder -> holder.value().defaultBlockState())
                .orElse(Blocks.SHORT_GRASS.defaultBlockState());
    }

    /**
     * 判断扫描到的传送门流体是否已构成一处可用的回程水池。晨昏线的天然海洋同样是传送门流体，
     * 只看方块种类会把海面当成已有的到达门，因此这里按水池判定确认水面有地基、被可种植方块
     * 围住，且水体大小不超过 {@link PortalShape#MAX_WATER}。判定失败的连通水体记入
     * {@code rejected}，避免整片海洋被逐格重复搜索。
     */
    private static boolean isUsablePool(ServerLevel level, BlockPos start, Set<BlockPos> rejected) {
        if (rejected.contains(start) || !level.getBlockState(start).is(PortalFluidBlock.BLOCK.get())) {
            return false;
        }
        Set<BlockPos> cells = new LinkedHashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        cells.add(start);
        queue.add(start);
        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            BlockPos floor = current.below();
            if (!level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)) {
                rejected.addAll(cells);
                return false;
            }
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos side = current.relative(direction);
                if (cells.contains(side)) {
                    continue;
                }
                if (level.getBlockState(side).is(PortalFluidBlock.BLOCK.get())) {
                    if (cells.size() >= PortalShape.MAX_WATER) {
                        rejected.addAll(cells);
                        return false;
                    }
                    cells.add(side);
                    queue.add(side);
                } else if (!PortalShape.isPlantable(level.getBlockState(side))
                        || !level.getBlockState(side.below()).getFluidState().isEmpty()) {
                    rejected.addAll(cells);
                    return false;
                }
            }
        }
        if (cells.size() < PortalShape.MIN_WATER) {
            rejected.addAll(cells);
            return false;
        }
        return cells.stream().anyMatch(pos -> PortalShape.isCompletePortalPart(level, pos));
    }

    /**
     * 照 TFTeleporter.getBoundaryPositions 与 placeInExistingPortal：在门池四周找出
     * 顶面完整、上方无碰撞的边框格，随机取一格作为落脚点；与实体碰撞则改用该列的地表高度
     */
    private static Vec3 boundaryLanding(ServerLevel level, LivingEntity entity, BlockPos start) {
        List<BlockPos> border = boundaryPositions(level, start);
        BlockPos cell = border.isEmpty() ? start : border.get(level.getRandom().nextInt(border.size()));
        Vec3 landing = Vec3.atBottomCenterOf(cell.above());
        if (!level.noCollision(entity, entity.getDimensions(entity.getPose()).makeBoundingBox(landing))) {
            landing = landing.with(
                    Direction.Axis.Y,
                    level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cell.getX(), cell.getZ()));
        }
        return landing;
    }

    private static List<BlockPos> boundaryPositions(ServerLevel level, BlockPos start) {
        List<BlockPos> result = new ArrayList<>();
        Set<BlockPos> checked = new HashSet<>();
        checked.add(start);
        checkAdjacent(level, start, checked, result);
        return result;
    }

    private static void checkAdjacent(ServerLevel level, BlockPos pos, Set<BlockPos> checked, List<BlockPos> result) {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockPos offset = pos.relative(facing);
            if (!checked.add(offset)) {
                continue;
            }
            BlockState state = level.getBlockState(offset);
            if (state.is(PortalFluidBlock.BLOCK.get())) {
                checkAdjacent(level, offset, checked, result);
            } else if (Block.isFaceFull(state.getCollisionShape(level, offset), Direction.UP)
                    && level.getBlockState(offset.above())
                            .getCollisionShape(level, offset.above())
                            .isEmpty()) {
                result.add(offset);
            }
        }
    }
}
