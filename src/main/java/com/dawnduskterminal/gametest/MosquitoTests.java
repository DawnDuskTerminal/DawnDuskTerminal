package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.creature.mosquito.MosquitoEntity;
import com.dawnduskterminal.modules.creature.mosquito.content.Mosquito;
import com.dawnduskterminal.modules.fluid.content.UnstableLiquid;
import com.dawnduskterminal.modules.terrain.content.RosyGround;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class MosquitoTests {
    private MosquitoTests() {}

    @GameTest(template = "ddt_empty", batch = "mosquito_surface", skyAccess = true)
    public static void spawnsAtTheSwampSurface(GameTestHelper helper) {
        var pool = new BlockPos(6, 4, 6);
        var mud = pool.east();
        var grass = pool.west();
        var cave = new BlockPos(11, 4, 10);
        for (var pos : BlockPos.betweenClosed(pool.offset(-1, -2, -1), pool.offset(1, -1, 1))) {
            helper.setBlock(pos, RosyGround.ROSY_GRASS.get());
        }
        helper.setBlock(pool.below(), UnstableLiquid.BLOCK.get());
        helper.setBlock(mud.below(), Blocks.MUD);
        helper.setBlock(grass, Blocks.SHORT_GRASS);
        helper.setBlock(
                grass.above(3), Blocks.MANGROVE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        for (var pos : BlockPos.betweenClosed(cave.offset(-1, -1, -1), cave.offset(1, 4, 1))) {
            helper.setBlock(pos, Blocks.STONE);
        }
        helper.setBlock(cave.below(), Blocks.MUD);
        helper.setBlock(cave, Blocks.AIR);
        helper.setBlock(cave.above(), Blocks.AIR);
        var level = helper.getLevel();
        var mob = Mosquito.ENTITY.get().create(level);
        var spider = EntityType.SPIDER.create(level);
        helper.assertTrue(mob.getMaxSpawnClusterSize() == spider.getMaxSpawnClusterSize(), "蚊子应沿用原版蜘蛛的集群上限。");
        helper.succeedWhen(() -> {
            helper.assertTrue(
                    level.getBrightness(LightLayer.BLOCK, helper.absolutePos(mud)) >= 12, "受测泥岸应受到传送门流体的实际照明。");
            helper.assertTrue(canSpawnAt(helper, mob, pool), "蚊子应能在发光的传送门流体表面生成。");
            helper.assertTrue(canSpawnAt(helper, mob, mud), "蚊子应能在明亮的泥岸生成。");
            helper.assertTrue(canSpawnAt(helper, mob, grass), "蚊子应能在树叶下有草的岸边生成。");
            helper.assertFalse(canSpawnAt(helper, mob, grass.above(4)), "蚊子不应在树冠上生成。");
            helper.assertFalse(canSpawnAt(helper, mob, pool.below()), "蚊子不应在液体内部生成。");
            helper.assertFalse(canSpawnAt(helper, mob, cave), "有泥土地面的洞室也应拒绝蚊子自然生成。");
        });
    }

    private static boolean canSpawnAt(GameTestHelper helper, MosquitoEntity mosquito, BlockPos relative) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(relative);
        var type = mosquito.getType();
        mosquito.setPos(Vec3.atBottomCenterOf(pos));
        return SpawnPlacements.isSpawnPositionOk(type, level, pos)
                && SpawnPlacements.checkSpawnRules(type, level, MobSpawnType.NATURAL, pos, level.random)
                && EventHooks.checkSpawnPosition(mosquito, level, MobSpawnType.NATURAL);
    }

    @GameTest(template = "ddt_empty", batch = "mosquito_flight")
    public static void outfliesABee(GameTestHelper helper) {
        var mosquito = helper.spawnWithNoFreeWill(Mosquito.ENTITY.get(), 2, 4, 5);
        var bee = helper.spawnWithNoFreeWill(EntityType.BEE, 2, 4, 10);
        helper.assertTrue(
                mosquito.getBbWidth() == 0.15F && mosquito.getBbHeight() == 0.11F, "单只蚊子的碰撞箱应宽 0.15 格、高 0.11 格。");
        var mosquitoStart = mosquito.position();
        var beeStart = bee.position();
        flyTo(helper, mosquito, new BlockPos(13, 4, 5));
        flyTo(helper, bee, new BlockPos(13, 4, 10));
        helper.succeedWhen(() -> {
            double mosquitoDistance =
                    mosquito.position().subtract(mosquitoStart).horizontalDistance();
            double beeDistance = bee.position().subtract(beeStart).horizontalDistance();
            helper.assertTrue(mosquitoDistance >= 6 && beeDistance >= 1, "两只昆虫均应开始平飞。");
            helper.assertTrue(mosquitoDistance > beeDistance + 0.5, "在等长的平飞航线上，蚊子应领先蜜蜂。");
        });
    }

    private static void flyTo(GameTestHelper helper, Mob mob, BlockPos relativeEnd) {
        Vec3 end = Vec3.atBottomCenterOf(helper.absolutePos(relativeEnd));
        helper.assertTrue(mob.getNavigation().moveTo(end.x, end.y, end.z, 1.0), "平飞航线应当可达。");
    }

    @GameTest(template = "ddt_empty", batch = "mosquito_patrol", timeoutTicks = 240)
    public static void descendsToCruiseAboveTheSurface(GameTestHelper helper) {
        for (var pos : BlockPos.betweenClosed(0, 2, 0, 15, 2, 15)) {
            helper.setBlock(pos, Blocks.STONE);
        }
        var mosquito = helper.spawn(Mosquito.ENTITY.get(), 8, 10, 8);
        int surfaceY = helper.absolutePos(new BlockPos(8, 3, 8)).getY();
        helper.succeedWhen(() -> {
            double height = mosquito.getY() - surfaceY;
            helper.assertTrue(!mosquito.onGround() && height > 0.2 && height <= 2.5, "蚊子应回到地面上方低空巡飞。");
        });
    }

    @GameTest(template = "ddt_empty", batch = "mosquito_bite", timeoutTicks = 160)
    public static void fliesAcrossWaterToBite(GameTestHelper helper) {
        for (var pos : BlockPos.betweenClosed(2, 2, 3, 13, 2, 12)) {
            helper.setBlock(pos, pos.getX() > 3 && pos.getX() < 11 ? Blocks.WATER : Blocks.STONE);
        }
        var mosquito = helper.spawn(Mosquito.ENTITY.get(), 2, 4, 8);
        var target = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 12, 3, 8);
        mosquito.setTarget(target);
        helper.assertTrue(mosquito.getType().is(EntityTypeTags.ARTHROPOD), "蚊子应当归入节肢动物。");
        helper.succeedWhen(() -> {
            helper.assertTrue(target.getHealth() < target.getMaxHealth(), "蚊子应能飞越水面并叮咬对岸的目标。");
            helper.assertTrue(target.hasEffect(MobEffects.HUNGER), "叮咬命中应造成饥饿效果。");
        });
    }
}
