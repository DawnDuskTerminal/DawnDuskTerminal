package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.phys.Vec3;

/**
 * 攀爬寻路：地面寻路加梯子与藤蔓
 *
 * <p>寻路图由 {@link ClimbNodeEvaluator} 补上攀爬段；这里另补两处原版的地面假设：
 *
 * <ul>
 *   <li>吊在攀爬方块上时，实体既没有落地也没有泡在液体里，原版会停止推进寻路；
 *       攀爬要一路跟到落脚为止。</li>
 *   <li>攀爬格脚下没有地面，原版取「下方方块的高度」当目标高度，会把移动控制引向下方；
 *       攀爬格的目标高度就是这一格本身。</li>
 * </ul>
 */
public final class ClimbNavigation extends GroundPathNavigation {
    public ClimbNavigation(Mob mob, Level level) {
        super(mob, level);
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        this.nodeEvaluator = new ClimbNodeEvaluator();
        this.nodeEvaluator.setCanPassDoors(true);
        this.nodeEvaluator.setCanOpenDoors(true);
        return new PathFinder(this.nodeEvaluator, maxVisitedNodes);
    }

    @Override
    protected boolean canUpdatePath() {
        return super.canUpdatePath() || this.mob.onClimbable();
    }

    @Override
    protected double getGroundY(Vec3 pos) {
        BlockPos node = BlockPos.containing(pos);
        if (ClimbNodeEvaluator.isClimbable(this.mob.level(), node, this.mob)) {
            return pos.y;
        }
        return super.getGroundY(pos);
    }
}
