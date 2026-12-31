package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.terrain.content.ScarletMolybdenumOre;
import com.dawnduskterminal.modules.terrain.content.TerrainStones;
import com.dawnduskterminal.modules.terrain.ore.content.OverworldOres;
import com.dawnduskterminal.modules.terrain.ore.content.OwnOres;
import com.dawnduskterminal.world.structure.ChronoHollowHillStructure;
import com.dawnduskterminal.world.structure.ChronoHollowHillStructure.Size;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Block;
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
import twilightforest.init.TFEntities;

import java.util.HashSet;
import java.util.Set;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class ChronoHollowHillTests {
    @GameTest(template = "ddt_empty")
    public static void hillsStayBelowGroundAndAboveZero(GameTestHelper helper) {
        checkGeneration(helper, Size.SMALL, 31, 16);
        checkGeneration(helper, Size.MEDIUM, 65, 23);
        checkGeneration(helper, Size.LARGE, 97, 30);
        helper.succeed();
    }

    private static void checkGeneration(GameTestHelper helper, Size size, int width, int height) {
        var level = helper.getLevel();
        var access = level.registryAccess();
        var structure = access.registryOrThrow(Registries.STRUCTURE)
                .getOptional(DawnDuskTerminal.id(size.id))
                .orElseThrow();
        helper.assertTrue(
                structure instanceof ChronoHollowHillStructure && structure.type() == size.type,
                size.id + " 的结构类型与矿山规格不符。");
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
            helper.assertTrue(
                    box.getXSpan() == width
                            && box.getZSpan() == width
                            && box.getYSpan() == height
                            && start.getPieces().getFirst().getType() == size.pieceType,
                    size.id + " 的结构件或包围盒与矿山规格不符。");
            int surface = generator.getBaseHeight(
                    chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), Heightmap.Types.OCEAN_FLOOR_WG, level, random);
            helper.assertTrue(
                    box.minY() > 0 && box.maxY() + 5 <= Math.min(surface, generator.getSeaLevel()),
                    "矿室及基座须完全位于正高度的地下。");
            found++;
        }
        helper.assertTrue(found > 0, "固定种子的晨昏线地形必须有可用的矿山位置，未生成 " + size.id);
    }

    @GameTest(template = "ddt_large")
    public static void hillsCarveAndDecorateOnlyCoveredColumns(GameTestHelper helper) {
        // 三个样本合计须实际放出所有苍穹石背景的矿石，且不得混入原版矿石或紫苏岩矿石。
        var ores = new HashSet<Block>();
        ores.addAll(checkChamber(helper, Size.SMALL, 3767L, EntityType.SPIDER));
        ores.addAll(checkChamber(helper, Size.MEDIUM, 3767L, EntityType.ZOMBIE));
        ores.addAll(checkChamber(helper, Size.LARGE, 17L, TFEntities.SLIME_BEETLE.get()));
        var expected = Set.of(
                OverworldOres.CANOPY_STONE_COPPER_ORE.get(),
                OverworldOres.CANOPY_STONE_IRON_ORE.get(),
                OverworldOres.CANOPY_STONE_GOLD_ORE.get(),
                OverworldOres.CANOPY_STONE_REDSTONE_ORE.get(),
                OverworldOres.CANOPY_STONE_LAPIS_ORE.get(),
                OverworldOres.CANOPY_STONE_DIAMOND_ORE.get(),
                ScarletMolybdenumOre.SCARLET_MOLYBDENUM_ORE.get(),
                OwnOres.CARID_ORE.get(),
                OwnOres.TRANSFORE_ORE.get());
        helper.assertTrue(ores.equals(expected), "空心矿山的矿柱须覆盖全部九种苍穹石背景的矿石，实际为 " + ores);
        helper.succeed();
    }

    private static Set<Block> checkChamber(GameTestHelper helper, Size size, long seed, EntityType<?> expectedMob) {
        var level = helper.getLevel();
        // 超平坦测试场在负高度，取同一区块上方的空气测试最低允许高度，结束后清空。
        var template = helper.absolutePos(new BlockPos(15, 2, 15));
        var base = template.atY(Math.max(2, template.getY()));
        var piece = new ChronoHollowHillStructure.Piece(size, base, seed);
        int roof = piece.getBoundingBox().maxY() - base.getY();
        var context = StructurePieceSerializationContext.fromLevel(level);
        var tag = piece.createTag(context);
        var id = DawnDuskTerminal.id(size.id);
        helper.assertTrue(tag.getString("id").equals(id.toString()), "矿山结构件须按规格保存注册名。");
        var loaded =
                BuiltInRegistries.STRUCTURE_PIECE.getOptional(id).orElseThrow().load(context, tag);
        helper.assertTrue(tag.equals(loaded.createTag(context)), "矿室种子和包围盒应在重载后保持一致。");
        // 用赭石模拟围岩，便于区分原有顶盖与新生成的苍穹石柱。
        var rock = TerrainStones.OCHRE.get().defaultBlockState();
        var from = base.offset(-11, -1, -11);
        var to = base.offset(11, roof + 4, 11);
        var gap = base.offset(4, 0, 0);
        for (var pos : BlockPos.betweenClosed(from, to)) {
            helper.assertTrue(level.isEmptyBlock(pos), "测试区域内已有方块，不得覆盖。");
        }
        try {
            for (var pos : BlockPos.betweenClosed(from, to)) level.setBlock(pos, rock, 2);
            level.setBlock(gap.above(roof + 1), Blocks.AIR.defaultBlockState(), 2);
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
            helper.assertTrue(level.getBlockState(base.above(roof)).equals(rock), "矿山顶部的岩层不应改变。");
            // 固定种子下，此处原本为含矿钟乳石，减量后仍须保留石质柱体。
            var tip = base.offset(-6, roof - 1, 0);
            while (tip.getY() > base.getY() && level.getBlockState(tip).equals(rock)) tip = tip.below();
            helper.assertTrue(level.getBlockState(tip).is(TerrainStones.CANOPY_STONE.get()), size.id + " 减少的矿柱须改用苍穹石。");
            var loot = DawnDuskTerminal.id("chests/" + size.id);
            var ores = new HashSet<Block>();
            int air = 0, chests = 0, spawners = 0;
            for (var pos : BlockPos.betweenClosed(from, to)) {
                var state = level.getBlockState(pos);
                if (state.is(Blocks.CAVE_AIR)) air++;
                if (!state.hasBlockEntity()) {
                    if (!state.isAir()
                            && !state.equals(rock)
                            && !state.is(TerrainStones.CANOPY_STONE.get())
                            && !state.is(Blocks.COBBLESTONE)
                            && !state.is(Blocks.GLOWSTONE)) ores.add(state.getBlock());
                    continue;
                }
                helper.assertTrue(
                        level.getBlockState(pos.below()).is(Blocks.COBBLESTONE)
                                && level.getBlockState(pos.below(2)).is(Blocks.COBBLESTONE),
                        "宝箱和刷怪笼须有完整基座。");
                if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
                    helper.assertTrue(
                            chest.getLootTable() != null
                                    && loot.equals(chest.getLootTable().location())
                                    && level.isEmptyBlock(pos.above()),
                            "宝箱应使用 " + loot + "，且箱盖不得受阻。");
                    chests++;
                } else if (level.getBlockEntity(pos) instanceof SpawnerBlockEntity spawner) {
                    var mob = spawner.saveWithoutMetadata(level.registryAccess())
                            .getCompound("SpawnData")
                            .getCompound("entity")
                            .getString("id");
                    helper.assertTrue(
                            EntityType.getKey(expectedMob).toString().equals(mob), size.id + " 的刷怪笼生物与预期不符，实际为 " + mob);
                    spawners++;
                }
            }
            helper.assertFalse(ores.isEmpty(), size.id + " 应生成矿柱。");
            helper.assertTrue(
                    air > 500 && chests > 0 && spawners > 0,
                    size.id + " 应生成矿室、宝箱和刷怪笼，实际数量为 " + air + "、" + chests + "、" + spawners);
            return ores;
        } finally {
            for (var pos : BlockPos.betweenClosed(from, to)) {
                if (level.getBlockState(pos).hasBlockEntity()) level.removeBlockEntity(pos);
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }
}
