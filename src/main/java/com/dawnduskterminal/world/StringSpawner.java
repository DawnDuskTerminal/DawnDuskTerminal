package com.dawnduskterminal.world;

import com.dawnduskterminal.modules.creature.surface.StringEntity;
import com.dawnduskterminal.modules.creature.surface.content.Strings;
import com.dawnduskterminal.registry.DimensionRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;

/**
 * 「弦」的自然生成：在不稳定液体的液面上、头顶是空气的位置刷出
 *
 * <h2>为什么不用原版刷怪器</h2>
 *
 * <p>原版地面刷怪的落点来自固体地面高度图，水生刷怪只认 {@code minecraft:water} 标签；
 * 不稳定液体既不是固体也不在原版水标签里，两种刷怪器都不会看它一眼。修改
 * {@code MobSpawnSettings} 也只能让实体出现在岸边，不会出现在水面，所以这里自己扫列。
 *
 * <h2>扫描方式</h2>
 *
 * <p>{@link Heightmap.Types#WORLD_SURFACE} 把流体也算作非空气，它的高度正好是液面之上的第一格空气。
 * 因此取一列的高度、检查下面那一格是不稳定液体、这一格是空气，就是一个合法的生成点。
 * 每 5 秒对每个玩家最多找十个列，命中的列有半概率生成，附近已有五只就不再刷。
 *
 * <p>自然生成只出滑行型；低空飞行型与游动型只能由滑行型分裂出来（见 {@code StringEntity}）
 *
 * <h2>雨天：飞行型露天生成</h2>
 *
 * <p>晨昏线维度下雨时，原版刷怪器在露天格子上被整个压掉（见 {@link ChronoRainSpawns}），
 * 于是这一轮再加一趟：在附近任意一列的地表之上六到十六格、必须连着 {@link ChronoRain#isExposed}
 * 判定（露天、所在群系会下雨、此刻正在下雨）的位置刷低空飞行型。它不要求脚边有不稳定液体——
 * 雨天的飞行型本来就不受流体区域约束（见 {@code StringEntity#isRainFreeFlight}），
 * 所以从露天地面飘出来的那一只不必先找一片湖。
 *
 * <p>这一批带雨天出生标记（{@code StringEntity#setRainSpawned}），雨停之后自己收场：
 * 归位期间回到液面上空就转成普通飞行型，回不去就消散（见 {@code StringEntity#tickRainClear}）。
 * 收场由每只自己判，不在雨停那一刻统一扫——那样要为判定加载区块。
 */
public final class StringSpawner {
    /** 每 100 tick 扫一轮 */
    private static final int INTERVAL = 100;
    /** 每轮每个玩家的候选列数 */
    private static final int ATTEMPTS = 10;
    /** 距离玩家 12 到 44 格，太近会在脸上刷出来，太远没有意义 */
    private static final double MIN_DISTANCE = 12.0D;

    private static final double MAX_DISTANCE = 44.0D;
    /** 每名玩家原版刷怪区内的上限，口径见 {@link LocalSpawnLimit} */
    private static final int MAX_IN_SPAWN_AREA = 5;

    /** 雨天飞行型刷在地表之上多少格，含上下界 */
    private static final int FLYER_MIN_HEIGHT = 6;

    private static final int FLYER_MAX_HEIGHT = 16;

    private StringSpawner() {}

    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % INTERVAL != 0) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            if (!level.dimension().equals(DimensionRegistry.CHRONO)) {
                continue;
            }
            if (level.getDifficulty() == Difficulty.PEACEFUL) {
                continue;
            }
            boolean raining = ChronoRain.isRainy(level);
            for (ServerPlayer player : level.players()) {
                if (!player.isSpectator()) {
                    trySpawnAround(level, player);
                    if (raining && !ChronoRain.isWhiteLand(level.getBiome(player.blockPosition()))) {
                        trySpawnFlyerAround(level, player);
                    }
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
            int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            if (surfaceY <= level.getMinBuildHeight() || surfaceY >= level.getMaxBuildHeight()) {
                continue;
            }
            BlockPos fluidPos = new BlockPos(x, surfaceY - 1, z);
            if (ChronoRain.isWhiteLand(level.getBiome(fluidPos.above()))) continue;
            FluidState fluid = level.getFluidState(fluidPos);
            if (!StringEntity.isUnstableLiquid(fluid)) {
                continue;
            }
            BlockPos spawnPos = new BlockPos(x, surfaceY, z);
            BlockState at = level.getBlockState(spawnPos);
            if (!at.isAir() || !level.getBlockState(spawnPos.above()).isAir()) {
                continue;
            }
            if (random.nextFloat() > 0.5F) {
                continue;
            }
            if (!LocalSpawnLimit.hasRoom(level, spawnPos, StringEntity.class, MAX_IN_SPAWN_AREA, string -> true)) {
                continue;
            }
            StringEntity entity = Strings.STRING.get().create(level);
            if (entity == null) {
                return;
            }
            double y = surfaceY - 1 + fluid.getHeight(level, fluidPos) + StringEntity.SURFACE_OFFSET;
            entity.moveTo(x + 0.5D, y, z + 0.5D, random.nextFloat() * 360.0F, 0.0F);
            entity.finalizeSpawn(
                    level, level.getCurrentDifficultyAt(entity.blockPosition()), MobSpawnType.NATURAL, null);
            if (!level.noCollision(entity)) {
                continue;
            }
            level.addFreshEntity(entity);
            return;
        }
    }

    /**
     * 雨天的那一趟：在露天的空气里刷低空飞行型
     *
     * <p>高度取 {@link Heightmap.Types#WORLD_SURFACE}（流体也算地表），再往上抬
     * {@value #FLYER_MIN_HEIGHT} 到 {@value #FLYER_MAX_HEIGHT} 格：这个高度既在露天，又已经离开树冠，
     * 刷出来不会当场贴脸。落点要求连着两格空气（飞行型的碰撞箱宽 1.8 格，但注册尺寸
     * 只是占位，真正的尺寸按体型算，所以至少得留出两格竖直空间），并且
     * {@link ChronoRain#isExposed} 成立——那一句同时管住「露天」「这个群系会下雨」「此刻在下雨」
     *
     * <p>不要求脚边有不稳定液体：飞行型在雨天本来就不受流体区域约束
     */
    private static void trySpawnFlyerAround(ServerLevel level, ServerPlayer player) {
        RandomSource random = level.getRandom();
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double distance = MIN_DISTANCE + random.nextDouble() * (MAX_DISTANCE - MIN_DISTANCE);
            int x = Mth.floor(player.getX() + Math.cos(angle) * distance);
            int z = Mth.floor(player.getZ() + Math.sin(angle) * distance);
            if (!level.getChunkSource().hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            if (surfaceY <= level.getMinBuildHeight() || surfaceY >= level.getMaxBuildHeight()) {
                continue;
            }
            int y = surfaceY + FLYER_MIN_HEIGHT + random.nextInt(FLYER_MAX_HEIGHT - FLYER_MIN_HEIGHT + 1);
            BlockPos spawnPos = new BlockPos(x, y, z);
            if (y >= level.getMaxBuildHeight() - 1
                    || !level.isEmptyBlock(spawnPos)
                    || !level.isEmptyBlock(spawnPos.above())) {
                continue;
            }
            if (!ChronoRain.isExposed(level, spawnPos)) {
                continue;
            }
            if (random.nextFloat() > 0.5F) {
                continue;
            }
            if (!LocalSpawnLimit.hasRoom(level, spawnPos, StringEntity.class, MAX_IN_SPAWN_AREA, string -> true)) {
                continue;
            }
            StringEntity entity = Strings.STRING.get().create(level);
            if (entity == null) {
                return;
            }
            entity.moveTo(x + 0.5D, y, z + 0.5D, random.nextFloat() * 360.0F, 0.0F);
            entity.finalizeSpawn(
                    level, level.getCurrentDifficultyAt(entity.blockPosition()), MobSpawnType.NATURAL, null);
            // 先 finalizeSpawn（它会掷体型）再改变种：setKind 会重装整套运动系统与行为表
            entity.setKind(StringEntity.Kind.FLYER);
            // 打上雨天出生标记：脚下没有液体，雨停之后由它自己收场，见 StringEntity#tickRainClear
            entity.setRainSpawned(true);
            if (!level.noCollision(entity)) {
                continue;
            }
            level.addFreshEntity(entity);
            return;
        }
    }
}
