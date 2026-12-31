package com.dawnduskterminal.common;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/**
 * 客户端用红石粉粒子标示立方场的边界。调用方提供半径，框线围成的立方体边长为 {@code 2 * radius + 1} 格。
 *
 * <p>绘制方式参照暮色森林 4.8.3345 的 {@code AntibuilderBlockEntity}。
 * 为使不同半径的框线密度一致，每条线按长度生成粒子，而非固定生成 16 颗。
 *
 * <p>仅当 16 格内有存活玩家时，客户端才在场心方块内生成一颗粒子，并有 1/{@value #OUTLINE_CHANCE}
 * 的概率绘制 {@value #OUTLINES_PER_FLASH} 组框线。每组包含一条棱和一条连接场心与顶点的线段。
 */
public final class CubeFieldMarker {
    /**
     * 一组框线里那两段线的采样密度：每格几颗红石粉
     *
     * <p>那边的 drawParticleLine 是一段固定 16 颗、棱长 5 格，约合每格 3.2 颗；这里按格数换算出同样的密度
     */
    private static final int PARTICLES_PER_BLOCK = 3;

    /** 每 tick 有多少分之一的概率画一组框线（那边是 10） */
    private static final int OUTLINE_CHANCE = 10;

    /** 一组框线连画几条（那边一次画三条） */
    private static final int OUTLINES_PER_FLASH = 3;

    /** 框线一共十二条（顶面四条、底面四条、竖直四条） */
    private static final int OUTLINES = 12;

    /** 那边用 16 格判定「附近有没有玩家」，没有就整个 tick 停摆 */
    private static final double PLAYER_RANGE = 16.0D;

    private CubeFieldMarker() {}

    /** 方块中心往外的半边长：{@code radius} 格加半格，框住的正好是那 {@code 2 * radius + 1} 格方块 */
    public static double halfExtent(int radius) {
        return radius + 0.5D;
    }

    /** 框线一共十二条，测试用 */
    public static int outlineCount() {
        return OUTLINES;
    }

    /** 客户端在附近有存活玩家时先生成一颗粉尘粒子，再按概率绘制框线。 */
    public static void tick(Level level, BlockPos pos, int radius) {
        if (!level.isClientSide) {
            return;
        }
        double cx = pos.getX() + 0.5D;
        double cy = pos.getY() + 0.5D;
        double cz = pos.getZ() + 0.5D;
        if (!level.hasNearbyAlivePlayer(cx, cy, cz, PLAYER_RANGE)) {
            return;
        }
        RandomSource random = level.getRandom();
        // 方块自己那一格里飘一颗：那边每 tick 都发，位置随机落在这一格内
        level.addParticle(
                DustParticleOptions.REDSTONE,
                pos.getX() + random.nextFloat(),
                pos.getY() + random.nextFloat(),
                pos.getZ() + random.nextFloat(),
                0.0D,
                0.0D,
                0.0D);
        if (random.nextInt(OUTLINE_CHANCE) == 0) {
            for (int draw = 0; draw < OUTLINES_PER_FLASH; draw++) {
                outline(level, pos, random, random.nextInt(OUTLINES), radius);
            }
        }
    }

    /**
     * 画一组框线：一段斜线（中心与某个角之间）+ 那个角所在的那条棱
     *
     * <p>「斜线」那一侧与那边一样随机：{@code true} 画「中心→远端角」，{@code false} 画「起始角→中心」。
     * 两个方向在顶面/底面那八条上的点集并不相同，所以这条随机不能省
     */
    private static void outline(Level level, BlockPos pos, RandomSource random, int outline, int radius) {
        double[] edge = edge(pos, outline, radius);
        if (edge.length == 0) {
            return;
        }
        double cx = pos.getX() + 0.5D;
        double cy = pos.getY() + 0.5D;
        double cz = pos.getZ() + 0.5D;
        if (random.nextBoolean()) {
            line(level, random, cx, cy, cz, edge[3], edge[4], edge[5]);
        } else {
            line(level, random, edge[0], edge[1], edge[2], cx, cy, cz);
        }
        line(level, random, edge[0], edge[1], edge[2], edge[3], edge[4], edge[5]);
    }

    /**
     * 第 {@code outline} 号框线的那条棱的绝对坐标 {@code {x0, y0, z0, x1, y1, z1}}，场半径为 {@code radius}
     *
     * <p>编号与那边逐条对齐：0~3 是顶面四条、4~7 是竖直四条、8~11 是底面四条；
     * 每条棱的两个端点都落在场最外层方块的外侧面上（{@code pos - radius} 与 {@code pos + radius + 1}）
     */
    public static double[] edge(BlockPos pos, int outline, int radius) {
        int r = radius;
        double sx = pos.getX();
        double sy = pos.getY();
        double sz = pos.getZ();
        double dx = pos.getX();
        double dy = pos.getY();
        double dz = pos.getZ();
        switch (outline) {
            case 0, 8 -> {
                sx -= r;
                dx += r + 1;
                sz -= r;
                dz -= r;
            }
            case 1, 9 -> {
                sx -= r;
                dx -= r;
                sz -= r;
                dz += r + 1;
            }
            case 2, 10 -> {
                sx -= r;
                dx += r + 1;
                sz += r + 1;
                dz += r + 1;
            }
            case 3, 11 -> {
                sx += r + 1;
                dx += r + 1;
                sz -= r;
                dz += r + 1;
            }
            case 4 -> {
                sx -= r;
                dx -= r;
                sz -= r;
                dz -= r;
            }
            case 5 -> {
                sx += r + 1;
                dx += r + 1;
                sz -= r;
                dz -= r;
            }
            case 6 -> {
                sx += r + 1;
                dx += r + 1;
                sz += r + 1;
                dz += r + 1;
            }
            case 7 -> {
                sx -= r;
                dx -= r;
                sz += r + 1;
                dz += r + 1;
            }
            default -> {
                return new double[0];
            }
        }
        switch (outline) {
            case 0, 1, 2, 3 -> {
                sy += r + 1;
                dy += r + 1;
            }
            case 4, 5, 6, 7 -> {
                sy -= r;
                dy += r + 1;
            }
            case 8, 9, 10, 11 -> {
                sy -= r;
                dy -= r;
            }
            default -> {}
        }
        return new double[] {sx, sy, sz, dx, dy, dz};
    }

    /** 一段红石粉线：沿长度均匀采样，每格 {@value #PARTICLES_PER_BLOCK} 颗，抖动照那边（±0.005） */
    private static void line(
            Level level, RandomSource random, double sx, double sy, double sz, double dx, double dy, double dz) {
        double length = Math.sqrt((dx - sx) * (dx - sx) + (dy - sy) * (dy - sy) + (dz - sz) * (dz - sz));
        int particles = Math.max(2, (int) Math.round(PARTICLES_PER_BLOCK * length));
        for (int i = 0; i < particles; i++) {
            double t = i / (particles - 1.0D);
            level.addParticle(
                    DustParticleOptions.REDSTONE,
                    sx + (dx - sx) * t + random.nextFloat() * 0.005D,
                    sy + (dy - sy) * t + random.nextFloat() * 0.005D,
                    sz + (dz - sz) * t + random.nextFloat() * 0.005D,
                    0.0D,
                    0.0D,
                    0.0D);
        }
    }
}
