package com.dawnduskterminal.world.structure;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.registry.StructureRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.EmptyPoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

import java.util.Optional;

/** 塔木仓库仅以主体参与地形适配，各层货架按原有货位独立抽取货物。 */
public final class TowerwoodWarehouseStructure extends TowerwoodStructure {
    public static final String ID = "towerwood_warehouse";
    public static final MapCodec<TowerwoodWarehouseStructure> CODEC = simpleCodec(TowerwoodWarehouseStructure::new);
    private static final ResourceLocation MAIN = DawnDuskTerminal.id(ID + "/main");
    private static final ResourceLocation CARGO = DawnDuskTerminal.id(ID + "/cargo");
    private static final ResourceLocation UPPER_CARGO = DawnDuskTerminal.id(ID + "/upper_cargo");

    public TowerwoodWarehouseStructure(StructureSettings settings) {
        super(settings, MAIN);
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        return surfaceBuilding(context);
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
        if (!(pieces.pieces().getFirst() instanceof PoolElementStructurePiece main)
                || !main.getBoundingBox().intersects(box)) return;
        super.afterPlace(level, manager, generator, random, box, chunkPos, pieces);
        var pools = level.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL);
        var templates = level.getLevel().getStructureManager();
        Rotation rotation = main.getRotation();
        for (int y : new int[] {2, 7, 13}) {
            var pool = pools.getOptional(y == 13 ? UPPER_CARGO : CARGO).orElseThrow();
            int left = y == 2 ? 6 : 5;
            for (int x : new int[] {left, 18 - left}) {
                boolean reverse = x == left;
                Rotation facing = reverse ? rotation.getRotated(Rotation.CLOCKWISE_180) : rotation;
                for (int z = 5; z <= 29; z += 6) {
                    if (y == 2 && z == 17) continue;
                    // 以货位前沿中点为锚点。跨区块的货物必须在每一块中抽中相同的模板。
                    BlockPos anchor =
                            main.getPosition().offset(new BlockPos(reverse ? x + 1 : x, y, z + 1).rotate(rotation));
                    var draw = RandomSource.create(BandProcessor.positionHash(anchor, level.getSeed()));
                    var cargo = pool.getRandomTemplate(draw);
                    if (cargo == EmptyPoolElement.INSTANCE) continue;
                    int halfDepth = cargo.getSize(templates, Rotation.NONE).getZ() / 2;
                    BlockPos origin = anchor.subtract(new BlockPos(0, 0, halfDepth).rotate(facing));
                    if (cargo.getBoundingBox(templates, origin, facing).intersects(box)) {
                        cargo.place(
                                templates,
                                level,
                                manager,
                                generator,
                                origin,
                                anchor,
                                facing,
                                box,
                                random,
                                LiquidSettings.IGNORE_WATERLOGGING,
                                false);
                    }
                }
            }
        }
    }

    @Override
    public StructureType<?> type() {
        return StructureRegistry.TOWERWOOD_WAREHOUSE.get();
    }
}
