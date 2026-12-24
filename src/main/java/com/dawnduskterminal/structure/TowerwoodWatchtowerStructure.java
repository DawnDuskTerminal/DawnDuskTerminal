package com.dawnduskterminal.structure;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.ModStructures;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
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
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import twilightforest.init.TFBlocks;

import java.util.List;
import java.util.Optional;

/** 塔木瞭望塔以首层地板定位，绕塔心旋转并保留五格深的地下室。 */
public final class TowerwoodWatchtowerStructure extends Structure {
    public static final String ID = "towerwood_watchtower";
    public static final MapCodec<TowerwoodWatchtowerStructure> CODEC = simpleCodec(TowerwoodWatchtowerStructure::new);
    private static final ResourceLocation TEMPLATE = DawnDuskTerminal.id(ID);
    public static final int GROUND = 5;

    public TowerwoodWatchtowerStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        int y = height(context, x, z, Heightmap.Types.WORLD_SURFACE_WG);
        var manager = context.structureTemplateManager();
        var template = manager.get(TEMPLATE).orElseThrow();
        int bottom = y - GROUND;
        if (bottom < context.heightAccessor().getMinBuildHeight()
                || bottom + template.getSize().getY() > context.heightAccessor().getMaxBuildHeight()) {
            return Optional.empty();
        }

        // 同时检查八边形基础的四条直边，避开水面、陡坡和悬空的地下室。
        for (var direction : Direction.Plane.HORIZONTAL) {
            int edgeX = x + 4 * direction.getStepX();
            int edgeZ = z + 4 * direction.getStepZ();
            int edgeY = height(context, edgeX, edgeZ, Heightmap.Types.WORLD_SURFACE_WG);
            if (Math.abs(edgeY - y) > 2 || edgeY != height(context, edgeX, edgeZ, Heightmap.Types.OCEAN_FLOOR_WG)) {
                return Optional.empty();
            }
        }
        if (y != height(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG)) {
            return Optional.empty();
        }
        long seed = context.random().nextLong();
        Rotation rotation = Rotation.getRandom(context.random());
        // 拼图件绕模板原点旋转，反向扣除旋转后的半径，使塔心始终位于区块中心。
        BlockPos offset = new BlockPos(
                template.getSize().getX() / 2, 0, template.getSize().getZ() / 2);
        BlockPos origin = new BlockPos(x, bottom, z).subtract(offset.rotate(rotation));
        return Optional.of(new GenerationStub(new BlockPos(x, y, z), pieces -> {
            var processors = Holder.direct(new StructureProcessorList(List.of(new WatchtowerProcessor(seed))));
            var element = StructurePoolElement.single(TEMPLATE.toString(), processors)
                    .apply(StructureTemplatePool.Projection.RIGID);
            var box = element.getBoundingBox(manager, origin, rotation);
            pieces.addPiece(new PoolElementStructurePiece(
                    manager, element, origin, 0, rotation, box, LiquidSettings.IGNORE_WATERLOGGING));
        }));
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
        var template = level.getLevel().getStructureManager().get(TEMPLATE).orElseThrow();
        for (var piece : pieces.pieces()) {
            if (!(piece instanceof PoolElementStructurePiece pool)) continue;
            var settings =
                    new StructurePlaceSettings().setRotation(pool.getRotation()).setBoundingBox(box);
            for (var info : template.filterBlocks(pool.getPosition(), settings, TFBlocks.CANDELABRA.get())) {
                if (!box.isInside(info.pos())) continue;
                var state = level.getBlockState(info.pos());
                if (state.is(TFBlocks.CANDELABRA.get()) && state != info.state()) {
                    level.setBlock(info.pos(), info.state(), Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    private static int height(GenerationContext context, int x, int z, Heightmap.Types type) {
        return context.chunkGenerator().getBaseHeight(x, z, type, context.heightAccessor(), context.randomState());
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.TOWERWOOD_WATCHTOWER.get();
    }
}
