package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.entity.GhastFruityEntity.HeldBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import java.util.HashSet;
import java.util.Set;

public final class DroneFields {
    private static final Set<GhastFruityEntity> SOURCES = new HashSet<>();

    private DroneFields() {}

    static void add(GhastFruityEntity drone) {
        SOURCES.add(drone);
    }

    static void remove(GhastFruityEntity drone) {
        SOURCES.remove(drone);
    }

    public static boolean active(Level level) {
        for (var drone : SOURCES)
            if (drone.level() == level && drone.getHeldBlock() == HeldBlock.ANTI_BUILDER) return true;
        return false;
    }

    public static boolean covers(
            Level level, BlockPos pos, HeldBlock block, int radius, net.minecraft.world.entity.Entity exempt) {
        for (var drone : SOURCES) {
            if (drone != exempt
                    && drone.isAlive()
                    && drone.level() == level
                    && drone.getHeldBlock() == block
                    && Math.abs(drone.getBlockX() - pos.getX()) <= radius
                    && Math.abs(drone.getBlockY() - pos.getY()) <= radius
                    && Math.abs(drone.getBlockZ() - pos.getZ()) <= radius) return true;
        }
        return false;
    }
}
