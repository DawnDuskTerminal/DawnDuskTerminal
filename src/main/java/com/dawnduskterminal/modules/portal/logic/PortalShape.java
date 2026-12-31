package com.dawnduskterminal.modules.portal.logic;

import com.dawnduskterminal.DawnDuskTerminal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class PortalShape {
    public static final int MIN_WATER = 4;
    public static final int MAX_WATER = 64;

    public static final TagKey<Block> PORTAL_FLUID_TAG =
            TagKey.create(Registries.BLOCK, DawnDuskTerminal.id("portal/fluid"));

    public static final TagKey<Block> PORTAL_EDGE_TAG =
            TagKey.create(Registries.BLOCK, DawnDuskTerminal.id("portal/edge"));

    public static final TagKey<Block> PORTAL_DECO_TAG =
            TagKey.create(Registries.BLOCK, DawnDuskTerminal.id("portal/decoration"));

    private final List<BlockPos> waterBlocks;
    private final List<BlockPos> ringBlocks;
    private final List<BlockPos> plantBlocks;
    private final boolean onlyLiliesOfTheValley;

    private PortalShape(
            List<BlockPos> waterBlocks,
            List<BlockPos> ringBlocks,
            List<BlockPos> plantBlocks,
            boolean onlyLiliesOfTheValley) {
        this.waterBlocks = List.copyOf(waterBlocks);
        this.ringBlocks = List.copyOf(ringBlocks);
        this.plantBlocks = List.copyOf(plantBlocks);
        this.onlyLiliesOfTheValley = onlyLiliesOfTheValley;
    }

    public List<BlockPos> waterBlocks() {
        return this.waterBlocks;
    }

    public List<BlockPos> ringBlocks() {
        return this.ringBlocks;
    }

    public List<BlockPos> plantBlocks() {
        return this.plantBlocks;
    }

    public boolean hasOnlyLiliesOfTheValley() {
        return this.onlyLiliesOfTheValley;
    }

    static boolean canWrite(ServerLevel level, BlockPos pos, BlockState state) {
        var border = level.getWorldBorder();
        return !level.isOutsideBuildHeight(pos)
                && pos.getX() >= border.getMinX()
                && pos.getX() + 1 <= border.getMaxX()
                && pos.getZ() >= border.getMinZ()
                && pos.getZ() + 1 <= border.getMaxZ()
                && !state.hasBlockEntity()
                && !state.is(BlockTags.FEATURES_CANNOT_REPLACE)
                && state.getDestroySpeed(level, pos) >= 0;
    }

    static boolean canWriteBox(ServerLevel level, BlockPos from, BlockPos to) {
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            if (!canWrite(level, pos, level.getBlockState(pos))) return false;
        }
        return true;
    }

    public static boolean isUnstableLiquid(BlockState state) {
        return state.is(PortalRoute.OVERWORLD.block());
    }

    public static int countNeighbors(net.minecraft.world.level.LevelReader level, BlockPos pos) {
        Block block = level.getBlockState(pos).getBlock();
        int n = 0;
        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
            if (level.getBlockState(pos.relative(dir)).is(block)) {
                n++;
            }
        }
        return n;
    }

    public static boolean isCompletePortalPart(net.minecraft.world.level.LevelReader level, BlockPos pos) {
        return PortalRoute.from(level.getBlockState(pos)) != null && countNeighbors(level, pos) >= 2;
    }

    public static boolean isPoolBlock(BlockState state) {
        return state.is(PORTAL_FLUID_TAG) && state.getFluidState().isSource();
    }

    public static boolean isPoolWater(BlockGetter level, BlockPos pos) {
        return isPoolBlock(level.getBlockState(pos));
    }

    public static boolean isPlantable(BlockState state) {
        return state.is(PORTAL_EDGE_TAG);
    }

    public static boolean isPlant(BlockState state) {
        return state.is(PORTAL_DECO_TAG);
    }

    public static boolean hasPoolFloor(BlockGetter level, BlockPos pos) {
        BlockPos floor = pos.below();
        int depth = 0;
        while (isPoolWater(level, floor) && depth++ < 16) {
            floor = floor.below();
        }
        return level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP);
    }

    public static Optional<PortalShape> find(BlockGetter level, BlockPos seed) {
        if (!isPoolWater(level, seed)) {
            return Optional.empty();
        }
        // 水池可能是更深水体的中间一层。取它所在水体最上面那层当门：如果就用种子那一层，填好的不稳定液体
        // 会被正上方那层水反应成 fragile_canopy（FluidInteractionRegistry 扫正上方与四个水平邻居，不扫正下方）
        BlockPos surface = seed;
        while (isPoolWater(level, surface.above())) {
            surface = surface.above();
        }
        int y = surface.getY();
        Set<BlockPos> visited = new HashSet<>();
        List<BlockPos> water = new ArrayList<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        BlockPos start = new BlockPos(seed.getX(), y, seed.getZ());
        queue.add(start);
        visited.add(start);

        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            water.add(current);
            if (water.size() > MAX_WATER) {
                return Optional.empty();
            }
            if (!hasPoolFloor(level, current)) {
                return Optional.empty();
            }
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos next = current.relative(direction);
                if (visited.contains(next) || next.getY() != y) {
                    continue;
                }
                if (isPoolWater(level, next)) {
                    visited.add(next);
                    queue.add(next);
                }
            }
        }

        if (water.size() < MIN_WATER) {
            return Optional.empty();
        }

        Set<BlockPos> ring = new java.util.LinkedHashSet<>();
        for (BlockPos pos : water) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos side = pos.relative(direction);
                if (visited.contains(side) || isPoolWater(level, side)) {
                    continue;
                }
                if (!isPlantable(level.getBlockState(side))) {
                    return Optional.empty();
                }
                ring.add(side);
            }
        }

        if (ring.isEmpty()) {
            return Optional.empty();
        }

        boolean onlyLiliesOfTheValley = true;
        List<BlockPos> ringBlocks = List.copyOf(ring);
        List<BlockPos> plantBlocks = new ArrayList<>();
        // 池边每一格上方都必须有植物：任一格缺失即判定失败，与暮色森林 TFPortalBlock 的逐格规则一致
        for (BlockPos side : ringBlocks) {
            BlockPos aboveSide = side.above();
            BlockState above = level.getBlockState(aboveSide);
            if (!isPlant(above) || above.isAir()) {
                return Optional.empty();
            }
            plantBlocks.add(aboveSide);
            onlyLiliesOfTheValley &= above.is(Blocks.LILY_OF_THE_VALLEY);
        }
        return Optional.of(new PortalShape(water, ringBlocks, plantBlocks, onlyLiliesOfTheValley));
    }
}
