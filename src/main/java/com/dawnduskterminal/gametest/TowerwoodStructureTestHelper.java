package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.world.structure.StructureExclusions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;

import java.util.HashSet;
import java.util.function.ToIntFunction;

/** 以晨昏线噪声生成四个方向的建筑，逐区块放置，并汇总每座建筑的检查结果。 */
final class TowerwoodStructureTestHelper {
    private TowerwoodStructureTestHelper() {}

    static int checkRotations(GameTestHelper helper, String name, ToIntFunction<PoolElementStructurePiece> check) {
        var level = helper.getLevel();
        var access = level.registryAccess();
        var id = DawnDuskTerminal.id(name);
        var structure =
                access.registryOrThrow(Registries.STRUCTURE).getOptional(id).orElseThrow();
        helper.assertTrue(
                StructureExclusions.isAllowed(id)
                        && access.registryOrThrow(Registries.STRUCTURE_SET).containsKey(id)
                        && structure.terrainAdaptation() == TerrainAdjustment.BEARD_BOX,
                "结构未放行或地形适配错误：" + id);
        helper.assertTrue(
                structure.biomes().size() == 1
                        && structure.biomes().get(0).is(DawnDuskTerminal.id("old_growth_birch_forest")),
                "结构生成群系错误：" + id);
        var noise = access.registryOrThrow(Registries.NOISE_SETTINGS)
                .getHolderOrThrow(ResourceKey.create(Registries.NOISE_SETTINGS, DawnDuskTerminal.id("chrono")));
        var biomes = new FixedBiomeSource(structure.biomes().get(0));
        var generator = new NoiseBasedChunkGenerator(biomes, noise);
        var random = RandomState.create(noise.value(), access.lookupOrThrow(Registries.NOISE), 12345L);
        var seen = new HashSet<Rotation>();
        var center = helper.absolutePos(new BlockPos(32, 4, 32));
        int total = 0;
        for (int i = 0; i < 256 && seen.size() < 4; i++) {
            var chunk = new ChunkPos(i * 13 - 48, i * 7 - 23);
            var start = structure.generate(
                    access,
                    generator,
                    biomes,
                    random,
                    level.getStructureManager(),
                    12345L,
                    chunk,
                    0,
                    level,
                    structure.biomes()::contains);
            if (!start.isValid()) continue;
            var main = (PoolElementStructurePiece) start.getPieces().getFirst();
            if (!seen.add(main.getRotation())) continue;
            helper.assertTrue(start.getPieces().size() == 1 && main.getGroundLevelDelta() == 1, "只有主体应参与地形适配");
            main.move(
                    center.getX() - chunk.getMiddleBlockX(),
                    center.getY() - main.getBoundingBox().minY(),
                    center.getZ() - chunk.getMiddleBlockZ());
            var box = main.getBoundingBox();
            ChunkPos.rangeClosed(
                            new ChunkPos(box.minX() >> 4, box.minZ() >> 4),
                            new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4))
                    .forEach(pos -> start.placeInChunk(
                            level,
                            level.structureManager(),
                            generator,
                            level.random,
                            new BoundingBox(
                                    pos.getMinBlockX(),
                                    box.minY(),
                                    pos.getMinBlockZ(),
                                    pos.getMaxBlockX(),
                                    box.maxY(),
                                    pos.getMaxBlockZ()),
                            pos));
            total += check.applyAsInt(main);
        }
        helper.assertTrue(seen.size() == 4, "结构未覆盖四个方向：" + id + seen);
        return total;
    }
}
