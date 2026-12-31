package com.dawnduskterminal.world;

import com.dawnduskterminal.modules.creature.surface.SurfaceAnomalyEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * 按原版刷怪区统计单一类型的数量，供「有名额」的生成使用
 *
 * <h2>为什么按原版刷怪区数</h2>
 *
 * <p>原版限制的是每个玩家的刷怪区：{@code NaturalSpawner.SpawnState} 数的是加载中敌对生物，
 * {@code cannotSpawn} 判的是刷怪区预算。要仿照原版卡单一类型的名额，就必须数同一个范围——
 * {@value #SPAWN_RANGE} 格、以<b>每个玩家</b>为心，而不是整张地图或整个维度。
 * 按整个维度数会让相隔两千格的两位玩家抢同一份名额；按一个小盒子数则与原版的刷怪区无关。
 *
 * <p>命中判据用实体的区块中心与原版刷怪区比较，与原版 {@code NaturalSpawner#isRightDistanceToPlayerAndSpawnPoint}
 * 的 24 格下限同量级；这一条与 {@code ChunkMap#getPlayersCloseForSpawning} 取的是同一批玩家。
 *
 * <h2>同一 tick 内连开</h2>
 *
 * <p>计数每 tick 只做一次：同一 tick 里的询问读缓存。新实体落地（{@code EntityJoinLevelEvent} 且不是从存档
 * 读回）时整份缓存作废，于是同一 tick 里刚放进去的那一只立刻计入，连开不会突破名额。
 * 打掉一只之后最多等一个 tick 就又能补上。
 */
public final class LocalSpawnLimit {
    /** 原版刷怪区的水平半径，与 {@code NaturalSpawner} 的刷怪区同量级 */
    private static final int SPAWN_RANGE = 128;

    /** 每次查实体时给包围盒留的余量，命中与否最后由区块中心距离决定 */
    private static final int SEARCH_SLACK = 8;

    private static final Map<ServerLevel, Counts> CACHED_COUNTS = new WeakHashMap<>();

    /** 一个维度在一个游戏刻内的统计结果 */
    private record Counts(long tick, Map<Class<?>, Map<UUID, Integer>> byType) {}

    private LocalSpawnLimit() {}

    /** 服务器会话安全结束后清空各维度的计数；异常停服时保留，见 {@code DdtServerEvents#finishServerSession} */
    public static void clear() {
        CACHED_COUNTS.clear();
    }

    /**
     * 新实体落地即作废计数缓存
     *
     * <p>只认不是从存档读回的实体：区块加载会一次性读回成千上万个实体，那种场合数出来的结果本来就要重算，
     * 逐只作废只是白费。刷怪与召唤走的都是这一条
     */
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (event.getEntity() instanceof Mob || event.getEntity() instanceof SurfaceAnomalyEntity) {
            CACHED_COUNTS.remove(level);
        }
    }

    /** 该位置附近还放不放得下一只；见类注释 */
    public static <T extends Entity> boolean hasRoom(
            ServerLevel level, BlockPos pos, Class<T> type, int limit, Predicate<T> counted) {
        return hasRoom(
                level,
                level.getChunkSource().chunkMap.getPlayersCloseForSpawning(new ChunkPos(pos)),
                pos,
                type,
                limit,
                counted);
    }

    /**
     * 名额判定的本体：拿给定的玩家列表来数
     *
     * <p>{@code GameTest} 里造不出真正挂在区块图上的玩家，因此单独留这个入口给用例；
     * 实机永远走上面那一个，玩家名单来自 {@code ChunkMap#getPlayersCloseForSpawning}
     */
    public static <T extends Entity> boolean hasRoom(
            ServerLevel level,
            List<? extends Player> players,
            BlockPos pos,
            Class<T> type,
            int limit,
            Predicate<T> counted) {
        if (players.isEmpty()) {
            return false;
        }
        Counts counts = CACHED_COUNTS.get(level);
        if (counts == null || counts.tick() != level.getGameTime()) {
            counts = new Counts(level.getGameTime(), new HashMap<>());
            CACHED_COUNTS.put(level, counts);
        }
        Map<UUID, Integer> playerCounts = counts.byType().computeIfAbsent(type, ignored -> new HashMap<>());
        for (Player player : players) {
            int count = playerCounts.computeIfAbsent(
                    player.getUUID(),
                    ignored -> level.getEntitiesOfClass(
                                    type,
                                    player.getBoundingBox()
                                            .inflate(
                                                    SPAWN_RANGE + SEARCH_SLACK,
                                                    level.getHeight(),
                                                    SPAWN_RANGE + SEARCH_SLACK),
                                    entity -> entity.isAlive()
                                            && counted.test(entity)
                                            && Mth.square(entity.chunkPosition().getMiddleBlockX() - player.getX())
                                                            + Mth.square(entity.chunkPosition()
                                                                            .getMiddleBlockZ()
                                                                    - player.getZ())
                                                    < SPAWN_RANGE * SPAWN_RANGE)
                            .size());
            if (count >= limit) {
                return false;
            }
        }
        return true;
    }
}
