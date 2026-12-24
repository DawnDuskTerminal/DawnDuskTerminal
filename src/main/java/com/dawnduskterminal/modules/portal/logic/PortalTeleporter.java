package com.dawnduskterminal.modules.portal.logic;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.terrain.content.RosyGround;
import com.dawnduskterminal.modules.terrain.content.TerrainStones;
import com.dawnduskterminal.registry.AttachmentRegistry;
import com.dawnduskterminal.registry.DimensionRegistry;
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

    public static final int LANDING_SEARCH_RADIUS = 320; // 20 区块半径 来源待核实
    public static final int LANDING_MIN_Y = 0;
    public static final int LANDING_MAX_Y = 128;

    private PortalTeleporter() {}

    public static void teleportEntity(LivingEntity entity) {
        teleportEntity(entity, PortalRoute.OVERWORLD);
    }

    public static void teleportEntity(LivingEntity entity, PortalRoute route) {
        teleportEntity(entity, route, null);
    }

    /**
     * @param sourcePos 实体接触的门方块位置；为 {@code null} 时不做成对绑定，走旧的落点搜索流程
     */
    public static void teleportEntity(LivingEntity entity, PortalRoute route, BlockPos sourcePos) {
        if (!(entity.level() instanceof ServerLevel current)) {
            return;
        }
        boolean entering = !current.dimension().equals(DimensionRegistry.CHRONO);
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
        PortalLinks links = PortalLinks.get(current);
        BlockPos sourceAnchor =
                sourcePos == null ? null : PortalLinks.canonicalAnchor(current, sourcePos, route.block());
        PortalLinks.Target partner = sourceAnchor == null ? null : links.partner(current, sourceAnchor);
        if (partner != null) {
            Vec3 linked = linkedLanding(target, entity, route, partner);
            if (linked != null) {
                FAILED_EXITS.remove(entity);
                travel(entity, target, linked);
                return;
            }
            links.unlink(current.dimension().location(), sourceAnchor);
        }
        if (route != PortalRoute.OVERWORLD) {
            double scale = route == PortalRoute.NETHER ? (entering ? 8.0 : 0.125) : 1.0;
            BlockPos origin =
                    target.getWorldBorder().clampToBounds(entity.getX() * scale, entity.getY(), entity.getZ() * scale);
            RouteExit.Exit exit = RouteExit.findOrCreate(target, origin, route, entity);
            if (exit == null) {
                reportFailedExit(entity, current, route, "message.dawnduskterminal.portal.no_safe_exit");
            } else {
                FAILED_EXITS.remove(entity);
                travel(entity, target, exit.landing());
                bind(links, current, sourceAnchor, target, exit.portal(), route);
            }
            return;
        }
        if (entering) {
            if (entity instanceof Player player) {
                // 记下从哪来，回程按这个坐标找落点，而不是按晨昏线里当前站的位置重新搜表面
                PortalBuilder.rememberOrigin(player);
            }
            ArrivalGate.BuildResult result = ArrivalGate.build(target, entity, entity.blockPosition());
            if (result == null) {
                reportFailedExit(entity, current, route, "message.dawnduskterminal.portal.no_safe_exit");
                return;
            }
            FAILED_EXITS.remove(entity);
            travel(entity, target, result.landing());
            bind(links, current, sourceAnchor, target, result.portal(), route);
            return;
        }
        double originX = entity.getX();
        double originZ = entity.getZ();
        int originY = (int) entity.getY();
        if (entity instanceof Player player) {
            PortalState state = player.getData(AttachmentRegistry.PORTAL_STATE);
            if (state.hasReturn()
                    && state.returnDim().equals(target.dimension().location().toString())) {
                originX = state.x();
                originZ = state.z();
                originY = Mth.floor(state.y());
            }
        }
        // 离开晨昏线维度时不得在目标维度写方块，搜索失败直接落在回程记录的原坐标
        travel(entity, target, findSafeLanding(target, originX, originZ, originY, false));
    }

    private static Vec3 linkedLanding(
            ServerLevel target, LivingEntity entity, PortalRoute route, PortalLinks.Target partner) {
        if (!partner.dimension().equals(target.dimension().location().toString())
                || !target.getBlockState(partner.pos()).is(route.block())) {
            return null;
        }
        return switch (route) {
            case OVERWORLD -> ArrivalGate.landingAt(target, entity, partner.pos());
            case TWILIGHT, NETHER -> RouteExit.landingAt(target, partner.pos(), entity, route);
        };
    }

    private static void bind(
            PortalLinks links,
            ServerLevel source,
            BlockPos sourceAnchor,
            ServerLevel target,
            BlockPos targetPortal,
            PortalRoute route) {
        if (sourceAnchor == null) {
            return;
        }
        BlockPos targetAnchor = PortalLinks.canonicalAnchor(target, targetPortal, route.block());
        if (targetAnchor == null) {
            return;
        }
        links.link(
                source.dimension().location(), sourceAnchor, target.dimension().location(), targetAnchor);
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
     *
     * <p>过门传送不再走这里：进入晨昏线维度时由 {@link ArrivalGate} 按暮色森林的选点与门体结构建出到达门，
     * 本方法只服务管理命令与管理命令之外的离开路径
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

    /**
     * 进入晨昏线维度时的到达门，结构与选点照暮色森林的生成门，见 {@link ArrivalGate}
     *
     * @param origin 来源维度里实体的方块坐标
     */
    public static Vec3 buildArrivalPortal(ServerLevel level, LivingEntity entity, BlockPos origin) {
        ArrivalGate.BuildResult result = ArrivalGate.build(level, entity, origin);
        return result == null ? null : result.landing();
    }
}
