package com.dawnduskterminal.modules.creature.surface;

import com.dawnduskterminal.registry.DimensionRegistry;
import com.dawnduskterminal.world.LocalSpawnLimit;
import com.dawnduskterminal.world.StringSpawner;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.phys.Vec3;

/**
 * 液面异常的自然生成：海平面那一层液面上、附近有足够空腔的位置
 *
 * <h2>为什么不用原版刷怪器</h2>
 *
 * <p>液面异常不是生物（{@code SurfaceAnomaly} 直接继承 {@code Entity}）：它只是一颗控制地块的临时液面的
 * 控制器实体，没有碰撞箱、没有行为表，进不了群系刷怪表，也没有 {@code SpawnPlacements} 可挂。
 * 这与「弦」的情况相同（见 {@link StringSpawner}），所以同样自己扫列：原版那套闸门留下的只有距离，
 * 这里照抄原版刷怪区的两条距离判据——离玩家 24 格以上、离世界出生点 24 格以上。
 *
 * <h2>节拍与名额</h2>
 *
 * <p>每 {@value #INTERVAL} tick 一轮，每轮每名玩家 {@value #ATTEMPTS} 个候选列，抽中的列有半概率落下。
 * 名额不在这里数：{@code SurfaceAnomaly#spawnAt} 用 {@link LocalSpawnLimit} 按原版刷怪区统计同类数量，
 * 满额直接拒绝，见 {@code SurfaceAnomalyEntity.LOCAL_LIMIT}。
 */
public final class SurfaceAnomalySpawner {
    /** 每 100 tick 扫一轮 */
    private static final int INTERVAL = 100;

    /** 每轮每个玩家的候选列数 */
    private static final int ATTEMPTS = 6;

    /** 原版刷怪区的最近距离：刷怪点离玩家必须超过这么多格 */
    private static final double MIN_DISTANCE = 24.0D;

    /** 最远距离：再远玩家看不到，也没有意义 */
    private static final double MAX_DISTANCE = 64.0D;

    /** 原版同样把世界出生点附近 24 格排除在外 */
    private static final double SPAWN_POINT_CLEARANCE = 24.0D;

    /** 抽中的列落下前的那一次掷骰 */
    private static final float CHANCE = 0.5F;

    private SurfaceAnomalySpawner() {}

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % INTERVAL != 0) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            if (!level.dimension().equals(DimensionRegistry.CHRONO) || level.getDifficulty() == Difficulty.PEACEFUL) {
                continue;
            }
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator()) {
                    trySpawnAround(level, player);
                }
            }
        }
    }

    private static void trySpawnAround(ServerLevel level, ServerPlayer player) {
        RandomSource random = level.getRandom();
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double distance = MIN_DISTANCE + random.nextDouble() * (MAX_DISTANCE - MIN_DISTANCE);
            int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
            int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
            if (!level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            if (random.nextFloat() > CHANCE) {
                continue;
            }
            Vec3 at = new Vec3(x + 0.5D, level.getChunkSource().getGenerator().getSeaLevel(), z + 0.5D);
            if (at.distanceToSqr(player.position()) <= MIN_DISTANCE * MIN_DISTANCE
                    || level.getSharedSpawnPos().closerToCenterThan(at, SPAWN_POINT_CLEARANCE)) {
                continue;
            }
            if (SurfaceAnomalyEntity.spawnAt(level, at.x, at.z, true)) {
                return;
            }
        }
    }
}
