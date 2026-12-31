package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.creature.livingarmor.content.LivingArmor;
import com.dawnduskterminal.modules.terrain.content.RosyGround;
import com.dawnduskterminal.world.DarkForestSpawns;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFEntities;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class DarkForestSpawnTests {
    /** 期望的权重：地面三只共 30，砷铅铁那两只共 30 */
    private static final Map<String, Integer> EXPECTED = Map.of(
            "dawnduskterminal:living_armor", 10,
            "twilightforest:king_spider", 10,
            "twilightforest:pinch_beetle", 10,
            "twilightforest:carminite_ghastling", 15,
            "twilightforest:carminite_ghastguard", 15);

    /**
     * 群系 JSON 的 {@code spawners.monster} 里正好是这五只、权重对得上
     *
     * <p>读的是<b>注册表里那份群系</b>而不是文件：这条用例挂了说明数据包没加载对，
     * 而不是某个数字写错
     */
    @GameTest(template = "ddt_empty")
    public static void biomeListsTheDarkForestSpawners(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Holder<Biome> biome =
                level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(DarkForestSpawns.BIOME);
        Map<String, Integer> actual = new HashMap<>();
        for (MobSpawnSettings.SpawnerData data :
                biome.value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap()) {
            actual.put(
                    BuiltInRegistries.ENTITY_TYPE.getKey(data.type).toString(),
                    data.getWeight().asInt());
        }
        helper.assertTrue(
                actual.equals(EXPECTED),
                "dawnduskterminal:dark_forest monsters must be " + EXPECTED + ", got " + actual);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void blockRulesFollowTheRequest(GameTestHelper helper) {
        BlockState rosyGrass = RosyGround.ROSY_GRASS.get().defaultBlockState();
        BlockState rosyDirt = RosyGround.ROSY_DIRT.get().defaultBlockState();
        BlockState darkLeaves = TFBlocks.DARK_LEAVES.get().defaultBlockState();
        BlockState hardenedDarkLeaves = TFBlocks.HARDENED_DARK_LEAVES.get().defaultBlockState();
        BlockState stone = Blocks.STONE.defaultBlockState();

        for (EntityType<?> ground : new EntityType<?>[] {
            LivingArmor.LIVING_ARMOR.get(), TFEntities.KING_SPIDER.get(), TFEntities.PINCH_BEETLE.get()
        }) {
            helper.assertTrue(DarkForestSpawns.allowsOn(ground, rosyGrass), ground + " must spawn on rosy grass");
            helper.assertTrue(DarkForestSpawns.allowsOn(ground, rosyDirt), ground + " must spawn on rosy dirt");
            helper.assertFalse(DarkForestSpawns.allowsOn(ground, darkLeaves), ground + " must not spawn on leaves");
            helper.assertFalse(DarkForestSpawns.allowsOn(ground, stone), ground + " must not spawn on stone");
        }
        for (EntityType<?> type :
                new EntityType<?>[] {TFEntities.CARMINITE_GHASTLING.get(), TFEntities.CARMINITE_GHASTGUARD.get()}) {
            helper.assertTrue(DarkForestSpawns.allowsOn(type, darkLeaves), type + " requires dark leaves");
            helper.assertTrue(DarkForestSpawns.allowsOn(type, hardenedDarkLeaves), type + " requires hardened leaves");
            helper.assertFalse(DarkForestSpawns.allowsOn(type, rosyGrass), type + " on rosy grass");
            helper.assertFalse(DarkForestSpawns.allowsOn(type, rosyDirt), type + " on rosy dirt");
            helper.assertFalse(DarkForestSpawns.allowsOn(type, stone), type + " on stone");
        }
        helper.assertTrue(DarkForestSpawns.allowsOn(EntityType.ZOMBIE, stone), "unrelated mob restricted");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "dark_forest_population")
    public static void canopyPopulationLimitsAreIndependent(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 8, 8));
        var previous = level.getBiome(pos).unwrapKey().orElseThrow();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        var players = List.of(player);
        var guard = TFEntities.CARMINITE_GHASTGUARD.get();
        var ghastling = TFEntities.CARMINITE_GHASTLING.get();
        helper.setBiome(DarkForestSpawns.BIOME);
        try {
            for (int index = 0; index < 6; index++) {
                helper.assertTrue(
                        DarkForestSpawns.hasCanopySpawnRoom(level, players, pos, ghastling),
                        "The first six ghastling slots must be available");
                helper.spawnWithNoFreeWill(ghastling, 5 + index, 8, 8);
            }
            helper.assertFalse(
                    DarkForestSpawns.hasCanopySpawnRoom(level, players, pos, ghastling),
                    "Six ghastlings must fill the ghastling quota");
            for (int index = 0; index < 4; index++) {
                helper.assertTrue(
                        DarkForestSpawns.hasCanopySpawnRoom(level, players, pos, guard),
                        "Ghastlings must leave all four guard slots available");
                helper.spawnWithNoFreeWill(guard, 4 + 2 * index, 8, 12);
            }
            helper.assertFalse(
                    DarkForestSpawns.hasCanopySpawnRoom(level, players, pos, guard),
                    "Four guards must fill the guard quota");
        } finally {
            helper.setBiome(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void canopyPassesNaturalSpawnChecksInDaylight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(8, 8, 8));
        var previous = level.getBiome(pos).unwrapKey().orElseThrow();
        level.setBlockAndUpdate(pos.below(), TFBlocks.HARDENED_DARK_LEAVES.get().defaultBlockState());
        helper.assertFalse(
                SpawnPlacements.isSpawnPositionOk(TFEntities.CARMINITE_GHASTLING.get(), level, pos),
                "hardened leaves outside the dark forest must still deny spawning");
        helper.setBiome(DarkForestSpawns.BIOME);
        try {
            helper.assertTrue(level.getBrightness(LightLayer.SKY, pos) > 7, "test requires an exposed canopy");
            helper.assertFalse(
                    SpawnPlacements.isSpawnPositionOk(EntityType.ZOMBIE, level, pos), "zombie on hardened leaves");
            for (var leaves : new net.minecraft.world.level.block.Block[] {
                TFBlocks.HARDENED_DARK_LEAVES.get(), TFBlocks.DARK_LEAVES.get()
            }) {
                level.setBlockAndUpdate(pos.below(), leaves.defaultBlockState());
                for (EntityType<?> type :
                        new EntityType<?>[] {TFEntities.CARMINITE_GHASTLING.get(), TFEntities.CARMINITE_GHASTGUARD.get()
                        }) {
                    helper.assertTrue(
                            SpawnPlacements.isSpawnPositionOk(type, level, pos), type + " placement on " + leaves);
                    helper.assertTrue(
                            SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, pos, level.random),
                            type + " daylight on " + leaves);
                }
            }
        } finally {
            helper.setBiome(previous);
        }
        helper.succeed();
    }
    /**
     * 否决只在 {@code dawnduskterminal:dark_forest} 里生效
     *
     * <p>测试世界是平原：把一只活盔甲摆在石头地上跑一遍监听器，结果必须是默认（放行）。
     * 这条挡的是「改坏暮色森林自己的刷怪」那类事故
     */
    @GameTest(template = "ddt_empty")
    public static void vetoOnlyAppliesToTheDarkForest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Mob armor = LivingArmor.LIVING_ARMOR.get().create(level);
        if (armor == null) {
            helper.fail("living_armor could not be created");
            return;
        }
        BlockPos pos = helper.absolutePos(new BlockPos(3, 4, 3));
        armor.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0.0F, 0.0F);
        MobSpawnEvent.PositionCheck event = new MobSpawnEvent.PositionCheck(armor, level, MobSpawnType.NATURAL, null);
        DarkForestSpawns.onPositionCheck(event);
        helper.assertTrue(
                event.getResult() == MobSpawnEvent.PositionCheck.Result.DEFAULT,
                "a spawn outside dawnduskterminal:dark_forest must not be touched, got " + event.getResult());
        armor.discard();
        helper.succeed();
    }

    private DarkForestSpawnTests() {}
}
