package com.dawnduskterminal.modules.creature.ranger;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

final class RangerFollowGoal extends Goal {
    private final ForestRangerEntity ranger;
    private Player owner;
    private int retryAt;

    RangerFollowGoal(ForestRangerEntity ranger) {
        this.ranger = ranger;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        owner = ranger.contract.employer(ranger);
        return canContinueToUse() && ranger.distanceToSqr(owner) > 100;
    }

    @Override
    public boolean canContinueToUse() {
        return owner != null
                && owner.level() == ranger.level()
                && ranger.distanceToSqr(owner) > 9
                && ranger.isAlive()
                && !ranger.isNoAi()
                && owner.isAlive()
                && !owner.isSpectator()
                && ranger.contract.owns(owner)
                && !ranger.isPassenger()
                && !ranger.isVehicle()
                && !ranger.isLeashed();
    }

    @Override
    public void stop() {
        ranger.getNavigation().stop();
        owner = null;
        retryAt = 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (owner.level() != ranger.level()) return;
        if (ranger.distanceToSqr(owner) >= 144) {
            if (ranger.tickCount % 10 == 0 && teleportNearOwner()) return;
        }
        ranger.getLookControl().setLookAt(owner, 30, 30);
        if (ranger.tickCount < retryAt) return;
        if (!ranger.getNavigation().isDone() && ranger.tickCount % 10 != 0) return;
        var path = ranger.getNavigation().createPath(owner, 1);
        if (path == null || !path.canReach() || !ranger.getNavigation().moveTo(path, 1.15)) {
            retryAt = ranger.tickCount + 10;
        }
    }

    private boolean teleportNearOwner() {
        var level = ranger.level();
        int start = ranger.getRandom().nextInt(49);
        // 随机选择搜索起点，优先选择与雇主等高的位置。
        for (int i = 0; i < 147; i++) {
            int cell = (start + i) % 49;
            int y = i < 49 ? 0 : i < 98 ? 1 : -1;
            BlockPos pos = owner.blockPosition().offset(cell % 7 - 3, y, cell / 7 - 3);
            Vec3 feet = Vec3.atBottomCenterOf(pos);
            if (feet.distanceToSqr(owner.position()) < 4
                    || !level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
                    || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.getBlockState(pos.below()).isSolidRender(level, pos.below())
                    || ranger.getType().isBlockDangerous(level.getBlockState(pos.below()))) continue;
            var box = ranger.getBoundingBox().move(feet.subtract(ranger.position()));
            if (level.noCollision(ranger, box)
                    && !ranger.getType().isBlockDangerous(level.getBlockState(pos.above()))
                    && !level.containsAnyLiquid(box)
                    && !ranger.getType().isBlockDangerous(level.getBlockState(pos))) {
                ranger.getNavigation().stop();
                ranger.teleportTo(feet.x, feet.y, feet.z);
                return true;
            }
        }
        return false;
    }
}
