package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.StructureRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;

import java.util.List;
import java.util.Optional;

/** 塔木瞭望塔以首层地板定位，绕塔心旋转并保留五格深的地下室。 */
public final class TowerwoodWatchtowerStructure extends TowerwoodStructure {
    public static final String ID = "towerwood_watchtower";
    public static final MapCodec<TowerwoodWatchtowerStructure> CODEC = simpleCodec(TowerwoodWatchtowerStructure::new);
    private static final ResourceLocation TEMPLATE = DawnDuskTerminal.id(ID);
    public static final int GROUND = 5;

    public TowerwoodWatchtowerStructure(StructureSettings settings) {
        super(settings, TEMPLATE);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        int y = height(context, x, z, Heightmap.Types.WORLD_SURFACE_WG);
        if (!isValidSurfaceBiome(context, x, y, z)) return Optional.empty();
        var manager = context.structureTemplateManager();
        var template = manager.get(TEMPLATE).orElseThrow();
        int bottom = y - GROUND;
        if (bottom < context.heightAccessor().getMinBuildHeight()
                || bottom + template.getSize().getY() > context.heightAccessor().getMaxBuildHeight()
                || y != height(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG)) {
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
    public StructureType<?> type() {
        return StructureRegistry.TOWERWOOD_WATCHTOWER.get();
    }
}
