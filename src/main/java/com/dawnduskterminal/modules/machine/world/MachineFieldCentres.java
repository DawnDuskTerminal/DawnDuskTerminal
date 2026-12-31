package com.dawnduskterminal.modules.machine.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** 各类机器独立持有场心索引，仅共用服务端的登记与移除规则。 */
final class MachineFieldCentres {
    private MachineFieldCentres() {}

    static void track(Map<ResourceKey<Level>, Map<Long, Set<BlockPos>>> centres, Level level, BlockPos pos) {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockPos centre = pos.immutable();
        centres.computeIfAbsent(level.dimension(), key -> new HashMap<>())
                .computeIfAbsent(bucketKey(centre), key -> new HashSet<>())
                .add(centre);
    }

    static void untrack(Map<ResourceKey<Level>, Map<Long, Set<BlockPos>>> centres, Level level, BlockPos pos) {
        if (level == null || level.isClientSide) {
            return;
        }
        Map<Long, Set<BlockPos>> buckets = centres.get(level.dimension());
        if (buckets == null) {
            return;
        }
        long key = bucketKey(pos);
        Set<BlockPos> bucket = buckets.get(key);
        if (bucket == null) {
            return;
        }
        bucket.remove(pos);
        if (bucket.isEmpty()) {
            buckets.remove(key);
            if (buckets.isEmpty()) {
                centres.remove(level.dimension());
            }
        }
    }

    private static long bucketKey(BlockPos pos) {
        return ChunkPos.asLong(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }
}
