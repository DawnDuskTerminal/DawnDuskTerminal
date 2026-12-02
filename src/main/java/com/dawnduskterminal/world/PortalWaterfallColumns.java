package com.dawnduskterminal.world;

import com.dawnduskterminal.modules.portal.block.PortalWaterfallBlock;
import com.dawnduskterminal.modules.portal.content.PortalWaterfall;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.NavigableSet;
import java.util.TreeSet;
import java.util.WeakHashMap;

/** 服务端按列登记已加载的锚点，供方块变化时合并调度。 */
public final class PortalWaterfallColumns {
    private static final Map<ServerLevel, Long2ObjectOpenHashMap<NavigableSet<Integer>>> ANCHORS = new WeakHashMap<>();

    private PortalWaterfallColumns() {}

    public static void track(ServerLevel level, BlockPos anchor) {
        ANCHORS.computeIfAbsent(level, ignored -> new Long2ObjectOpenHashMap<>())
                .computeIfAbsent(column(anchor), ignored -> new TreeSet<>())
                .add(anchor.getY());
    }

    public static void untrack(ServerLevel level, BlockPos anchor) {
        var columns = ANCHORS.get(level);
        if (columns == null) {
            return;
        }
        long column = column(anchor);
        var heights = columns.get(column);
        if (heights != null && heights.remove(anchor.getY()) && heights.isEmpty()) {
            columns.remove(column);
        }
        if (columns.isEmpty()) {
            ANCHORS.remove(level);
        }
    }

    public static void blockChanged(ServerLevel level, BlockPos changed, BlockState oldState, BlockState newState) {
        var columns = ANCHORS.get(level);
        if (columns == null) {
            return;
        }
        var heights = columns.get(column(changed));
        if (heights == null) {
            return;
        }

        boolean airChanged = oldState.isAir() != newState.isAir();
        boolean upstreamChanged = isWaterfallFluid(oldState) || isWaterfallFluid(newState);
        int y = changed.getY();
        if (upstreamChanged) {
            schedule(level, changed, heights.headSet(y, false));
        }
        if (airChanged) {
            schedule(level, changed, heights.subSet(y, false, y + PortalWaterfallBlock.MAX_LENGTH, false));
        }
    }

    /** 四种可形成装饰瀑布的流体；按方块判定，不必为此取流体状态。 */
    private static boolean isWaterfallFluid(BlockState state) {
        return state.is(Blocks.WATER) || state.is(Blocks.LAVA) || ChronoDimensionProbe.isChronoFluid(state);
    }

    private static void schedule(ServerLevel level, BlockPos changed, Iterable<Integer> heights) {
        for (int y : heights) {
            level.scheduleTick(changed.atY(y), PortalWaterfall.BLOCK.get(), 1);
        }
    }

    private static long column(BlockPos pos) {
        return ChunkPos.asLong(pos.getX(), pos.getZ());
    }
}
