package com.dawnduskterminal.modules.creature.mosquito;

import com.dawnduskterminal.registry.DimensionRegistry;
import com.dawnduskterminal.world.HazardousFluid;
import com.dawnduskterminal.world.UnderIslandSurface;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;
import twilightforest.init.TFBlocks;

/** 蚊子的自然落点位于林下地面或沼泽液面。 */
public final class MosquitoSpawns {
    private MosquitoSpawns() {}

    public static boolean fits(LevelReader level, BlockPos pos, @Nullable EntityType<?> type) {
        if (type == null || !level.getWorldBorder().isWithinBounds(pos)) {
            return false;
        }
        BlockState ground = level.getBlockState(pos.below());
        var fluid = ground.getFluidState();
        if (isTree(ground)
                || !(ground.isValidSpawn(level, pos.below(), type)
                        || fluid.is(FluidTags.WATER)
                        || HazardousFluid.isUnstableLiquid(fluid))) {
            return false;
        }
        BlockState feet = level.getBlockState(pos);
        return NaturalSpawner.isValidEmptySpawnBlock(level, pos, feet, feet.getFluidState(), type);
    }

    public static boolean checkRules(
            EntityType<MosquitoEntity> type,
            ServerLevelAccessor level,
            MobSpawnType reason,
            BlockPos pos,
            RandomSource random) {
        if (reason != MobSpawnType.NATURAL) {
            return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        // 注册的落点类型已校验脚下承托与脚边净空。沼泽液面自身发光，因此不再以亮度判定地表。
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
        BlockPos.MutableBlockPos cursor = pos.mutable();
        if (level.getLevel().dimension().equals(DimensionRegistry.CHRONO)
                && pos.getY() < UnderIslandSurface.BODY_FLOOR_Y) {
            // 本维度的高空岛可能重叠。沿既有地形规则逐层找到主地表一侧的高度图值。
            UnderIslandSurface.ColumnReader column = (x, y, z) -> level.getBlockState(cursor.set(x, y, z));
            while (top >= UnderIslandSurface.MIN_TOP_Y) {
                int lower = UnderIslandSurface.findGround(
                        column,
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        level.getMinBuildHeight(),
                        pos.getX(),
                        pos.getZ(),
                        top);
                if (lower == UnderIslandSurface.NONE) {
                    break;
                }
                top = lower;
            }
        }
        for (int y = pos.getY() + 1; y < top; y++) {
            cursor.set(pos.getX(), y, pos.getZ());
            BlockState cover = level.getBlockState(cursor);
            if (Heightmap.Types.MOTION_BLOCKING_NO_LEAVES.isOpaque().test(cover)
                    && !isTree(cover)
                    && !cover.is(TFBlocks.WISPY_CLOUD.get())) {
                return false;
            }
        }
        return true;
    }

    private static boolean isTree(BlockState state) {
        return state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) || state.is(Blocks.MANGROVE_ROOTS);
    }
}
