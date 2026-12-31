package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.world.structure.ChronoHollowHillStructure;
import com.dawnduskterminal.world.structure.StructureExclusions;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFStructures;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class ChronoStructureTests {
    private static final Set<String> VANILLA = Set.of(
            "ruined_portal",
            "ruined_portal_jungle",
            "ruined_portal_mountain",
            "ruined_portal_swamp",
            "shipwreck",
            "shipwreck_beached");

    @GameTest(template = "ddt_empty")
    public static void onlySelectedForeignStructuresCanStart(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
        var expected =
                VANILLA.stream().map(ResourceLocation::withDefaultNamespace).collect(Collectors.toSet());
        expected.add(TFStructures.HOLLOW_TREE.location());
        var actual = registry.keySet().stream()
                .filter(id -> !DawnDuskTerminal.MOD_ID.equals(id.getNamespace()))
                .filter(StructureExclusions::isAllowed)
                .collect(Collectors.toSet());
        helper.assertTrue(actual.equals(expected), "晨昏线允许的外部结构不符合预期，实际为 " + actual);
        for (var id : actual) {
            var structure = registry.getOptional(id).orElseThrow();
            helper.assertTrue(
                    structure.biomes().stream()
                            .anyMatch(biome -> biome.unwrapKey()
                                    .orElseThrow()
                                    .location()
                                    .getNamespace()
                                    .equals(DawnDuskTerminal.MOD_ID)),
                    "保留的结构缺少晨昏线群系 " + id);
        }
        var tree = registry.getOptional(TFStructures.HOLLOW_TREE.location()).orElseThrow();
        helper.assertTrue(
                tree.biomes().stream().anyMatch(b -> b.is(DawnDuskTerminal.id("dark_forest"))),
                "排除黑森林倒木时不得更改巨大暮色橡木的群系。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void mazeGunsCanRollSeparatelyAndTogether(GameTestHelper helper) {
        var level = helper.getLevel();
        var table = level.getServer()
                .reloadableRegistries()
                .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, DawnDuskTerminal.id("chests/hedge_maze")));
        var params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                .create(LootContextParamSets.CHEST);
        boolean melonOnly = false, pumpkinOnly = false, both = false;
        for (int seed = 1; seed <= 512 && !(melonOnly && pumpkinOnly && both); seed++) {
            var items = table.getRandomItems(params, seed);
            boolean melon = items.stream().anyMatch(s -> s.is(Weapons.MELONGUN.get()));
            boolean pumpkin = items.stream().anyMatch(s -> s.is(Weapons.PUMPKINGUN.get()));
            if (melon)
                helper.assertTrue(
                        items.stream().anyMatch(s -> s.is(net.minecraft.world.item.Items.MELON) && s.getCount() >= 4),
                        "西瓜炮应当附带西瓜。");
            if (pumpkin)
                helper.assertTrue(
                        items.stream().anyMatch(s -> s.is(net.minecraft.world.item.Items.PUMPKIN) && s.getCount() >= 4),
                        "南瓜炮应当附带南瓜。");
            melonOnly |= melon && !pumpkin;
            pumpkinOnly |= pumpkin && !melon;
            both |= melon && pumpkin;
        }
        helper.assertTrue(melonOnly && pumpkinOnly && both, "普通迷宫箱必须能够单独抽出任一门果炮，也可以同时抽出两门。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void localStructuresUseRandomSpread(GameTestHelper helper) {
        var level = helper.getLevel();
        var access = level.registryAccess();
        var structures = access.registryOrThrow(Registries.STRUCTURE);
        var sets = access.registryOrThrow(Registries.STRUCTURE_SET);
        var noise = access.registryOrThrow(Registries.NOISE_SETTINGS)
                .getHolderOrThrow(ResourceKey.create(Registries.NOISE_SETTINGS, DawnDuskTerminal.id("chrono")));
        long seed = 43210L;
        var random = RandomState.create(noise.value(), access.lookupOrThrow(Registries.NOISE), seed);
        var source = new FixedBiomeSource(access.registryOrThrow(Registries.BIOME)
                .getHolderOrThrow(ResourceKey.create(Registries.BIOME, DawnDuskTerminal.id("forest"))));
        var generator = new NoiseBasedChunkGenerator(source, noise);
        var state = ChunkGeneratorStructureState.createForNormal(
                random, seed, source, access.lookupOrThrow(Registries.STRUCTURE_SET));
        for (String path : List.of(
                "fallen_trunk", "camp", "hedge_maze", "small_hollow_hill", "medium_hollow_hill", "large_hollow_hill")) {
            var id = DawnDuskTerminal.id(path);
            var structure = structures.getOptional(id).orElseThrow();
            var set = sets.getOptional(id).orElseThrow();
            helper.assertTrue(
                    StructureExclusions.isAllowed(id)
                            && set.structures().size() == 1
                            && set.structures().getFirst().structure().is(id)
                            && set.placement() instanceof RandomSpreadStructurePlacement,
                    "结构未使用独立的随机分布规则 " + id);
            helper.assertTrue(
                    structure.biomes().stream()
                            .allMatch(b -> b.unwrapKey()
                                    .orElseThrow()
                                    .location()
                                    .getNamespace()
                                    .equals(DawnDuskTerminal.MOD_ID)),
                    "项目结构引用了外部群系 " + id);
            if (!path.equals("camp")) {
                var excluded =
                        DawnDuskTerminal.id(path.equals("fallen_trunk") ? "dark_forest" : "old_growth_birch_forest");
                helper.assertFalse(
                        structure.biomes().stream().anyMatch(b -> b.is(excluded)),
                        "结构 " + id + " 仍会在排除的群系中生成 " + excluded);
            }

            // 空心矿山对覆盖层另有要求，由专用测试验证实际开挖。
            if (structure instanceof ChronoHollowHillStructure) continue;
            var placement = (RandomSpreadStructurePlacement) set.placement();
            if (path.equals("camp")) {
                var trunks = sets.getHolderOrThrow(
                        ResourceKey.create(Registries.STRUCTURE_SET, DawnDuskTerminal.id("fallen_trunk")));
                var trees = sets.getHolderOrThrow(
                        ResourceKey.create(Registries.STRUCTURE_SET, TFStructures.HOLLOW_TREE.location()));
                boolean nearTree = false, nearTrunk = false, clear = false;
                for (int region = -64; region <= 64; region++) {
                    var candidate = placement.getPotentialStructureChunk(seed, region * placement.spacing(), 0);
                    int x = candidate.x;
                    int z = candidate.z;
                    boolean tree = state.hasStructureChunkInRange(trees, x, z, 1);
                    boolean trunk = state.hasStructureChunkInRange(trunks, x, z, 2);
                    helper.assertTrue(
                            placement.isStructureChunk(state, x, z) == (!tree && !trunk),
                            "营地只应避让巨树和倒木，候选区块为 " + candidate);
                    nearTree |= tree && !trunk;
                    nearTrunk |= trunk && !tree;
                    clear |= !tree && !trunk;
                }
                helper.assertTrue(nearTree && nearTrunk && clear, "固定种子未覆盖两种避让及普通候选位置。");
            }
            var pos = placement.getPotentialStructureChunk(seed, 0, 0);
            var start = structure.generate(
                    access,
                    generator,
                    source,
                    random,
                    level.getStructureManager(),
                    seed,
                    pos,
                    0,
                    level,
                    structure.biomes()::contains);
            helper.assertTrue(start.isValid(), "在森林候选区块 " + pos + " 未能组装结构 " + id);
        }
        // 即使群系谓词放行，原有暮色结构也不能通过第二条入口重复生成。
        var trunk = structures.getOptional(TFStructures.FALLEN_TRUNK.location()).orElseThrow();
        var duplicate = trunk.generate(
                access,
                generator,
                source,
                random,
                level.getStructureManager(),
                seed,
                new ChunkPos(0, 0),
                0,
                level,
                b -> true);
        helper.assertFalse(duplicate.isValid(), "暮色森林原结构进入了晨昏线。");
        helper.succeed();
    }
}
