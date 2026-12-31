package com.dawnduskterminal.modules.portal.logic;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.machine.world.AntibuilderType2Field;
import com.dawnduskterminal.modules.terrain.content.RosyGround;
import com.dawnduskterminal.modules.terrain.content.TerrainStones;
import com.dawnduskterminal.registry.AttachmentRegistry;
import com.dawnduskterminal.registry.DimensionRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 暮色森林式的即时传送。碰到不稳定液体的第一个 tick 就直传另一维度（没有搜寻蓄力 没有冷却 没有中毒），
 * 到达时播原版下界传送门音效
 */
public final class PortalTeleporter {
    private static final String NO_SAFE_EXIT = "message.dawnduskterminal.portal.no_safe_exit";
    private static final String UNAVAILABLE = "message.dawnduskterminal.portal.dimension_unavailable";
    private static final Map<LivingEntity, FailedExit> FAILED_EXITS = new WeakHashMap<>();

    private static final class FailedExit {
        private final ResourceKey<Level> dimension;
        private final PortalRoute route;
        private final BlockPos anchor;
        private final Set<BlockPos> contacts = new HashSet<>();
        // 连续接触只更新最后接触时刻，不推迟重试期限，以免实体停留在门内时永远无法重试。
        private final long retryAt;
        private long lastContact;

        FailedExit(ServerLevel level, PortalRoute route, BlockPos source, BlockPos anchor) {
            this.dimension = level.dimension();
            this.route = route;
            this.anchor = anchor;
            contacts.add(source.immutable());
            lastContact = level.getGameTime();
            retryAt = lastContact + 40;
        }

        boolean suppresses(ServerLevel level, PortalRoute route, BlockPos source) {
            long now = level.getGameTime();
            if (dimension != level.dimension() || this.route != route || now >= retryAt || now > lastContact + 1) {
                return false;
            }
            // 连续接触期间，仅在首次触及新门格时核对其所属的门。
            if (!contacts.contains(source)) {
                if (anchor == null || !anchor.equals(PortalLinks.canonicalAnchor(level, source, route.block()))) {
                    return false;
                }
                contacts.add(source.immutable());
            }
            lastContact = now;
            return true;
        }
    }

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
        BlockPos source = sourcePos == null ? entity.blockPosition() : sourcePos;
        FailedExit previous = FAILED_EXITS.get(entity);
        if (previous != null && previous.suppresses(current, route, source)) return;
        BlockPos sourceAnchor =
                sourcePos == null ? null : PortalLinks.canonicalAnchor(current, sourcePos, route.block());
        ServerLevel target = current.getServer().getLevel(route.destination(current.dimension()));
        if (target == null) {
            reportFailedExit(entity, current, route, source, sourceAnchor, UNAVAILABLE);
            return;
        }
        PortalLinks links = PortalLinks.get(current);
        PortalLinks.Target partner = sourceAnchor == null ? null : links.partner(current, sourceAnchor);
        if (partner != null) {
            boolean valid =
                    partner.dimension().equals(target.dimension().location().toString())
                            && (route == PortalRoute.OVERWORLD
                                    ? PortalLinks.canonicalAnchor(target, partner.pos(), route.block()) != null
                                    : target.getBlockState(partner.pos()).is(route.block()));
            Vec3 linked = valid ? linkedLanding(target, entity, route, partner) : null;
            if (linked != null) {
                FAILED_EXITS.remove(entity);
                travel(entity, target, linked);
                return;
            }
            if (valid && route == PortalRoute.OVERWORLD) {
                reportFailedExit(entity, current, route, source, sourceAnchor, NO_SAFE_EXIT);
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
                reportFailedExit(entity, current, route, source, sourceAnchor, NO_SAFE_EXIT);
            } else {
                FAILED_EXITS.remove(entity);
                if (travel(entity, target, exit.landing())) {
                    bind(links, current, sourceAnchor, target, exit.portal(), route);
                }
            }
            return;
        }
        if (entering) {
            ArrivalGate.BuildResult result = ArrivalGate.build(target, entity, entity.blockPosition());
            if (result == null) {
                reportFailedExit(entity, current, route, source, sourceAnchor, NO_SAFE_EXIT);
                return;
            }
            FAILED_EXITS.remove(entity);
            if (travel(entity, target, result.landing())) {
                bind(links, current, sourceAnchor, target, result.portal(), route);
            }
            return;
        }
        Vec3 origin = entity.position();
        if (entity instanceof Player player) {
            PortalState state = player.getData(AttachmentRegistry.PORTAL_STATE);
            if (state.hasReturn()
                    && state.returnDim().equals(target.dimension().location().toString())) {
                origin = new Vec3(state.x(), state.y(), state.z());
            }
        }
        // 离开晨昏线维度时不得在目标维度写方块，搜索失败直接落在回程记录的原坐标
        FAILED_EXITS.remove(entity);
        travel(entity, target, findSafeLanding(target, entity, origin, false));
    }

    private static Vec3 linkedLanding(
            ServerLevel target, LivingEntity entity, PortalRoute route, PortalLinks.Target partner) {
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
            LivingEntity entity,
            ServerLevel level,
            PortalRoute route,
            BlockPos source,
            BlockPos anchor,
            String translation) {
        FAILED_EXITS.put(entity, new FailedExit(level, route, source, anchor));
        if (entity instanceof Player player) player.displayClientMessage(Component.translatable(translation), true);
    }

    private static boolean travel(LivingEntity entity, ServerLevel target, Vec3 landing) {
        var source = entity.level().dimension();
        Vec3 origin = entity.position();
        if (!entity.teleportTo(target, landing.x, landing.y, landing.z, Set.of(), entity.getYRot(), entity.getXRot())) {
            return false;
        }
        if (entity instanceof Player player
                && source.equals(Level.OVERWORLD)
                && target.dimension().equals(DimensionRegistry.CHRONO)) {
            player.setData(
                    AttachmentRegistry.PORTAL_STATE,
                    new PortalState(source.location().toString(), origin.x, origin.y, origin.z));
        }
        target.playSound(
                null, landing.x, landing.y, landing.z, SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 1.0F, 1.0F);
        return true;
    }

    /**
     * 搜索失败时，管理命令尝试建造平台，无法安全建造时返回 {@code null}。
     * 回程直接使用搜索原点，不写入任何方块。
     */
    public static Vec3 findSafeLanding(
            ServerLevel level, LivingEntity entity, Vec3 origin, boolean allowFallbackPlatform) {
        int baseX = Mth.floor(origin.x);
        int baseZ = Mth.floor(origin.z);
        long deadline = System.nanoTime() + LANDING_SEARCH_BUDGET_NANOS;
        Set<Long> loaded = new HashSet<>();
        loaded.add(ChunkPos.asLong(baseX >> 4, baseZ >> 4));
        level.getChunk(baseX >> 4, baseZ >> 4);
        Vec3 here = scanColumn(level, entity, baseX, baseZ);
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
                    Vec3 found = probe(level, entity, loaded, baseX + dx, baseZ + dz);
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
            return origin;
        }
        DawnDuskTerminal.LOGGER.warn("DawnDuskTerminal landing search found nothing, building a platform");
        return buildFallbackPlatform(level, entity, baseX, Mth.floor(origin.y), baseZ);
    }

    private static Vec3 probe(ServerLevel level, LivingEntity entity, Set<Long> loaded, int x, int z) {
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        if (loaded.add(ChunkPos.asLong(chunkX, chunkZ))) {
            level.getChunk(chunkX, chunkZ);
        }
        return scanColumn(level, entity, x, z);
    }

    private static Vec3 scanColumn(ServerLevel level, LivingEntity entity, int x, int z) {
        int minY = level.getMinBuildHeight() + 1;
        int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (surface <= minY) {
            return null;
        }
        if (surface < LANDING_MIN_Y || surface > LANDING_MAX_Y) {
            return null;
        }
        return checkedLanding(level, entity, new BlockPos(x, surface - 1, z));
    }

    private static Vec3 checkedLanding(ServerLevel level, LivingEntity entity, BlockPos ground) {
        if (!RouteExit.solid(level, ground)) {
            return null;
        }
        Vec3 landing = Vec3.atBottomCenterOf(ground.above());
        var box = entity.getDimensions(entity.getPose()).makeBoundingBox(landing);
        return ArrivalGate.hasClearance(level, entity, box) ? landing : null;
    }

    private static boolean canWritePlatformBlock(ServerLevel level, BlockPos pos, BlockState target) {
        BlockState current = level.getBlockState(pos);
        return PortalShape.canWrite(level, pos, current)
                && !AntibuilderType2Field.preventsChange(level, pos, current, target);
    }

    private static Vec3 buildFallbackPlatform(ServerLevel level, LivingEntity entity, int x, int y, int z) {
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
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState grass = RosyGround.ROSY_GRASS.get().defaultBlockState();
        BlockState dirt = RosyGround.ROSY_DIRT.get().defaultBlockState();
        BlockState stone = TerrainStones.CANOPY_STONE.get().defaultBlockState();
        for (BlockPos pos :
                BlockPos.betweenClosed(center.offset(-radius, 0, -radius), center.offset(radius, 4, radius))) {
            if (!canWritePlatformBlock(level, pos, air)) return null;
        }
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) continue;
                if (!canWritePlatformBlock(level, center.offset(dx, -1, dz), grass)
                        || !canWritePlatformBlock(level, center.offset(dx, -2, dz), dirt)
                        || !canWritePlatformBlock(level, center.offset(dx, -3, dz), stone)) {
                    return null;
                }
            }
        }
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) {
                    continue;
                }
                level.setBlockAndUpdate(center.offset(dx, -1, dz), grass);
                level.setBlockAndUpdate(center.offset(dx, -2, dz), dirt);
                level.setBlockAndUpdate(center.offset(dx, -3, dz), stone);
            }
        }
        for (int dy = 0; dy <= 4; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (!level.getBlockState(pos).isAir()) {
                        level.setBlockAndUpdate(pos, air);
                    }
                }
            }
        }
        return checkedLanding(level, entity, center.below());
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
