package com.dawnduskterminal.modules.portal.logic;

import com.dawnduskterminal.modules.portal.block.PortalBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 传送门流体仅在至少一面露出时发光。 */
public final class PortalFluidLight {
    public static final int SURFACE_LIGHT = 15;
    private static final Direction[] FACES = Direction.values();

    private PortalFluidLight() {}

    public static int emission(FluidState fluid, BlockGetter view, BlockPos pos) {
        Level level = view instanceof ChunkAccess chunk ? chunk.getLevel() : null;
        int cx = SectionPos.blockToSectionCoord(pos.getX());
        int cz = SectionPos.blockToSectionCoord(pos.getZ());
        // 初始光照在区块达到 FULL 之前计算。光照线程只能读取已可供光照使用的区块。
        BlockGetter local = view;
        if (view instanceof Level world) {
            level = world;
            local = world.getChunkSource().getChunkForLighting(cx, cz);
            if (local == null) {
                return 0;
            }
        }
        BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
        for (Direction face : FACES) {
            neighbor.setWithOffset(pos, face);
            BlockGetter reader = neighborView(local, level, cx, cz, neighbor);
            // ProtoChunk 的初筛只持有一个区块。跨界处先保留候选，随后由光照引擎使用世界视图核实。
            if (reader == null) {
                if (level == null) {
                    return SURFACE_LIGHT;
                }
                continue;
            }
            BlockState adjacent = reader.getBlockState(neighbor);
            Direction touching = face.getOpposite();
            if (adjacent.shouldHideAdjacentFluidFace(touching, fluid)) {
                continue;
            }
            if (!adjacent.canOcclude()) {
                return SURFACE_LIGHT;
            }
            VoxelShape cover = adjacent.getFaceOcclusionShape(reader, neighbor, touching);
            if (Block.isShapeFullBlock(cover)) {
                continue;
            }
            // 上下边界取整个水平面，侧面只考察本格液柱的高度。
            if (cover.isEmpty() || face.getAxis().isVertical()) {
                return SURFACE_LIGHT;
            }
            float height = fluid.getHeight(local, pos);
            VoxelShape column = Shapes.box(0, 0, 0, 1, height, 1);
            if (Shapes.joinIsNotEmpty(column, cover, BooleanOp.ONLY_FIRST)) {
                return SURFACE_LIGHT;
            }
        }
        return 0;
    }

    private static BlockGetter neighborView(BlockGetter local, Level level, int cx, int cz, BlockPos neighbor) {
        int nx = SectionPos.blockToSectionCoord(neighbor.getX());
        int nz = SectionPos.blockToSectionCoord(neighbor.getZ());
        if ((cx == nx && cz == nz) || (level == null && !(local instanceof ChunkAccess))) {
            return local;
        }
        return level == null ? null : level.getChunkSource().getChunkForLighting(nx, nz);
    }

    /** 相邻方块可能只改变流体的发光面，自身的发光量与遮光量仍然相同。 */
    public static void blockChanged(LevelChunk chunk, BlockPos pos, BlockState oldState, BlockState newState) {
        if (oldState == null
                || oldState == newState
                || (oldState.getBlock() instanceof PortalBlock && newState.getBlock() instanceof PortalBlock)) {
            return;
        }
        Level level = chunk.getLevel();
        BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
        for (Direction face : FACES) {
            neighbor.setWithOffset(pos, face);
            BlockGetter reader = neighborView(chunk, level, chunk.getPos().x, chunk.getPos().z, neighbor);
            if (reader != null && reader.getBlockState(neighbor).getBlock() instanceof PortalBlock) {
                level.getLightEngine().checkBlock(neighbor);
            }
        }
    }
}
