package com.dawnduskterminal.modules.portal.logic;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.machine.world.AntibuilderType2Field;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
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
 * 方块换成本维度的调色板对应物：草方块换成霞草，土换成霞土，门池为不稳定液体。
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
            Vec3 landing = landingAt(level, entity, existing);
            if (landing != null) return new BuildResult(landing, existing);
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
        boolean platform = spot == null;
        if (platform) spot = findFallbackPlatform(level, clamped);
        if (spot == null || !canBuild(level, spot, entity, platform)) return null;
        makePortalAt(level, spot, platform);
        Vec3 landing = landingAt(level, entity, spot);
        return landing == null ? null : new BuildResult(landing, spot);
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
     * 已有门搜索必须关闭它，因为到达门本身就是不稳定液体。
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
                if (skipSea && !fitsPortalFootprint(level, rx, rz)) continue;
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

    private static boolean fitsPortalFootprint(ServerLevel level, int x, int z) {
        var border = level.getWorldBorder();
        return x - 1 >= border.getMinX()
                && x + 3 <= border.getMaxX()
                && z - 1 >= border.getMinZ()
                && z + 3 <= border.getMaxZ();
    }

    /**
     * 三档选点都失败时，在较大范围内按高度图寻找一块可用的陆地。
     * 找不到陆地时返回 {@code null}，由 {@link #findFallbackPlatform} 铺实心地基兜底。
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
                    if (!fitsPortalFootprint(level, x, z)) continue;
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
     * 地基、门座或净空范围内有受保护方块时，放弃建门。
     */
    private static BlockPos findFallbackPlatform(ServerLevel level, BlockPos origin) {
        level.getChunk(origin.getX() >> 4, origin.getZ() >> 4);
        BlockPos height = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, origin);
        int targetY = height.getY() <= level.getMinBuildHeight() ? origin.getY() : height.getY();
        int y = Mth.clamp(targetY, level.getMinBuildHeight() + 2, level.getMaxBuildHeight() - 6);
        BlockPos base = new BlockPos(origin.getX(), y, origin.getZ());
        if (!PortalShape.canWriteBox(level, base.offset(-1, -1, -1), base.offset(2, 5, 2))) return null;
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
        return fitsPortal(level, pos, state -> state.is(BlockTags.DIRT));
    }

    /** 与暮色森林的 isOkayForPortal 相同，但入口只落在地表：地面必须是固体，不能是海面或水下 */
    private static boolean isOkayForPortal(ServerLevel level, BlockPos pos) {
        return fitsPortal(level, pos, BlockState::isSolid);
    }

    /** 回退选点只在空气格上建门，因此 4 乘 4 乘 6 的范围内不得有流体或不可替换方块 */
    private static boolean isOkayForFallbackPortal(ServerLevel level, BlockPos pos) {
        return fitsPortal(level, pos, BlockState::canBeReplaced);
    }

    private static boolean fitsPortal(ServerLevel level, BlockPos pos, Predicate<BlockState> ground) {
        for (int dz = -1; dz <= 2; dz++) {
            for (int dx = -1; dx <= 2; dx++) {
                for (int dy = 0; dy <= 5; dy++) {
                    BlockPos cell = pos.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(cell);
                    if (!state.getFluidState().isEmpty()
                            || !(dy == 0 ? ground.test(state) : state.canBeReplaced())
                            || !PortalShape.canWrite(level, cell, state)) {
                        return false;
                    }
                }
                BlockPos below = pos.offset(dx, -1, dz);
                BlockState state = level.getBlockState(below);
                if (needsDirt(level, below, state, inPool(dx, dz)) && !PortalShape.canWrite(level, below, state)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** 在首次写入前检查反建场，并确认建门后四圈内至少有一处安全落点。 */
    private static boolean canBuild(ServerLevel level, BlockPos pos, LivingEntity entity, boolean platform) {
        BlockState dirt = RosyGround.ROSY_DIRT.get().defaultBlockState();
        BlockState grass = RosyGround.ROSY_GRASS.get().defaultBlockState();
        BlockState portal = PortalRoute.OVERWORLD.block().defaultBlockState();
        for (int dz = -1; dz <= 2; dz++) {
            for (int dx = -1; dx <= 2; dx++) {
                boolean pool = inPool(dx, dz);
                BlockPos cell = pos.offset(dx, 0, dz);
                BlockPos below = cell.below();
                BlockState floor = level.getBlockState(below);
                if ((platform || needsDirt(level, below, floor, pool))
                        && AntibuilderType2Field.preventsChange(level, below, floor, dirt)) return false;
                BlockState target = pool ? portal : grass;
                if (AntibuilderType2Field.preventsChange(level, cell, level.getBlockState(cell), target)) return false;
                for (int dy = 1; dy <= 5; dy++) {
                    BlockPos clear = cell.above(dy);
                    if (AntibuilderType2Field.preventsChange(
                            level, clear, level.getBlockState(clear), Blocks.AIR.defaultBlockState())) return false;
                }
            }
        }
        return landingAt(level, entity, pos, true) != null;
    }

    /**
     * 照 TFTeleporter.makePortalAt 的门体结构：草圈铺在 4 乘 4 台面上，门池占中心 2 乘 2，
     * 门池正下方只在原方块为土类、可替换方块或空气时补土，上方清出 4 乘 4 乘 5 的净空，
     * 草圈顶面补植自然装饰
     */
    private static void makePortalAt(ServerLevel level, BlockPos pos, boolean platform) {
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
        for (int dz = -1; dz <= 2; dz++) {
            for (int dx = -1; dx <= 2; dx++) {
                BlockPos below = pos.offset(dx, -1, dz);
                if (platform || needsDirt(level, below, level.getBlockState(below), inPool(dx, dz))) {
                    level.setBlockAndUpdate(below, dirt);
                }
            }
        }
        BlockState portal = PortalRoute.OVERWORLD.block().defaultBlockState();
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

    private static boolean needsDirt(ServerLevel level, BlockPos below, BlockState state, boolean interior) {
        if (!state.getFluidState().isEmpty()) return true;
        return interior
                ? state.is(BlockTags.DIRT) || state.is(BlockTags.REPLACEABLE) || state.isAir()
                : !state.isFaceSturdy(level, below, Direction.UP);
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
     * 判断扫描到的不稳定液体是否已构成一处可用的回程水池。晨昏线的天然海洋同样是不稳定液体，
     * 只看方块种类会把海面当成已有的到达门，因此这里按水池判定确认水面有地基、被可种植方块
     * 围住，且水体大小不超过 {@link PortalShape#MAX_WATER}。判定失败的连通水体记入
     * {@code rejected}，避免整片海洋被逐格重复搜索。
     */
    private static boolean isUsablePool(ServerLevel level, BlockPos start, Set<BlockPos> rejected) {
        if (rejected.contains(start) || !PortalShape.isUnstableLiquid(level.getBlockState(start))) {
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
                if (PortalShape.isUnstableLiquid(level.getBlockState(side))) {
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

    /** 优先选择门池边框，边框受阻时逐圈向外搜索，不得退回池内。 */
    static Vec3 landingAt(ServerLevel level, LivingEntity entity, BlockPos start) {
        return landingAt(level, entity, start, false);
    }

    private static Vec3 landingAt(ServerLevel level, LivingEntity entity, BlockPos start, boolean preview) {
        List<BlockPos> ring = new ArrayList<>();
        Set<BlockPos> checked = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        checked.add(start);
        queue.add(start);
        int water = 1;
        while (!queue.isEmpty()) {
            BlockPos pos = queue.remove();
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                BlockPos offset = pos.relative(facing);
                if (!checked.add(offset)) continue;
                if (preview
                        ? inPool(offset.getX() - start.getX(), offset.getZ() - start.getZ())
                        : PortalShape.isUnstableLiquid(level.getBlockState(offset))) {
                    if (++water > PortalShape.MAX_WATER) return null;
                    queue.add(offset);
                } else {
                    ring.add(offset);
                }
            }
        }
        var dimensions = entity.getDimensions(entity.getPose());
        AABB cleared = AABB.encapsulatingFullBlocks(start.offset(-1, 1, -1), start.offset(2, 5, 2));
        for (int distance = 1; distance <= 4; distance++) {
            List<Vec3> safe = new ArrayList<>();
            List<BlockPos> next = new ArrayList<>();
            for (BlockPos cell : ring) {
                BlockState ground = preview && cleared.contains(Vec3.atCenterOf(cell.above()))
                        ? RosyGround.ROSY_GRASS.get().defaultBlockState()
                        : level.getBlockState(cell);
                if (RouteExit.safeFloorMaterial(ground)
                        && Block.isFaceFull(ground.getCollisionShape(level, cell), Direction.UP)) {
                    Vec3 landing = Vec3.atBottomCenterOf(cell.above());
                    var box = dimensions.makeBoundingBox(landing);
                    if (preview) {
                        if (hasPlannedClearance(level, entity, box, cleared)) return landing;
                    } else if (hasClearance(level, entity, box)) {
                        safe.add(landing);
                    }
                }
                for (Direction facing : Direction.Plane.HORIZONTAL) {
                    BlockPos neighbor = cell.relative(facing);
                    if (checked.add(neighbor)) next.add(neighbor);
                }
            }
            if (!safe.isEmpty()) return safe.get(level.getRandom().nextInt(safe.size()));
            ring = next;
        }
        return null;
    }

    private static boolean hasPlannedClearance(ServerLevel level, LivingEntity entity, AABB box, AABB cleared) {
        if (!withinBounds(level, box) || !level.getEntityCollisions(entity, box).isEmpty()) return false;
        // 门座上方五格将被清空，实体伸出该范围的部分仍须按原地形检查。
        var outside = Shapes.join(Shapes.create(box), Shapes.create(cleared), BooleanOp.ONLY_FIRST);
        return outside.toAabbs().stream().allMatch(part -> hasClearance(level, entity, part));
    }

    private static boolean withinBounds(ServerLevel level, AABB box) {
        var border = level.getWorldBorder();
        return box.minY >= level.getMinBuildHeight()
                && box.maxY <= level.getMaxBuildHeight()
                && box.minX >= border.getMinX()
                && box.maxX <= border.getMaxX()
                && box.minZ >= border.getMinZ()
                && box.maxZ <= border.getMaxZ();
    }

    static boolean hasClearance(ServerLevel level, LivingEntity entity, AABB box) {
        return withinBounds(level, box)
                && level.noCollision(entity, box)
                && !level.containsAnyLiquid(box)
                && BlockPos.betweenClosedStream(box.deflate(1.0E-7D))
                        .noneMatch(p -> PortalRoute.from(level.getBlockState(p)) != null
                                || level.getBlockState(p).is(BlockTags.PORTALS)
                                || level.getBlockState(p).is(BlockTags.FIRE));
    }
}
