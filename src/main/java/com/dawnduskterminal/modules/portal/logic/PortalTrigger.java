package com.dawnduskterminal.modules.portal.logic;

import com.dawnduskterminal.modules.portal.block.TwilightPoolPortalBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class PortalTrigger {
    private PortalTrigger() {}

    public static boolean isChrono(Entity entity) {
        return entity.level().dimension().equals(com.dawnduskterminal.registry.DimensionRegistry.CHRONO);
    }

    public static boolean isActivePortal(Entity entity, BlockPos pos) {
        BlockState state = entity.level().getBlockState(pos);
        PortalRoute route = PortalRoute.from(state);
        return route != null && route.destination(entity.level().dimension()) != null;
    }

    public static boolean isInsidePortal(Entity entity, BlockPos pos) {
        if (!isActivePortal(entity, pos)) {
            return false;
        }
        Level level = entity.level();
        // 原版下界门与暮色森林门都是碰到门方块就传送，不要求相邻门方块的数量；
        // 暮色池门仍需池体完整，因为它的方块只会在一 tick 后才清除残余门面
        return !level.getBlockState(pos).is(PortalRoute.TWILIGHT.block())
                || TwilightPoolPortalBlock.isFramed(level, pos);
    }

    public static boolean shouldTeleport(Entity entity, BlockPos pos) {
        if (!isInsidePortal(entity, pos)) {
            return false;
        }
        if (entity instanceof Player player && (player.isSwimming() || player.isVisuallySwimming())) {
            return false;
        }
        return true;
    }
}
