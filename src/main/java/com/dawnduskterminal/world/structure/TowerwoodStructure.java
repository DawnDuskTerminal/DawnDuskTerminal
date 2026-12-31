package com.dawnduskterminal.world.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import twilightforest.block.HorizontalHollowLogBlock;
import twilightforest.init.TFBlocks;

import java.util.List;
import java.util.Optional;

/** 塔木建筑以整体模板定位，在各区块内同步暮色森林烛台的状态。 */
abstract class TowerwoodStructure extends Structure {
    private final ResourceLocation templateId;

    TowerwoodStructure(StructureSettings settings, ResourceLocation templateId) {
        super(settings);
        this.templateId = templateId;
    }

    /** 仓库和医院共用浅地基，旋转后按实际占地检查地形。 */
    final Optional<GenerationStub> surfaceBuilding(GenerationContext context, StructureProcessor... processors) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        int y = height(context, x, z, Heightmap.Types.WORLD_SURFACE_WG);
        if (!isValidSurfaceBiome(context, x, y, z)) return Optional.empty();
        var manager = context.structureTemplateManager();
        var size = manager.get(templateId).orElseThrow().getSize();
        if (y - 1 < context.heightAccessor().getMinBuildHeight()
                || y - 1 + size.getY() > context.heightAccessor().getMaxBuildHeight()
                || y != height(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG)) {
            return Optional.empty();
        }

        Rotation rotation = Rotation.getRandom(context.random());
        BlockPos center = new BlockPos(x, y, z);
        // 模板最底层埋入地下一格。刚性结构件的地面基准上移一格，与首层地板对齐。
        BlockPos origin = center.below().subtract(new BlockPos(size.getX() / 2, 0, size.getZ() / 2).rotate(rotation));
        var factory = processors.length == 0
                ? StructurePoolElement.single(templateId.toString())
                : StructurePoolElement.single(
                        templateId.toString(), Holder.direct(new StructureProcessorList(List.of(processors))));
        var element = factory.apply(StructureTemplatePool.Projection.RIGID);
        var bounds = element.getBoundingBox(manager, origin, rotation);
        // 在旋转后的四角和四边中点检查高差，避免跨越河面或陡崖。
        for (int edgeX : new int[] {bounds.minX(), x, bounds.maxX()}) {
            for (int edgeZ : new int[] {bounds.minZ(), z, bounds.maxZ()}) {
                if (edgeX == x && edgeZ == z) continue;
                int h = height(context, edgeX, edgeZ, Heightmap.Types.WORLD_SURFACE_WG);
                if (Math.abs(h - y) > 6 || h != height(context, edgeX, edgeZ, Heightmap.Types.OCEAN_FLOOR_WG)) {
                    return Optional.empty();
                }
            }
        }
        return Optional.of(new GenerationStub(
                center,
                pieces -> pieces.addPiece(new PoolElementStructurePiece(
                        manager, element, origin, 1, rotation, bounds, LiquidSettings.IGNORE_WATERLOGGING))));
    }

    @Override
    public void afterPlace(
            WorldGenLevel level,
            StructureManager manager,
            ChunkGenerator generator,
            RandomSource random,
            BoundingBox box,
            ChunkPos chunkPos,
            PiecesContainer pieces) {
        // 烛台首次放置时先按空的方块实体清除三根蜡烛的状态，模板随后才写入蜡烛数据。
        // 只在本区块内同步模板中的烛台，不触碰已经正确生成的方块。
        var template = level.getLevel().getStructureManager().get(templateId).orElseThrow();
        for (var piece : pieces.pieces()) {
            if (!(piece instanceof PoolElementStructurePiece pool)) continue;
            var settings =
                    new StructurePlaceSettings().setRotation(pool.getRotation()).setBoundingBox(box);
            for (var info : template.filterBlocks(pool.getPosition(), settings, TFBlocks.CANDELABRA.get())) {
                var state = level.getBlockState(info.pos());
                if (state.is(TFBlocks.CANDELABRA.get()) && state != info.state()) {
                    level.setBlock(info.pos(), info.state(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    // 定位命令会遍历大量候选区块。先按原版的地表采样点筛选群系，再检查整个地基。
    static boolean isValidSurfaceBiome(GenerationContext context, int x, int y, int z) {
        var biome = context.chunkGenerator()
                .getBiomeSource()
                .getNoiseBiome(
                        QuartPos.fromBlock(x),
                        QuartPos.fromBlock(y),
                        QuartPos.fromBlock(z),
                        context.randomState().sampler());
        return context.validBiome().test(biome);
    }

    static int height(GenerationContext context, int x, int z, Heightmap.Types type) {
        return context.chunkGenerator().getBaseHeight(x, z, type, context.heightAccessor(), context.randomState());
    }

    static StructureTemplate.StructureBlockInfo rotateHollowLog(
            StructureTemplate.StructureBlockInfo current, Rotation rotation) {
        var state = current.state();
        // 暮色森林的横向空心原木未实现水平旋转，仅在转过四分之一圈时交换 X 与 Z。
        if (state.getBlock() instanceof HorizontalHollowLogBlock
                && (rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90)) {
            return new StructureTemplate.StructureBlockInfo(
                    current.pos(), state.cycle(HorizontalHollowLogBlock.HORIZONTAL_AXIS), current.nbt());
        }
        return current;
    }
}
