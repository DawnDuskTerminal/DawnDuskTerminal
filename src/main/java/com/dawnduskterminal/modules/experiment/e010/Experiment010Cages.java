package com.dawnduskterminal.modules.experiment.e010;

import com.dawnduskterminal.modules.creature.ghast.GhastKin;
import com.dawnduskterminal.modules.experiment.e010.content.Experiment010;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.entity.living.MobDespawnEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** 仅索引已加载区块中的铁笼。结构变化后延迟到首次查询时统一校验，查询过程不加载区块。 */
public final class Experiment010Cages {
    private static final Map<ServerLevel, Experiment010Cages> LEVELS = new WeakHashMap<>();
    private final Long2ObjectOpenHashMap<Set<BlockPos>> bars = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<List<Cage>> nearby = new Long2ObjectOpenHashMap<>();
    private static final Direction[] FACES = Direction.values();
    private static final VoxelShape[] BARRIERS = barriers();
    // 索引重建与模型同步分别记录，区块暂不可用时只需重试同步。
    private boolean dirty;
    private boolean updateModels;

    private Experiment010Cages() {}

    public static void setBar(ServerLevel level, BlockPos pos, boolean present) {
        var index = LEVELS.computeIfAbsent(level, ignored -> new Experiment010Cages());
        long chunk = ChunkPos.asLong(pos);
        if (present) {
            index.dirty |= index.bars
                    .computeIfAbsent(chunk, ignored -> new HashSet<>())
                    .add(pos.immutable());
        } else {
            var blocks = index.bars.get(chunk);
            if (blocks != null && blocks.remove(pos)) {
                if (blocks.isEmpty()) index.bars.remove(chunk);
                index.dirty = true;
            }
        }
    }

    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            var block = Experiment010.BLOCK.get();
            chunk.findBlocks(state -> state.is(block), (pos, state) -> setBar(level, pos, true));
        }
    }

    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            var index = LEVELS.get(level);
            if (index != null && index.bars.remove(event.getChunk().getPos().toLong()) != null) {
                index.dirty = true;
            }
        }
    }

    private boolean has(BlockPos pos) {
        var blocks = bars.get(ChunkPos.asLong(pos));
        return blocks != null && blocks.contains(pos);
    }

    // 从最小角内侧沿三条轴寻找对面。每一步都要有两个相邻面托住这条棱。
    @Nullable
    private BlockPos opposite(BlockPos first, Direction along, Direction a, Direction b) {
        var cursor = first.mutable();
        while (!has(cursor)) {
            if (!has(cursor.relative(a)) || !has(cursor.relative(b))) return null;
            cursor.move(along);
        }
        return cursor;
    }

    private void detect(BlockPos min) {
        if (!has(min.east()) || !has(min.above()) || !has(min.south())) return;
        var first = min.offset(1, 1, 1);
        if (has(first)) return;
        var x = opposite(first, Direction.EAST, Direction.DOWN, Direction.NORTH);
        if (x == null) return;
        var y = opposite(first, Direction.UP, Direction.WEST, Direction.NORTH);
        if (y == null) return;
        var z = opposite(first, Direction.SOUTH, Direction.WEST, Direction.DOWN);
        if (z == null) return;
        var max = new BlockPos(x.getX(), y.getY(), z.getZ());
        // 六张面都必须完整，包含棱与角。只遍历外壳，不扫描内部体积。
        if (!filled(min, max.atY(min.getY()))
                || !filled(min.atY(max.getY()), max)
                || !filled(min, new BlockPos(min.getX(), max.getY(), max.getZ()))
                || !filled(new BlockPos(max.getX(), min.getY(), min.getZ()), max)
                || !filled(min, new BlockPos(max.getX(), max.getY(), min.getZ()))
                || !filled(new BlockPos(min.getX(), min.getY(), max.getZ()), max)) return;
        var cage = new Cage(AABB.encapsulatingFullBlocks(min, max));
        // 吸引距离从碰撞箱边缘计算，索引应覆盖能进入此笼的最大实体的中心位置。
        int rx = CageWander.RANGE + Mth.ceil(cage.outside.getXsize() / 2);
        int rz = CageWander.RANGE + Mth.ceil(cage.outside.getZsize() / 2);
        for (int cx = (min.getX() - rx) >> 4; cx <= (max.getX() + 1 + rx) >> 4; cx++) {
            for (int cz = (min.getZ() - rz) >> 4; cz <= (max.getZ() + 1 + rz) >> 4; cz++) {
                nearby.computeIfAbsent(ChunkPos.asLong(cx, cz), ignored -> new ArrayList<>())
                        .add(cage);
            }
        }
    }

    private boolean filled(BlockPos min, BlockPos max) {
        for (var pos : BlockPos.betweenClosed(min, max)) {
            if (!has(pos)) return false;
        }
        return true;
    }

    static List<Cage> near(ServerLevel level, BlockPos pos) {
        var index = LEVELS.get(level);
        if (index == null) return List.of();
        index.refresh();
        return index.nearby.getOrDefault(ChunkPos.asLong(pos), List.of());
    }

    private void refresh() {
        if (!dirty) return;
        nearby.clear();
        for (var blocks : bars.values()) {
            for (BlockPos min : blocks) detect(min);
        }
        dirty = false;
        updateModels = true;
    }

    // 同一刻内的搭建与拆除只同步一次。旧存档及跨区块结构在区块加载后也会重新计算。
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var index = LEVELS.get(level);
        if (index == null) return;
        index.refresh();
        if (!index.updateModels) return;
        index.updateModels = false;
        for (var entry : index.bars.long2ObjectEntrySet()) {
            long key = entry.getLongKey();
            var chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk == null) {
                index.updateModels = true;
                continue;
            }
            var cages = index.nearby.getOrDefault(key, List.of());
            for (var pos : entry.getValue()) {
                var state = chunk.getBlockState(pos);
                if (!state.is(Experiment010.BLOCK.get())) continue;
                int mask = 0;
                for (var cage : cages) mask |= cage.faces(pos);
                var shell = state;
                for (var face : FACES) {
                    shell = shell.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(face), (mask & bit(face)) != 0);
                }
                if (shell != state) level.setBlock(pos, shell, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    private static int bit(Direction face) {
        return 1 << face.ordinal();
    }

    // 薄碰撞面向笼外延伸，内缘恰好在外轮廓上，避免刚完全进入的实体与防逃面相交。
    private static VoxelShape[] barriers() {
        double t = 1.0 / 1024;
        var planes = new VoxelShape[FACES.length];
        planes[Direction.WEST.ordinal()] = Shapes.box(-t, 0, 0, 0, 1, 1);
        planes[Direction.EAST.ordinal()] = Shapes.box(1, 0, 0, 1 + t, 1, 1);
        planes[Direction.DOWN.ordinal()] = Shapes.box(0, -t, 0, 1, 0, 1);
        planes[Direction.UP.ordinal()] = Shapes.box(0, 1, 0, 1, 1 + t, 1);
        planes[Direction.NORTH.ordinal()] = Shapes.box(0, 0, -t, 1, 1, 0);
        planes[Direction.SOUTH.ordinal()] = Shapes.box(0, 0, 1, 1, 1, 1 + t);
        var shapes = new VoxelShape[1 << FACES.length];
        shapes[0] = Shapes.empty();
        for (int i = 1; i < shapes.length; i++) {
            shapes[i] = Shapes.or(shapes[i & (i - 1)], planes[Integer.numberOfTrailingZeros(i)]);
        }
        return shapes;
    }

    record Cage(AABB outside) {
        private static final double EPS = 1.0E-7;

        boolean fits(AABB box) {
            return box.getXsize() < outside.getXsize() - EPS
                    && box.getYsize() < outside.getYsize() - EPS
                    && box.getZsize() < outside.getZsize() - EPS;
        }

        boolean holds(AABB box) {
            return entrances(box) == 0;
        }

        int faces(BlockPos pos) {
            if (!outside.contains(pos.getX(), pos.getY(), pos.getZ())) return 0;
            int mask = 0;
            if (pos.getX() == outside.minX) mask |= bit(Direction.WEST);
            if (pos.getX() + 1 == outside.maxX) mask |= bit(Direction.EAST);
            if (pos.getY() == outside.minY) mask |= bit(Direction.DOWN);
            if (pos.getY() + 1 == outside.maxY) mask |= bit(Direction.UP);
            if (pos.getZ() == outside.minZ) mask |= bit(Direction.NORTH);
            if (pos.getZ() + 1 == outside.maxZ) mask |= bit(Direction.SOUTH);
            return mask;
        }

        // 以实体当前的碰撞箱判断可穿过的近侧面，不能使用飞行预检时的假想位置。
        int entrances(AABB box) {
            int mask = 0;
            if (box.minX < outside.minX - EPS) mask |= bit(Direction.WEST);
            if (box.maxX > outside.maxX + EPS) mask |= bit(Direction.EAST);
            if (box.minY < outside.minY - EPS) mask |= bit(Direction.DOWN);
            if (box.maxY > outside.maxY + EPS) mask |= bit(Direction.UP);
            if (box.minZ < outside.minZ - EPS) mask |= bit(Direction.NORTH);
            if (box.maxZ > outside.maxZ + EPS) mask |= bit(Direction.SOUTH);
            return mask;
        }
    }

    public static boolean canPass(@Nullable Entity entity, BlockPos pos) {
        return collision(entity, pos).isEmpty();
    }

    public static VoxelShape collision(@Nullable Entity entity, BlockPos pos) {
        if (entity == null || !(entity.level() instanceof ServerLevel level) || !GhastKin.isGhastFamily(entity)) {
            return Shapes.block();
        }
        AABB box = entity.getBoundingBox();
        int mask = -1;
        for (Cage cage : near(level, pos)) {
            int faces = cage.faces(pos);
            if (faces == 0 || !cage.fits(box)) continue;
            int entrances = cage.entrances(box);
            // 共用笼壁时，已在一个笼内的实体不能借另一个笼的入口逃出。
            if (entrances == 0) return BARRIERS[faces];
            mask &= faces & ~entrances;
        }
        return mask == -1 ? Shapes.block() : BARRIERS[mask];
    }

    public static boolean captured(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level) || !GhastKin.isGhastFamily(entity)) return false;
        var box = entity.getBoundingBox();
        for (Cage cage : near(level, entity.blockPosition())) {
            if (cage.fits(box) && cage.holds(box)) return true;
        }
        return false;
    }

    /** 暮初恶魂在部分飞行阶段跳过原版方块碰撞，此时仅限制其穿越完整铁笼的位移。 */
    public static Vec3 limitNoClip(Entity entity, Vec3 motion) {
        if (!entity.noPhysics || !(entity.level() instanceof ServerLevel level)) return motion;
        AABB box = entity.getBoundingBox();
        for (Cage cage : near(level, entity.blockPosition())) {
            if (!cage.outside.intersects(box.expandTowards(motion))) continue;
            if (cage.holds(box)) {
                AABB room = cage.outside;
                motion = new Vec3(
                        Mth.clamp(motion.x, room.minX - box.minX, room.maxX - box.maxX),
                        Mth.clamp(motion.y, room.minY - box.minY, room.maxY - box.maxY),
                        Mth.clamp(motion.z, room.minZ - box.minZ, room.maxZ - box.maxZ));
            } else if (!cage.fits(box)) {
                var shell = Shapes.create(cage.outside);
                double y = shell.collide(Direction.Axis.Y, box, motion.y);
                double x = shell.collide(Direction.Axis.X, box.move(0, y, 0), motion.x);
                double z = shell.collide(Direction.Axis.Z, box.move(x, y, 0), motion.z);
                motion = new Vec3(x, y, z);
            }
        }
        return motion;
    }

    public static void onDespawn(MobDespawnEvent event) {
        if (event.getResult() == MobDespawnEvent.Result.DEFAULT
                && event.getEntity().level().getDifficulty() != Difficulty.PEACEFUL
                && captured(event.getEntity())) {
            event.setResult(MobDespawnEvent.Result.DENY);
        }
    }
}
