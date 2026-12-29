package com.dawnduskterminal.structure;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.ModStructures;
import com.dawnduskterminal.world.UnderIslandSurface;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedEntry;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;
import twilightforest.data.custom.stalactites.entry.Stalactite;
import twilightforest.init.TFEntities;
import twilightforest.init.custom.StructureSpeleothemConfigs;
import twilightforest.loot.TFLootTables;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** 小型空心矿山只开挖地下空间，地表沿用晨昏线原有的地形。 */
public final class ChronoHollowHillStructure extends Structure {
    public static final String ID = "small_hollow_hill";
    public static final MapCodec<ChronoHollowHillStructure> CODEC = simpleCodec(ChronoHollowHillStructure::new);
    public static final ResourceKey<LootTable> LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, DawnDuskTerminal.id("chests/" + ID));

    private static final int RADIUS = 15;
    private static final int ROOF = 14;
    private static final int COVER = 5;

    public ChronoHollowHillStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.CHRONO_HOLLOW_HILL.get();
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        var generator = context.chunkGenerator();
        var height = context.heightAccessor();
        var column = generator.getBaseColumn(x, z, height, context.randomState());
        int surface = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, height, context.randomState());
        // 指向主地表，让原版按地表群系筛选位置，避免使用空岛或矿室所在的洞穴群系。
        for (int lower : UnderIslandSurface.lowerLayers(
                (bx, y, bz) -> column.getBlock(y),
                Heightmap.Types.OCEAN_FLOOR_WG,
                height.getMinBuildHeight(),
                x,
                z,
                surface,
                y -> true)) {
            surface = lower;
        }

        // 基座向地板下延伸一格。矿室顶端须低于海平面，并保留完整的覆土。
        int minBase = Math.max(1, height.getMinBuildHeight()) + 1;
        int maxBase = Math.min(surface, generator.getSeaLevel()) - ROOF - COVER;
        if (minBase > maxBase) return Optional.empty();
        int base = Mth.randomBetweenInclusive(context.random(), minBase, maxBase);
        for (int y = base - 1; y < base + ROOF + COVER; y++) {
            var state = column.getBlock(y);
            if (state.isAir() || !state.getFluidState().isEmpty()) return Optional.empty();
        }

        var origin = new BlockPos(x, base, z);
        long seed = context.random().nextLong();
        return Optional.of(
                new GenerationStub(new BlockPos(x, surface, z), builder -> builder.addPiece(new Piece(origin, seed))));
    }

    public static final class Piece extends StructurePiece {
        // 点阵按矿室局部坐标取整。向外多取一圈，避免边缘的点因栅格取整而遗漏。
        private static final BoundingBox GRID = new BoundingBox(-RADIUS, 0, -RADIUS, RADIUS, 0, RADIUS).inflatedBy(7);
        private final long seed;

        public Piece(BlockPos base, long seed) {
            super(
                    ModStructures.CHRONO_HOLLOW_HILL_PIECE.get(),
                    0,
                    BoundingBox.fromCorners(base.offset(-RADIUS, -1, -RADIUS), base.offset(RADIUS, ROOF, RADIUS)));
            this.seed = seed;
        }

        public Piece(CompoundTag tag) {
            super(ModStructures.CHRONO_HOLLOW_HILL_PIECE.get(), tag);
            seed = tag.getLong("Seed");
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.putLong("Seed", seed);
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
            if (boundingBox.minY() <= 0) return;
            BlockPos center = boundingBox.getCenter().atY(boundingBox.minY() + 1);
            Map<BlockPos, Opening> openings = new HashMap<>();
            for (int x = Math.max(clip.minX(), boundingBox.minX());
                    x <= Math.min(clip.maxX(), boundingBox.maxX());
                    x++) {
                for (int z = Math.max(clip.minZ(), boundingBox.minZ());
                        z <= Math.min(clip.maxZ(), boundingBox.maxZ());
                        z++) {
                    var base = new BlockPos(x, center.getY(), z);
                    var opening = Opening.at(base, center);
                    if (opening != null && opening.carve(level, clip)) openings.put(base, opening);
                }
            }
            if (openings.isEmpty()) return;

            // 每个区块以相同的点阵和种子重建装饰。所有写入只落在本区块成功开挖的列内。
            var config = StructureSpeleothemConfigs.getConfigHolder(
                            level.registryAccess(), StructureSpeleothemConfigs.SMALL_HILL)
                    .value();
            var positions = RandomSource.create(seed).forkPositional();
            for (var local : config.latticeIterator(GRID, 0)) {
                var point = center.offset(local);
                if (Opening.at(point, center) == null) continue;
                RandomSource rng = positions.at(local);
                float roll = rng.nextFloat();
                if (roll < 0.05F) {
                    float angle = rng.nextFloat() * Mth.TWO_PI;
                    var target = point.offset(
                            Math.round(Mth.cos(angle) * Mth.SQRT_OF_TWO),
                            0,
                            Math.round(Mth.sin(angle) * Mth.SQRT_OF_TWO));
                    var site = openings.get(target);
                    if (site != null) site.placeSpecial(level, roll < 0.025F, positions.at(local.below()));
                }
                if (config.shouldDoAStalactite(rng))
                    spike(level, openings, point, config.getStalactite(rng), true, rng);
                if (roll >= 0.05F && config.shouldDoAStalagmite(rng))
                    spike(level, openings, point, config.getStalagmite(rng), false, rng);
            }
        }

        private static void spike(
                WorldGenLevel level,
                Map<BlockPos, Opening> openings,
                BlockPos point,
                Stalactite config,
                boolean hanging,
                RandomSource random) {
            int length = Mth.randomBetweenInclusive(
                    random, (int) (config.maxLength() * config.sizeVariation()), config.maxLength());
            int radius = (int) (length / 4.5F);
            Block material = config.ores()
                    .map(
                            entries -> WeightedRandomList.create(entries.stream()
                                            .map(entry -> WeightedEntry.wrap(entry.getFirst(), entry.getSecond()))
                                            .toList())
                                    .getRandom(random)
                                    .map(WeightedEntry.Wrapper::data)
                                    .orElse(Blocks.STONE),
                            block -> block);
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int distance = Math.max(Math.abs(dx), Math.abs(dz)) + Math.min(Math.abs(dx), Math.abs(dz)) / 2;
                    int size = distance == 0 ? length : random.nextInt((int) (length / (distance + 0.25F)));
                    var site = openings.get(point.offset(dx, 0, dz));
                    if (site != null) site.placeSpike(level, material, hanging, size);
                }
            }
        }
    }

    /** 由暮色森林小矿山的内顶面、内底面和球形遮罩的零点求出每一列的洞内高度。 */
    private record Opening(BlockPos floor, BlockPos roof) {
        private static final float INNER = 30.4F;
        private static final float MASK = INNER * 0.52F * INNER / (INNER + 1);

        static Opening at(BlockPos pos, BlockPos center) {
            float dx = pos.getX() - center.getX() - 0.5F;
            float dz = pos.getZ() - center.getZ() - 0.5F;
            float distSq = dx * dx + dz * dz;
            if (distSq >= MASK * MASK) return null;
            float dist = Mth.sqrt(distSq);
            float top = 6.5F + Mth.cos(dist / INNER * Mth.PI) * INNER * 0.675F / 3;
            float bottom = 1.5F - Mth.cos(dist / (INNER - 2) * Mth.PI) * (INNER - 2) * 0.1F / 3;
            int roof = Mth.ceil(Math.min(top, 0.5F + Mth.sqrt(MASK * MASK - distSq)));
            int floor = Mth.floor(bottom);
            if (roof - floor < 3) return null;
            return new Opening(pos.above(floor), pos.above(roof));
        }

        boolean carve(WorldGenLevel level, BoundingBox clip) {
            if (!clip.isInside(floor.below()) || !clip.isInside(roof)) return false;
            var pos = floor.mutable();
            // 遇到陡坡、覆土断层、地下水或已有设施时整列跳过，不留下悬空装饰。
            for (int y = floor.getY() - 1; y < roof.getY() + COVER; y++) {
                pos.setY(y);
                var state = level.getBlockState(pos);
                if (state.hasBlockEntity()
                        || state.is(BlockTags.FEATURES_CANNOT_REPLACE)
                        || !state.getFluidState().isEmpty()
                        || state.getDestroySpeed(level, pos) < 0) return false;
                if ((y <= floor.getY() || y >= roof.getY()) && !state.isSolidRender(level, pos)) return false;
            }
            for (int y = floor.getY() + 1; y < roof.getY(); y++) {
                level.setBlock(pos.setY(y), Blocks.CAVE_AIR.defaultBlockState(), 2);
            }
            return true;
        }

        void placeSpike(WorldGenLevel level, Block material, boolean hanging, int length) {
            var pos = (hanging ? roof : floor).mutable();
            int step = hanging ? -1 : 1;
            for (int i = 0; i < Math.min(length, roof.getY() - floor.getY() - 1); i++) {
                pos.move(0, step, 0);
                if (!level.isEmptyBlock(pos)
                        || hanging && level.getBlockState(pos.below()).hasBlockEntity()) break;
                level.setBlock(pos, material.defaultBlockState(), 2);
            }
        }

        void placeSpecial(WorldGenLevel level, boolean spawner, RandomSource random) {
            BlockPos pos = floor.above();
            if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())) return;
            level.setBlock(floor.below(), Blocks.COBBLESTONE.defaultBlockState(), 2);
            level.setBlock(floor, Blocks.COBBLESTONE.defaultBlockState(), 2);
            if (!spawner) {
                TFLootTables.generateChest(level, pos, Direction.SOUTH, false, LOOT);
                return;
            }
            level.setBlock(pos, Blocks.SPAWNER.defaultBlockState(), 2);
            if (level.getBlockEntity(pos) instanceof SpawnerBlockEntity entity) {
                EntityType<?> mob = switch (random.nextInt(10)) {
                    case 0, 1, 2 -> TFEntities.SWARM_SPIDER.get();
                    case 3, 4, 5 -> EntityType.SPIDER;
                    case 6, 7 -> EntityType.ZOMBIE;
                    case 8 -> EntityType.SILVERFISH;
                    default -> TFEntities.REDCAP.get();
                };
                entity.setEntityId(mob, random);
            }
        }
    }
}
