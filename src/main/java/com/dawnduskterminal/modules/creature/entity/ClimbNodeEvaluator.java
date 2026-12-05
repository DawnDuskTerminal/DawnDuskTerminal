package com.dawnduskterminal.modules.creature.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.jetbrains.annotations.Nullable;

/**
 * 攀爬寻路：把梯子、藤蔓这一类可攀爬方块接进地面寻路图
 *
 * <p>原版把可攀爬方块按 {@link PathType#OPEN} 处理，横向走进这种格子只会得到
 * 「掉到下面那一层」的节点，于是寻路器规划不出一条爬上去的路线，怪物因此从不爬梯子。
 * 这里补上两件事：
 *
 * <ul>
 *   <li>竖向相邻的两个攀爬格之间直接连线，逐格上下都算可达；</li>
 *   <li>吊在梯子中间时，起点取脚下这一格，不按「掉下去」去寻回落地面的位置。</li>
 * </ul>
 *
 * <p>攀爬段带 {@link #CLIMB_MALUS} 的附加代价：平地上绕得开就不爬，绕不开才爬。
 * 可攀爬的判定与 {@code LivingEntity#onClimbable} 同源，即方块标签或模组注册的自定义梯子。
 */
public final class ClimbNodeEvaluator extends WalkNodeEvaluator {
    /** 攀爬一段的附加代价 */
    private static final float CLIMB_MALUS = 0.5F;

    /** 探针位置，避免每次判定都新建对象 */
    private final BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();

    @Override
    public Node getStart() {
        return this.mob.onClimbable() ? this.getStartNode(this.mob.blockPosition()) : super.getStart();
    }

    @Override
    public int getNeighbors(Node[] neighbors, Node node) {
        int count = super.getNeighbors(neighbors, node);
        if (!this.isClimbable(node.x, node.y, node.z)) {
            return count;
        }
        count = this.appendClimbNode(neighbors, count, node.x, node.y + 1, node.z);
        return this.appendClimbNode(neighbors, count, node.x, node.y - 1, node.z);
    }

    /** 追加一个攀爬格；放不下、重复、身形塞不进时跳过 */
    private int appendClimbNode(Node[] neighbors, int count, int x, int y, int z) {
        if (count >= neighbors.length
                || !this.hasHeadroom(x, y, z)
                || !this.isClimbable(x, y, z)
                || contains(neighbors, count, x, y, z)) {
            return count;
        }
        Node node = this.getNode(x, y, z);
        if (node.closed) {
            return count;
        }
        node.type = PathType.WALKABLE;
        node.costMalus = CLIMB_MALUS;
        neighbors[count] = node;
        return count + 1;
    }

    /** 两格高的身体在这一格里站不站得下：脚下这一格与头顶那一格都要通 */
    private boolean hasHeadroom(int x, int y, int z) {
        if (this.entityHeight <= 1) {
            return true;
        }
        return this.mob.getPathfindingMalus(this.getCachedPathType(x, y + 1, z)) >= 0.0F;
    }

    private boolean isClimbable(int x, int y, int z) {
        return isClimbable(this.mob.level(), this.probe.set(x, y, z), this.mob);
    }

    private static boolean contains(Node[] neighbors, int count, int x, int y, int z) {
        for (int i = 0; i < count; i++) {
            Node node = neighbors[i];
            if (node.x == x && node.y == y && node.z == z) {
                return true;
            }
        }
        return false;
    }

    /**
     * 这一格能不能攀爬
     *
     * <p>取可攀爬方块标签，与 NeoForge 给模组预留的自定义梯子入口；
     * 与 {@code LivingEntity#onClimbable} 同一套判定，攀爬动作与动画才不会各说各话
     */
    static boolean isClimbable(LevelReader level, BlockPos pos, @Nullable LivingEntity entity) {
        BlockState state = level.getBlockState(pos);
        return state.is(BlockTags.CLIMBABLE) || state.isLadder(level, pos, entity);
    }
}
