package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.StructureRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.List;
import java.util.Optional;

/**
 * 在原始白桦树林的地表放置一座塔木装饰门
 *
 * <p>结构只有一个整件模板，按 {@code WORLD_SURFACE_WG} 的高度落在区块中心；
 * 模板里的结构空位由 {@link BandProcessor} 跳过，因此下半段的空气不会挖掉原有地形。
 * 取向沿用原版旋转，每座门各自从结构随机数中取一个方向。
 */
public final class TowerwoodDecoGateStructure extends Structure {
    public static final String ID = "towerwood_deco_gate";

    public static final MapCodec<TowerwoodDecoGateStructure> CODEC = simpleCodec(TowerwoodDecoGateStructure::new);

    private static final ResourceLocation TEMPLATE = DawnDuskTerminal.id(ID);

    public TowerwoodDecoGateStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        var generator = context.chunkGenerator();
        int y = generator.getBaseHeight(
                x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
        if (y <= context.heightAccessor().getMinBuildHeight()
                || y
                        != generator.getBaseHeight(
                                x,
                                z,
                                Heightmap.Types.OCEAN_FLOOR_WG,
                                context.heightAccessor(),
                                context.randomState())) {
            return Optional.empty();
        }
        StructureTemplateManager manager = context.structureTemplateManager();
        StructureTemplate template = manager.get(TEMPLATE).orElse(null);
        if (template == null) {
            DawnDuskTerminal.LOGGER.warn(
                    "DawnDuskTerminal towerwood deco gate structure is missing template {}", TEMPLATE);
            return Optional.empty();
        }
        Rotation rotation = Rotation.getRandom(context.random());
        BoundingBox local = template.getBoundingBox(new StructurePlaceSettings().setRotation(rotation), BlockPos.ZERO);
        BlockPos origin = new BlockPos(x - (local.minX() + local.maxX()) / 2, y, z - (local.minZ() + local.maxZ()) / 2);
        return Optional.of(
                new GenerationStub(new BlockPos(x, y, z), pieces -> addPiece(context, pieces, rotation, origin)));
    }

    private static void addPiece(
            GenerationContext context, StructurePiecesBuilder pieces, Rotation rotation, BlockPos origin) {
        StructureTemplateManager manager = context.structureTemplateManager();
        Holder<StructureProcessorList> processors = Holder.direct(new StructureProcessorList(
                List.of(new BandProcessor(Integer.MIN_VALUE, Integer.MAX_VALUE, BandProcessor.Phase.ALL))));
        StructurePoolElement element = StructurePoolElement.single(TEMPLATE.toString(), processors)
                .apply(StructureTemplatePool.Projection.RIGID);
        BoundingBox box = element.getBoundingBox(manager, origin, rotation);
        pieces.addPiece(new PoolElementStructurePiece(
                manager, element, origin, 0, rotation, box, LiquidSettings.IGNORE_WATERLOGGING));
    }

    @Override
    public StructureType<?> type() {
        return StructureRegistry.TOWERWOOD_DECO_GATE.get();
    }
}
