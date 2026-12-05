package com.dawnduskterminal.modules.portal.logic;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.portal.content.PortalFluidBlock;
import com.dawnduskterminal.modules.terrain.content.RosyGround;
import com.dawnduskterminal.modules.terrain.content.TerrainStones;
import com.dawnduskterminal.registry.ModAttachments;
import com.dawnduskterminal.registry.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 暮色森林式的即时传送。碰到传送门流体的第一个 tick 就直传另一维度（没有搜寻蓄力 没有冷却 没有中毒），
 * 到达时播原版下界传送门音效
 */
public final class PortalTeleporter {
    private static final Map<LivingEntity, FailedExit> FAILED_EXITS = new WeakHashMap<>();

    private record FailedExit(PortalRoute route, BlockPos source, long retryAt) {}

    private static final int MAX_CHUNK_LOADS = 64;
    /**
     * 落点搜索跑在主线程 每个未加载的区块都是一次同步生成
     * 只限区块数挡不住单块很慢的情况 再加一层软时间预算 超时就铺兜底平台
     */
    private static final long LANDING_SEARCH_BUDGET_NANOS = 8_000_000L; // 8 ms 估算值 待测

    private static final long ARRIVAL_SEARCH_BUDGET_NANOS = 4_000_000L; // 4 ms 估算值 待测
    public static final int LANDING_SEARCH_RADIUS = 320; // 20 区块半径 来源待核实
    public static final int LANDING_MIN_Y = 0;
    public static final int LANDING_MAX_Y = 128;

    private PortalTeleporter() {}

    public static void teleportEntity(LivingEntity entity) {
        teleportEntity(entity, PortalRoute.OVERWORLD);
    }

    public static void teleportEntity(LivingEntity entity, PortalRoute route) {
        if (!(entity.level() instanceof ServerLevel current)) {
            return;
        }
        boolean entering = !current.dimension().equals(ModDimensions.CHRONO);
        if (route == null || route.destination(current.dimension()) == null) return;
        FailedExit previous = FAILED_EXITS.get(entity);
        if (previous != null
                && previous.route() == route
                && previous.source().equals(entity.blockPosition())
                && current.getGameTime() < previous.retryAt()) return;
        ServerLevel target = current.getServer().getLevel(route.destination(current.dimension()));
        if (target == null) {
            reportFailedExit(entity, current, route, "message.dawnduskterminal.portal.dimension_unavailable");
            return;
        }
        if (route != PortalRoute.OVERWORLD) {
            double scale = route == PortalRoute.NETHER ? (entering ? 8.0 : 0.125) : 1.0;
            BlockPos origin =
                    target.getWorldBorder().clampToBounds(entity.getX() * scale, entity.getY(), entity.getZ() * scale);
            Vec3 exit = RouteExit.findOrCreate(target, origin, route, entity);
            if (exit == null) {
                reportFailedExit(entity, current, route, "message.dawnduskterminal.portal.no_safe_exit");
            } else {
                FAILED_EXITS.remove(entity);
                travel(entity, target, exit);
            }
            return;
        }
        double originX = entity.getX();
        double originZ = entity.getZ();
        int originY = (int) entity.getY();
        if (!entering && entity instanceof Player player) {
            PortalState state = player.getData(ModAttachments.PORTAL_STATE);
            if (state.hasReturn()
                    && state.returnDim().equals(target.dimension().location().toString())) {
                originX = state.x();
                originZ = state.z();
                originY = Mth.floor(state.y());
            }
        }
        // 回退平台铺的是霞草、霞土与苍穹石，属于晨昏线的落脚建筑
        // 离开晨昏线维度时不得在目标维度写方块，搜索失败直接落在回程记录的原坐标
        Vec3 landing = findSafeLanding(target, originX, originZ, originY, entering);
        if (entering) {
            if (entity instanceof Player player) {
                // 记下从哪来，回程按这个坐标找落点，而不是按晨昏线里当前站的位置重新搜表面
                PortalBuilder.rememberOrigin(player);
            }
            Vec3 arrived = buildArrivalPortal(target, landing);
            if (arrived != null) {
                landing = arrived;
            }
        }
        travel(entity, target, landing);
    }

    private static void reportFailedExit(
            LivingEntity entity, ServerLevel level, PortalRoute route, String translation) {
        FAILED_EXITS.put(entity, new FailedExit(route, entity.blockPosition(), level.getGameTime() + 40));
        if (entity instanceof Player player) player.displayClientMessage(Component.translatable(translation), true);
    }

    private static void travel(LivingEntity entity, ServerLevel target, Vec3 landing) {
        entity.teleportTo(target, landing.x, landing.y, landing.z, Set.of(), entity.getYRot(), entity.getXRot());
        target.playSound(
                null, landing.x, landing.y, landing.z, SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /**
     * 等价于 {@code findSafeLanding(level, originX, originZ, originY, true)}，用于进入晨昏线维度的管理命令
     */
    public static Vec3 findSafeLanding(ServerLevel level, double originX, double originZ, int originY) {
        return findSafeLanding(level, originX, originZ, originY, true);
    }

    /**
     * {@code allowFallbackPlatform} 为假时，搜索失败不回退成铺设平台，而是直接使用搜索原点，且不写任何方块
     */
    public static Vec3 findSafeLanding(
            ServerLevel level, double originX, double originZ, int originY, boolean allowFallbackPlatform) {
        int baseX = Mth.floor(originX);
        int baseZ = Mth.floor(originZ);
        long deadline = System.nanoTime() + LANDING_SEARCH_BUDGET_NANOS;
        Set<Long> loaded = new HashSet<>();
        loaded.add(ChunkPos.asLong(baseX >> 4, baseZ >> 4));
        level.getChunk(baseX >> 4, baseZ >> 4);
        Vec3 here = scanColumn(level, baseX, baseZ, originY);
        if (here != null) {
            return here;
        }
        search:
        for (int ring = 16; ring <= LANDING_SEARCH_RADIUS; ring += 16) {
            int step = 16;
            for (int dx = -ring; dx <= ring; dx += step) {
                for (int dz = -ring; dz <= ring; dz += step) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) < ring) {
                        continue;
                    }
                    if (System.nanoTime() >= deadline) {
                        break search;
                    }
                    long key = ChunkPos.asLong((baseX + dx) >> 4, (baseZ + dz) >> 4);
                    // 预算在这里严格检查：已经加载过的列不占新预算，否则一环内会远超上限
                    if (!loaded.contains(key) && loaded.size() >= MAX_CHUNK_LOADS) {
                        break search;
                    }
                    Vec3 found = probe(level, loaded, baseX + dx, baseZ + dz, originY);
                    if (found != null) {
                        DawnDuskTerminal.LOGGER.info(
                                "DawnDuskTerminal landing found at {} {} after {} chunks",
                                (int) found.x,
                                (int) found.y,
                                loaded.size());
                        return found;
                    }
                }
            }
        }
        if (!allowFallbackPlatform) {
            DawnDuskTerminal.LOGGER.warn(
                    "DawnDuskTerminal landing search found nothing, using the origin without building a platform");
            return new Vec3(originX, originY, originZ);
        }
        DawnDuskTerminal.LOGGER.warn("DawnDuskTerminal landing search found nothing, building a platform");
        return buildFallbackPlatform(level, baseX, originY, baseZ);
    }

    private static Vec3 probe(ServerLevel level, Set<Long> loaded, int x, int z, int originY) {
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        if (loaded.add(ChunkPos.asLong(chunkX, chunkZ))) {
            level.getChunk(chunkX, chunkZ);
        }
        return scanColumn(level, x, z, originY);
    }

    private static Vec3 scanColumn(ServerLevel level, int x, int z, int originY) {
        int minY = level.getMinBuildHeight() + 1;
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (surface <= minY) {
            return null;
        }
        if (surface < LANDING_MIN_Y || surface > LANDING_MAX_Y) {
            return null;
        }
        BlockPos pos = new BlockPos(x, surface, z);
        BlockPos ground = new BlockPos(x, surface - 1, z);
        if (!level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)) {
            return null;
        }
        if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
            return null;
        }
        if (!level.getBlockState(pos).getFluidState().isEmpty()) {
            return null;
        }
        return new Vec3(x + 0.5D, surface, z + 0.5D);
    }

    private static Vec3 buildFallbackPlatform(ServerLevel level, int x, int y, int z) {
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        int floor = Math.max(level.getMinBuildHeight() + 4, LANDING_MIN_Y);
        // 自然落点仍受 LANDING_MAX_Y 限制，但兜底平台要落在真实地表之上
        // 再按 128 夹一次会把人塞进高山内部，然后清出一个洞
        // 上界只按维度实际建造高度留 5 格净空，防止平台与清空循环越界
        int ceiling = Math.max(floor, level.getMaxBuildHeight() - 5);
        int landed = Mth.clamp(surface + 1, floor, ceiling);
        if (landed < LANDING_MIN_Y + 4) {
            landed = Mth.clamp(y, floor, ceiling);
        }
        BlockPos center = new BlockPos(x, landed, z);
        int radius = 6;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) {
                    continue;
                }
                level.setBlockAndUpdate(
                        center.offset(dx, -1, dz), RosyGround.ROSY_GRASS.get().defaultBlockState());
                level.setBlockAndUpdate(
                        center.offset(dx, -2, dz), RosyGround.ROSY_DIRT.get().defaultBlockState());
                level.setBlockAndUpdate(
                        center.offset(dx, -3, dz),
                        TerrainStones.CANOPY_STONE.get().defaultBlockState());
            }
        }
        for (int dy = 0; dy <= 4; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (!level.getBlockState(pos).isAir()) {
                        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
        return new Vec3(x + 0.5D, landed, z + 0.5D);
    }

    public static Vec3 buildArrivalPortal(ServerLevel level, Vec3 landing) {
        int reqX = Mth.floor(landing.x) + 2;
        int reqZ = Mth.floor(landing.z);
        int reqFloor = Mth.floor(landing.y) - 1;
        BlockPos.MutableBlockPos scan = new BlockPos.MutableBlockPos();
        for (int sx = -6; sx <= 6; sx++) {
            for (int sy = -4; sy <= 4; sy++) {
                for (int sz = -6; sz <= 6; sz++) {
                    scan.set(reqX + sx, reqFloor + 1 + sy, reqZ + sz);
                    if (level.getBlockState(scan).is(PortalFluidBlock.BLOCK.get())) {
                        return landing;
                    }
                }
            }
        }
        int minFloor = Math.max(level.getMinBuildHeight() + 2, LANDING_MIN_Y);
        int chosenX = Integer.MIN_VALUE;
        int chosenZ = 0;
        int chosenFloor = 0;
        long deadline = System.nanoTime() + ARRIVAL_SEARCH_BUDGET_NANOS;
        for (int ring = 0; ring <= 24 && chosenX == Integer.MIN_VALUE; ring += 4) {
            if (System.nanoTime() >= deadline) {
                break;
            }
            for (int dx = -ring; dx <= ring && chosenX == Integer.MIN_VALUE; dx += 4) {
                for (int dz = -ring; dz <= ring; dz += 4) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                        continue;
                    }
                    if (System.nanoTime() >= deadline) {
                        break;
                    }
                    int x = reqX + dx;
                    int z = reqZ + dz;
                    level.getChunk(x >> 4, z >> 4);
                    int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                    if (ground < minFloor || ground > reqFloor + 1) {
                        continue;
                    }
                    BlockPos feet = new BlockPos(x, ground + 1, z);
                    if (!level.getBlockState(feet).getFluidState().isEmpty()
                            || !level.getBlockState(feet.above())
                                    .getFluidState()
                                    .isEmpty()) {
                        continue;
                    }
                    chosenX = x;
                    chosenZ = z;
                    chosenFloor = ground;
                    break;
                }
            }
        }
        if (chosenX == Integer.MIN_VALUE) {
            chosenX = reqX;
            chosenZ = reqZ;
            chosenFloor = Math.max(reqFloor, minFloor);
        }
        int baseX = chosenX;
        int baseZ = chosenZ;
        int floorY = chosenFloor;
        BlockState portal = PortalFluidBlock.BLOCK.get().defaultBlockState();
        BlockState pad = TerrainStones.CANOPY_STONE.get().defaultBlockState();
        BlockState turf = RosyGround.ROSY_GRASS.get().defaultBlockState();
        BlockState soil = RosyGround.ROSY_DIRT.get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        int r = 4;
        for (int dx = -r; dx <= 2 + r; dx++) {
            for (int dz = -r; dz <= 2 + r; dz++) {
                for (int dy = 1; dy <= 4; dy++) {
                    BlockPos clear = new BlockPos(baseX + dx, floorY + dy, baseZ + dz);
                    if (!level.getBlockState(clear).isAir()) {
                        level.setBlockAndUpdate(clear, air);
                    }
                }
                BlockPos pos = new BlockPos(baseX + dx, floorY, baseZ + dz);
                if (level.getBlockState(pos).isAir()) {
                    level.setBlockAndUpdate(pos, pad);
                }
                if (level.getBlockState(pos.below()).isAir()) {
                    level.setBlockAndUpdate(pos.below(), pad);
                }
                if (level.getBlockState(pos.below(2)).isAir()) {
                    level.setBlockAndUpdate(pos.below(2), pad);
                }
            }
        }
        for (int dx = 0; dx < 2; dx++) {
            for (int dz = 0; dz < 2; dz++) {
                BlockPos top = new BlockPos(baseX + dx, floorY, baseZ + dz);
                level.setBlockAndUpdate(top, air);
                level.setBlockAndUpdate(top.below(), pad);
                level.setBlockAndUpdate(top.below(2), pad);
                level.setBlockAndUpdate(top, portal);
                level.setBlockAndUpdate(top.above(), air);
            }
        }
        for (int dx = -r; dx <= 2 + r; dx++) {
            for (int dz = -r; dz <= 2 + r; dz++) {
                if (dx >= 0 && dx < 2 && dz >= 0 && dz < 2) {
                    continue;
                }
                BlockPos pos = new BlockPos(baseX + dx, floorY, baseZ + dz);
                if (!level.getBlockState(pos.above()).isAir()) {
                    continue;
                }
                if (level.getBlockState(pos).is(pad.getBlock())) {
                    level.setBlockAndUpdate(pos, turf);
                    BlockPos below = pos.below();
                    if (level.getBlockState(below).is(pad.getBlock())) {
                        level.setBlockAndUpdate(below, soil);
                    }
                }
            }
        }
        DawnDuskTerminal.LOGGER.info("DawnDuskTerminal arrival portal built at {} {} {}", baseX, floorY, baseZ);
        return new Vec3(baseX - 1.5D, floorY + 1, baseZ + 1.0D);
    }
}
