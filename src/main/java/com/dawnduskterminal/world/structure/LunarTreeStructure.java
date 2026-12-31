package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.modules.terrain.content.LunarLog;
import com.dawnduskterminal.modules.terrain.world.LunarTree;
import com.dawnduskterminal.modules.terrain.world.LunarTreeRasterizer;
import com.dawnduskterminal.registry.StructureRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.*;

public final class LunarTreeStructure extends Structure {
    // 原版区块只会引用与自身相距不超过八个区块的结构起点。
    private static final int REFERENCE_RADIUS = 8;

    public static final String ID = "lunar_tree";
    public static final MapCodec<LunarTreeStructure> CODEC = simpleCodec(LunarTreeStructure::new);

    public LunarTreeStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
        var generator = context.chunkGenerator();
        int y = generator.getBaseHeight(
                x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
        if (y <= context.heightAccessor().getMinBuildHeight()
                || y
                        != generator.getBaseHeight(
                                x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState()))
            return Optional.empty();
        BlockPos base = new BlockPos(x, y, z);
        long seed = context.random().nextLong();
        int diameter = 5 + context.random().nextInt(5);
        for (int attempt = 0; attempt < 4; attempt++) {
            long shapeSeed = attempt == 0 ? seed : context.random().nextLong();
            var segments = LunarTree.grow(shapeSeed, diameter);
            BoundingBox box = Piece.bounds(base, segments);
            if (withinReferenceRange(context.chunkPos(), box)) {
                return Optional.of(new GenerationStub(
                        base, builder -> builder.addPiece(new Piece(base, shapeSeed, diameter, segments))));
            }
        }
        return Optional.empty();
    }

    private static boolean withinReferenceRange(ChunkPos origin, BoundingBox box) {
        return (box.minX() >> 4) >= origin.x - REFERENCE_RADIUS
                && (box.maxX() >> 4) <= origin.x + REFERENCE_RADIUS
                && (box.minZ() >> 4) >= origin.z - REFERENCE_RADIUS
                && (box.maxZ() >> 4) <= origin.z + REFERENCE_RADIUS;
    }

    @Override
    public StructureType<?> type() {
        return StructureRegistry.LUNAR_TREE.get();
    }

    /** 同一结构件只保存种子、直径与基点；各区块只写入自身范围内的枝段。 */
    public static final class Piece extends StructurePiece {
        private final BlockPos base;
        private final long seed;
        private final int diameter;
        private final int shape;
        private final List<LunarTree.Segment> segments;

        public Piece(BlockPos base, long seed, int diameter, List<LunarTree.Segment> segments) {
            super(StructureRegistry.LUNAR_TREE_PIECE.get(), 0, bounds(base, segments));
            this.base = base;
            this.seed = seed;
            this.diameter = diameter;
            this.segments = segments;
            shape = 4;
        }

        public Piece(CompoundTag tag) {
            super(StructureRegistry.LUNAR_TREE_PIECE.get(), tag);
            base = BlockPos.of(tag.getLong("Base"));
            seed = tag.getLong("Seed");
            diameter = tag.getInt("Diameter");
            shape = tag.contains("Shape") ? tag.getInt("Shape") : tag.getBoolean("Banyan") ? 1 : 0;
            segments = switch (shape) {
                case 0 -> LegacyLunarTree.grow(seed, diameter);
                case 1 -> BanyanLunarTree.grow(seed, diameter);
                case 2 -> LunarTree.growWithFan(seed, diameter);
                case 3 -> LunarTree.growWithIndependentPitch(seed, diameter);
                default -> LunarTree.grow(seed, diameter);
            };
        }

        private static BoundingBox bounds(BlockPos base, List<LunarTree.Segment> segments) {
            List<BlockPos> points = new ArrayList<>();
            points.add(base);
            for (var segment : segments) {
                var b = segment.b();
                points.add(base.offset((int) Math.round(b.x()), (int) Math.round(b.y()), (int) Math.round(b.z())));
            }
            return BoundingBox.encapsulatingPositions(points).orElseThrow().inflatedBy(5);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.putLong("Base", base.asLong());
            tag.putLong("Seed", seed);
            tag.putInt("Diameter", diameter);
            if (shape == 1) tag.putBoolean("Banyan", true);
            if (shape >= 2) tag.putInt("Shape", shape);
        }

        @Override
        public void postProcess(
                WorldGenLevel level,
                StructureManager manager,
                ChunkGenerator generator,
                RandomSource random,
                BoundingBox clip,
                ChunkPos chunk,
                BlockPos pivot) {
            // 原版结构裁切框默认略过世界最底层，根系仍可延伸至该层。
            int bottom = clip.minY() == level.getMinBuildHeight() + 1 ? level.getMinBuildHeight() : clip.minY();
            var pos = new BlockPos.MutableBlockPos();
            var log = LunarLog.LOG.get().defaultBlockState();
            LunarTreeRasterizer.Sink sink = (x, y, z, axis) -> {
                pos.setWithOffset(base, x, y, z);
                if (pos.getX() < clip.minX()
                        || pos.getX() > clip.maxX()
                        || pos.getZ() < clip.minZ()
                        || pos.getZ() > clip.maxZ()
                        || pos.getY() < bottom
                        || pos.getY() > clip.maxY()
                        || level.isOutsideBuildHeight(pos)) return;
                level.setBlock(pos, log, 2);
            };
            for (var s : segments) {
                double r = s.startRadius() + 0.5;
                if (base.getX() + Math.max(s.a().x(), s.b().x()) + r < clip.minX()
                        || base.getX() + Math.min(s.a().x(), s.b().x()) - r > clip.maxX()
                        || base.getZ() + Math.max(s.a().z(), s.b().z()) + r < clip.minZ()
                        || base.getZ() + Math.min(s.a().z(), s.b().z()) - r > clip.maxZ()) continue;
                LunarTreeRasterizer.draw(s, sink, shape >= 3);
            }
        }
    }
}
