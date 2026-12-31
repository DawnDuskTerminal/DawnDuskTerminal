package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.surface.SandmanEntity;
import com.dawnduskterminal.modules.creature.surface.content.Sandman;
import com.dawnduskterminal.modules.terrain.content.Sands;
import com.dawnduskterminal.world.LocalSpawnLimit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class SandmanTests {
    private SandmanTests() {}

    @GameTest(template = "ddt_empty")
    public static void onlyBlueDesertListsSandmen(GameTestHelper helper) {
        var type = Sandman.ENTITY.get();
        helper.assertTrue(type.getCategory() == MobCategory.MONSTER, "沙人应占用原版敌对生物名额。");
        helper.assertTrue(SpawnPlacements.getPlacementType(type) == SpawnPlacementTypes.ON_GROUND, "沙人应在地面生成。");
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        var habitats = biomes.entrySet().stream()
                .filter(entry -> entry.getValue().getMobSettings().getMobs(MobCategory.MONSTER).unwrap().stream()
                        .anyMatch(mob -> mob.type == type))
                .map(entry -> entry.getKey().location())
                .toList();
        helper.assertTrue(habitats.equals(List.of(DawnDuskTerminal.id("blue_desert"))), "沙人只应在蓝色沙漠自然生成。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", skyAccess = true)
    public static void onlySurfaceRoadSandPassesNaturalPositionCheck(GameTestHelper helper) {
        var level = helper.getLevel();
        var type = Sandman.ENTITY.get();
        var mob = type.create(level);
        var cave = helper.absolutePos(new BlockPos(8, 4, 8));
        var surface = cave.above(3);
        for (var pos : BlockPos.betweenClosed(cave.offset(-1, -1, -1), cave.offset(1, 2, 1))) {
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(cave, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(cave.above(), Blocks.AIR.defaultBlockState());
        for (var pos : List.of(cave, surface)) {
            level.setBlockAndUpdate(pos.below(), Sands.ROAD_SAND.get().defaultBlockState());
            helper.assertTrue(SpawnPlacements.isSpawnPositionOk(type, level, pos), "两层路之沙均应满足地面与空间要求。");
        }
        helper.succeedWhen(() -> {
            helper.assertTrue(level.getMaxLocalRawBrightness(cave) == 0, "下层洞室应完全遮光。");
            var previous = level.getBiome(surface).unwrapKey().orElseThrow();
            helper.setBiome(ResourceKey.create(Registries.BIOME, DawnDuskTerminal.id("blue_desert")));
            try {
                mob.setPos(Vec3.atBottomCenterOf(cave));
                helper.assertFalse(EventHooks.checkSpawnPosition(mob, level, MobSpawnType.NATURAL), "地下路之沙应拒绝自然生成。");
                helper.assertTrue(mob.checkSpawnRules(level, MobSpawnType.SPAWNER), "刷怪笼应沿用原有的落点规则。");
                mob.setPos(Vec3.atBottomCenterOf(surface));
                helper.assertTrue(EventHooks.checkSpawnPosition(mob, level, MobSpawnType.NATURAL), "地表路之沙应通过最终落点检查。");
            } finally {
                helper.setBiome(previous);
            }
        });
    }

    @GameTest(template = "ddt_empty", batch = "sandman_population")
    public static void nearbyPlayersShareTheLimit(GameTestHelper helper) {
        var level = helper.getLevel();
        var at = helper.absolutePos(new BlockPos(8, 4, 8));
        var nearby = helper.makeMockPlayer(GameType.SURVIVAL);
        nearby.setPos(at.getCenter());
        var distant = helper.makeMockPlayer(GameType.SURVIVAL);
        distant.setPos(at.getCenter().add(4096, 0, 0));
        int limit = SandmanEntity.NATURAL_CAP;
        for (int i = 0; i < limit; i++) {
            helper.assertTrue(
                    LocalSpawnLimit.hasRoom(level, List.of(nearby), at, SandmanEntity.class, limit, mob -> true),
                    "名额用尽之前应允许继续生成。");
            helper.spawnWithNoFreeWill(Sandman.ENTITY.get(), 2 + i, 4, 8);
        }
        helper.assertFalse(
                LocalSpawnLimit.hasRoom(level, List.of(nearby), at, SandmanEntity.class, limit, mob -> true),
                "同一游戏刻生成的沙人应立即占用名额。");
        helper.assertTrue(
                LocalSpawnLimit.hasRoom(
                        level, List.of(distant), distant.blockPosition(), SandmanEntity.class, limit, mob -> true),
                "远处玩家的沙人名额应保持独立。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "sandman_combat")
    public static void riseAttackAndSink(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(5, 2, 5, 11, 2, 11)) {
            helper.setBlock(pos, Sands.ROAD_SAND.get());
        }
        var mob = helper.spawn(Sandman.ENTITY.get(), 7, 3, 8);
        var target = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 8, 3, 8);
        mob.setTarget(target);
        helper.assertTrue(mob.getNavigation() instanceof GroundPathNavigation, "沙人应使用地面寻路。");
        helper.assertTrue(
                mob.getMaxHealth() == 60 && mob.getAttributeValue(Attributes.ATTACK_DAMAGE) == 10,
                "沙人的生命值和攻击力应为 60 和 10。");
        helper.assertTrue(mob.exposedFraction(0) == 0, "沙人初始应完全位于地下。");
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(mob.exposedFraction(0) == 0.5F, "出土十刻后应露出一半。");
            helper.assertTrue(target.getHealth() == target.getMaxHealth(), "沙人出土期间不得攻击。");
        });
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(mob.exposedFraction(0) == 1, "沙人应在二十刻后完全出土。");
            var tag = new CompoundTag();
            mob.addAdditionalSaveData(tag);
            var restored = Sandman.ENTITY.get().create(helper.getLevel());
            restored.readAdditionalSaveData(tag);
            helper.assertTrue(restored.exposedFraction(0) == 1, "重新加载实体不得重播出生动画。");
        });
        helper.runAfterDelay(28, () -> {
            helper.assertTrue(target.getHealth() == target.getMaxHealth() - 10, "沙人出土后应进行近战攻击。");
            mob.kill();
        });
        helper.runAfterDelay(38, () -> helper.assertTrue(mob.exposedFraction(0) == 0.5F, "沙人死亡十刻后应下沉一半。"));
        helper.runAfterDelay(48, () -> {
            helper.assertTrue(mob.exposedFraction(0) == 0 && mob.isRemoved(), "沙人死亡二十刻后应沉入地面并移除。");
            helper.succeed();
        });
    }
}
