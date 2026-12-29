package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.terrain.content.TerrainStones;
import com.dawnduskterminal.structure.ChronoHollowHillStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class ChronoHollowHillTests {
    @GameTest(template = "ddt_empty")
    public static void smallHillStaysBelowGroundAndAboveZero(GameTestHelper helper) {
        var level = helper.getLevel();
        var access = level.registryAccess();
        var structure = access.registryOrThrow(Registries.STRUCTURE)
                .getOptional(DawnDuskTerminal.id(ChronoHollowHillStructure.ID))
                .orElseThrow();
        helper.assertTrue(structure instanceof ChronoHollowHillStructure, "小型空心矿山应使用本模组的结构类型。");
        helper.assertFalse(
                structure.biomes().stream().anyMatch(b -> b.is(DawnDuskTerminal.id("old_growth_birch_forest"))),
                "红草树林不得生成空心矿山。");
        var noise = access.registryOrThrow(Registries.NOISE_SETTINGS)
                .getHolderOrThrow(ResourceKey.create(Registries.NOISE_SETTINGS, DawnDuskTerminal.id("chrono")));
        var source = new FixedBiomeSource(structure.biomes().get(0));
        var generator = new NoiseBasedChunkGenerator(source, noise);
        var random = RandomState.create(noise.value(), access.lookupOrThrow(Registries.NOISE), 12345L);
        int found = 0;
        for (int i = 0; i < 32 && found < 3; i++) {
            var chunk = new ChunkPos(i * 17 - 40, i * 11 - 60);
            var start = structure.generate(
                    access,
                    generator,
                    source,
                    random,
                    level.getStructureManager(),
                    12345L,
                    chunk,
                    0,
                    level,
                    structure.biomes()::contains);
            if (!start.isValid()) continue;
            var box = start.getBoundingBox();
            int surface = generator.getBaseHeight(
                    chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), Heightmap.Types.OCEAN_FLOOR_WG, level, random);
            helper.assertTrue(
                    box.minY() > 0 && box.maxY() + 5 <= Math.min(surface, generator.getSeaLevel()),
                    "矿室及基座须完全位于正高度的地下。");
            found++;
        }
        helper.assertTrue(found > 0, "固定种子的晨昏线地形必须有可用的小型空心矿山位置。");
        helper.succeed();
    }

    @GameTest(template = "ddt_large")
    public static void smallHillCarvesAndDecoratesOnlyCoveredColumns(GameTestHelper helper) {
        var level = helper.getLevel();
        // 超平坦测试场在负高度，取同一区块上方的空气测试最低允许高度，结束后清空。
        var template = helper.absolutePos(new BlockPos(15, 2, 15));
        var base = template.atY(Math.max(2, template.getY()));
        var piece = new ChronoHollowHillStructure.Piece(base, 17L);
        var context = StructurePieceSerializationContext.fromLevel(level);
        var tag = piece.createTag(context);
        var loaded = new ChronoHollowHillStructure.Piece(tag);
        helper.assertTrue(tag.equals(loaded.createTag(context)), "矿室种子和包围盒应在重载后保持一致。");
        var rock = TerrainStones.CANOPY_STONE.get().defaultBlockState();
        var from = base.offset(-11, -1, -11);
        var to = base.offset(11, 18, 11);
        var gap = base.offset(4, 0, 0);
        for (var pos : BlockPos.betweenClosed(from, to)) {
            helper.assertTrue(level.isEmptyBlock(pos), "测试区域内已有方块，不得覆盖。");
        }
        try {
            for (var pos : BlockPos.betweenClosed(from, to)) level.setBlock(pos, rock, 2);
            level.setBlock(gap.above(15), Blocks.AIR.defaultBlockState(), 2);
            for (int side = 0; side < 2; side++) {
                var clip = side == 0
                        ? BoundingBox.fromCorners(from, to.west(12))
                        : BoundingBox.fromCorners(from.east(11), to);
                (side == 0 ? piece : loaded)
                        .postProcess(
                                level,
                                level.structureManager(),
                                level.getChunkSource().getGenerator(),
                                level.random,
                                clip,
                                new ChunkPos(base),
                                base);
                if (side == 0)
                    helper.assertTrue(level.getBlockState(base.above(6)).equals(rock), "未生成的一侧不应被改写。");
            }
            helper.assertTrue(level.getBlockState(gap.above(6)).equals(rock), "覆土不足时不得挖穿该列。");
            helper.assertTrue(level.getBlockState(base.above(14)).equals(rock), "矿山顶部的岩层不应改变。");
            int air = 0, ore = 0, chests = 0, spawners = 0;
            for (var pos : BlockPos.betweenClosed(from, to)) {
                var state = level.getBlockState(pos);
                if (state.is(Blocks.CAVE_AIR)) air++;
                if (state.is(Blocks.IRON_ORE)
                        || state.is(Blocks.COPPER_ORE)
                        || state.is(Blocks.COAL_ORE)
                        || state.is(Blocks.GLOWSTONE)) ore++;
                if (!state.hasBlockEntity()) continue;
                helper.assertTrue(
                        level.getBlockState(pos.below()).is(Blocks.COBBLESTONE)
                                && level.getBlockState(pos.below(2)).is(Blocks.COBBLESTONE),
                        "宝箱和刷怪笼须有完整基座。");
                if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
                    helper.assertTrue(
                            ChronoHollowHillStructure.LOOT.equals(chest.getLootTable())
                                    && level.isEmptyBlock(pos.above()),
                            "宝箱应使用晨昏线战利品表，且箱盖不得受阻。");
                    chests++;
                } else if (level.getBlockEntity(pos) instanceof SpawnerBlockEntity) {
                    spawners++;
                }
            }
            helper.assertTrue(
                    air > 500 && ore > 0 && chests > 0 && spawners > 0,
                    "固定种子应生成矿室、矿石、宝箱和刷怪笼，实际数量为 " + air + "、" + ore + "、" + chests + "、" + spawners);
        } finally {
            for (var pos : BlockPos.betweenClosed(from, to)) {
                if (level.getBlockState(pos).hasBlockEntity()) level.removeBlockEntity(pos);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        helper.succeed();
    }
}
