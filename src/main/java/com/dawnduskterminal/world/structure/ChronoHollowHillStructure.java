package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.terrain.content.TerrainStones;
import com.dawnduskterminal.modules.terrain.ore.registry.ChronoOreRegistry;
import com.dawnduskterminal.world.UnderIslandSurface;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;
import twilightforest.data.custom.stalactites.entry.Stalactite;
import twilightforest.data.custom.stalactites.entry.StalactiteReloadListener;
import twilightforest.init.TFEntities;
import twilightforest.init.custom.StructureSpeleothemConfigs;
import twilightforest.loot.TFLootTables;
import twilightforest.world.components.structures.StructureSpeleothemConfig;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/** 空心矿山只开挖地下空间，地表沿用晨昏线原有的地形。 */
public final class ChronoHollowHillStructure extends Structure {
    private static final int COVER = 5;
    private final Size size;

    /** 结构与结构件的注册名共同标识规格，旧版小型矿山的结构件无须补写存档字段。 */
    public enum Size {
        SMALL(1, 15, StructureSpeleothemConfigs.SMALL_HILL),
        MEDIUM(2, 32, StructureSpeleothemConfigs.MEDIUM_HILL),
        LARGE(3, 48, StructureSpeleothemConfigs.LARGE_HILL);

        public final String id;
        public final StructureType<ChronoHollowHillStructure> type;
        public final StructurePieceType pieceType;
        private final ResourceKey<StructureSpeleothemConfig> speleothems;
        private final ResourceKey<LootTable> loot;
        private final int radius;
        private final int roof;
        private final float inner;
        private final float maskSq;
        private final float floorOffset;
        private final BoundingBox grid;

        Size(int grade, int radius, ResourceKey<StructureSpeleothemConfig> speleothems) {
            this.speleothems = speleothems;
            id = speleothems.location().getPath();
            loot = ResourceKey.create(Registries.LOOT_TABLE, DawnDuskTerminal.id("chests/" + id));
            var codec = simpleCodec(settings -> new ChronoHollowHillStructure(settings, this));
            type = () -> codec;
            pieceType = (context, tag) -> new Piece(this, tag);

            // 仅取暮色森林内腔的密度函数。包围盒半径覆盖所有净高足够的列。
            this.radius = radius;
            inner = (grade * 4 + 0.8F) * 8 - 8;
            maskSq = Mth.square(inner * 0.52F * inner / (inner + 1));
            floorOffset = grade + grade / 2 + 0.5F;
            roof = Mth.ceil(6.5F + inner * 0.675F / 3);
            // 点阵按局部坐标取整，向外多取一圈以免遗漏边缘的点。
            grid = new BoundingBox(-radius, 0, -radius, radius, 0, radius).inflatedBy(7);
        }

        private EntityType<?> spawnerMob(RandomSource random) {
            return switch (this) {
                case SMALL ->
                    switch (random.nextInt(10)) {
                        case 0, 1, 2 -> TFEntities.SWARM_SPIDER.get();
                        case 3, 4, 5 -> EntityType.SPIDER;
                        case 6, 7 -> EntityType.ZOMBIE;
                        case 8 -> EntityType.SILVERFISH;
                        default -> TFEntities.REDCAP.get();
                    };
                case MEDIUM ->
                    switch (random.nextInt(10)) {
                        case 0, 1, 2 -> TFEntities.REDCAP.get();
                        case 3, 4, 5 -> EntityType.ZOMBIE;
                        case 6, 7 -> EntityType.SKELETON;
                        case 8 -> TFEntities.SWARM_SPIDER.get();
                        default -> EntityType.CAVE_SPIDER;
                    };
                case LARGE ->
                    switch (random.nextInt(11)) {
                        case 0 -> TFEntities.SLIME_BEETLE.get();
                        case 1 -> TFEntities.FIRE_BEETLE.get();
                        case 2 -> TFEntities.PINCH_BEETLE.get();
                        case 3, 4, 5 -> EntityType.SKELETON;
                        case 6, 7, 8 -> EntityType.CAVE_SPIDER;
                        case 9 -> EntityType.CREEPER;
                        default -> TFEntities.WRAITH.get();
                    };
            };
        }
    }

    private ChronoHollowHillStructure(StructureSettings settings, Size size) {
        super(settings);
        this.size = size;
    }

    @Override
    public StructureType<?> type() {
        return size.type;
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
        int maxBase = Math.min(surface, generator.getSeaLevel()) - size.roof - COVER;
        if (minBase > maxBase) return Optional.empty();
        int base = Mth.randomBetweenInclusive(context.random(), minBase, maxBase);
        for (int y = base - 1; y < base + size.roof + COVER; y++) {
            var state = column.getBlock(y);
            if (state.isAir() || !state.getFluidState().isEmpty()) return Optional.empty();
        }

        var origin = new BlockPos(x, base, z);
        long seed = context.random().nextLong();
        return Optional.of(new GenerationStub(
                new BlockPos(x, surface, z), builder -> builder.addPiece(new Piece(size, origin, seed))));
    }

    public static final class Piece extends StructurePiece {
        private static final List<Supplier<? extends Block>> ORES = ChronoOreRegistry.canopyStoneOres();
        private final Size size;
        private final long seed;

        public Piece(Size size, BlockPos base, long seed) {
            super(
                    size.pieceType,
                    0,
                    BoundingBox.fromCorners(
                            base.offset(-size.radius, -1, -size.radius),
                            base.offset(size.radius, size.roof, size.radius)));
            this.size = size;
            this.seed = seed;
        }

        private Piece(Size size, CompoundTag tag) {
            super(size.pieceType, tag);
            this.size = size;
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
                    var opening = Opening.at(base, center, size);
                    if (opening != null && opening.carve(level, clip)) openings.put(base, opening);
                }
            }
            if (openings.isEmpty()) return;

            // 每个区块以相同的点阵和种子重建装饰。所有写入只落在本区块成功开挖的列内。
            var config = StructureSpeleothemConfigs.getConfigHolder(level.registryAccess(), size.speleothems)
                    .value();
            var oreShapes = StalactiteReloadListener.ORE_STALACTITES_PER_HILL.getOrDefault(
                    config.speleothemVarietyType(), List.of());
            Block stone = TerrainStones.CANOPY_STONE.get();
            var positions = RandomSource.create(seed).forkPositional();
            // 暮色森林的钟乳石最长为 12 格，横向延伸两格。相邻区块的柱心也可能影响本区块。
            var nearby = clip.inflatedBy(2);
            for (var local : config.latticeIterator(size.grid, 0)) {
                var point = center.offset(local);
                if (!nearby.isInside(point) || Opening.at(point, center, size) == null) continue;
                RandomSource rng = positions.at(local);
                float roll = rng.nextFloat();
                if (roll < 0.05F) {
                    float angle = rng.nextFloat() * Mth.TWO_PI;
                    var target = point.offset(
                            Math.round(Mth.cos(angle) * Mth.SQRT_OF_TWO),
                            0,
                            Math.round(Mth.sin(angle) * Mth.SQRT_OF_TWO));
                    var site = openings.get(target);
                    if (site != null) site.placeSpecial(level, size, roll < 0.025F, positions.at(local.below()));
                }
                if (config.shouldDoAStalactite(rng)) {
                    var shape = config.getStalactite(rng);
                    Block material =
                            oreShapes.contains(shape) ? hillMaterial(shape, positions.at(local.above())) : stone;
                    spike(level, openings, point, shape, material, true, rng);
                }
                if (roll >= 0.05F && config.shouldDoAStalagmite(rng)) {
                    spike(level, openings, point, config.getStalagmite(rng), stone, false, rng);
                }
            }
        }

        private static Block hillMaterial(Stalactite shape, RandomSource random) {
            // 按局部坐标独立减半，保留照明用的萤石。三种矿山均位于苍穹石层，按背景岩选择矿石。
            if (random.nextBoolean()) return TerrainStones.CANOPY_STONE.get();
            if (shape.ores().right().orElse(null) == Blocks.GLOWSTONE) return Blocks.GLOWSTONE;
            return ORES.get(random.nextInt(ORES.size())).get();
        }

        private static void spike(
                WorldGenLevel level,
                Map<BlockPos, Opening> openings,
                BlockPos point,
                Stalactite shape,
                Block material,
                boolean hanging,
                RandomSource random) {
            int length = Mth.randomBetweenInclusive(
                    random, (int) (shape.maxLength() * shape.sizeVariation()), shape.maxLength());
            int radius = (int) (length / 4.5F);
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

    /** 由暮色森林矿山的内顶面、内底面和球形遮罩的零点求出每一列的洞内高度。 */
    private record Opening(BlockPos floor, BlockPos roof) {
        static Opening at(BlockPos pos, BlockPos center, Size size) {
            float dx = pos.getX() - center.getX() - 0.5F;
            float dz = pos.getZ() - center.getZ() - 0.5F;
            float distSq = dx * dx + dz * dz;
            if (distSq >= size.maskSq) return null;
            float dist = Mth.sqrt(distSq);
            float inner = size.inner;
            float top = 6.5F + Mth.cos(dist / inner * Mth.PI) * inner * 0.675F / 3;
            float bottom = size.floorOffset - Mth.cos(dist / (inner - 2) * Mth.PI) * (inner - 2) * 0.1F / 3;
            int roof = Mth.ceil(Math.min(top, 0.5F + Mth.sqrt(size.maskSq - distSq)));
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

        void placeSpecial(WorldGenLevel level, Size size, boolean spawner, RandomSource random) {
            BlockPos pos = floor.above();
            if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())) return;
            level.setBlock(floor.below(), Blocks.COBBLESTONE.defaultBlockState(), 2);
            level.setBlock(floor, Blocks.COBBLESTONE.defaultBlockState(), 2);
            if (!spawner) {
                TFLootTables.generateChest(level, pos, Direction.SOUTH, false, size.loot);
                return;
            }
            level.setBlock(pos, Blocks.SPAWNER.defaultBlockState(), 2);
            if (level.getBlockEntity(pos) instanceof SpawnerBlockEntity entity) {
                entity.setEntityId(size.spawnerMob(random), random);
            }
        }
    }
}
