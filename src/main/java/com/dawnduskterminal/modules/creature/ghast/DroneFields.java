package com.dawnduskterminal.modules.creature.ghast;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.ghast.GhastFruityEntity.HeldBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class DroneFields {
    private record Location(Level level, HeldBlock block, long chunk) {}

    // 反向索引保留上次登记的世界、持块和区块，以便无人机移动或更换持块后仍能移除旧记录。
    private static final Map<GhastFruityEntity, Location> LOCATIONS = new IdentityHashMap<>();
    private static final Map<Level, Map<Long, Set<GhastFruityEntity>>> BUILDERS = new IdentityHashMap<>();
    private static final Map<Level, Map<Long, Set<GhastFruityEntity>>> SHIELDS = new IdentityHashMap<>();

    private DroneFields() {}

    private static Map<Level, Map<Long, Set<GhastFruityEntity>>> index(HeldBlock block) {
        return block == HeldBlock.ANTI_BUILDER ? BUILDERS : SHIELDS;
    }

    // 服务端实体管理器在位置改变时同步通知，强制定位子机也会经过此处。
    @SubscribeEvent
    public static void onEnteringSection(EntityEvent.EnteringSection event) {
        if (event.getEntity() instanceof GhastFruityEntity drone
                && !drone.level().isClientSide
                && LOCATIONS.containsKey(drone)) update(drone);
    }

    static void update(GhastFruityEntity drone) {
        remove(drone);
        HeldBlock block = drone.getHeldBlock();
        if (block != HeldBlock.ANTI_BUILDER && block != HeldBlock.FIELD_065) return;
        long chunk = ChunkPos.asLong(drone.blockPosition());
        LOCATIONS.put(drone, new Location(drone.level(), block, chunk));
        index(block)
                .computeIfAbsent(drone.level(), key -> new HashMap<>())
                .computeIfAbsent(chunk, key -> new HashSet<>())
                .add(drone);
    }

    static void remove(GhastFruityEntity drone) {
        Location old = LOCATIONS.remove(drone);
        if (old == null) return;
        var fields = index(old.block());
        var buckets = fields.get(old.level());
        var bucket = buckets.get(old.chunk());
        bucket.remove(drone);
        if (bucket.isEmpty()) buckets.remove(old.chunk());
        if (buckets.isEmpty()) fields.remove(old.level());
    }

    public static void clear() {
        LOCATIONS.clear();
        BUILDERS.clear();
        SHIELDS.clear();
    }

    public static boolean active(Level level) {
        return BUILDERS.containsKey(level);
    }

    public static boolean coversAntiBuilder(Level level, BlockPos pos, int radius) {
        return covers(level, pos, HeldBlock.ANTI_BUILDER, radius, null);
    }

    public static boolean blocksAttack(Level level, BlockPos attackerPos, int radius, Entity victim) {
        return covers(level, attackerPos, HeldBlock.FIELD_065, radius, victim);
    }

    private static boolean covers(Level level, BlockPos pos, HeldBlock block, int radius, Entity exempt) {
        var buckets = index(block).get(level);
        if (buckets == null) return false;
        for (int x = (pos.getX() - radius) >> 4; x <= (pos.getX() + radius) >> 4; x++) {
            for (int z = (pos.getZ() - radius) >> 4; z <= (pos.getZ() + radius) >> 4; z++) {
                var bucket = buckets.get(ChunkPos.asLong(x, z));
                if (bucket == null) continue;
                for (var drone : bucket) {
                    if (drone != exempt
                            && drone.isAlive()
                            && drone.level() == level
                            && drone.getHeldBlock() == block
                            && Math.abs(drone.getBlockX() - pos.getX()) <= radius
                            && Math.abs(drone.getBlockY() - pos.getY()) <= radius
                            && Math.abs(drone.getBlockZ() - pos.getZ()) <= radius) return true;
                }
            }
        }
        return false;
    }
}
