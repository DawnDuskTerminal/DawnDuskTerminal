package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.modules.equipment.entity.NightMothEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFBlocks;
import twilightforest.init.TFItems;
import twilightforest.item.MoonwormQueenItem;

import java.util.EnumMap;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class NightMothTests {
    private NightMothTests() {}

    @GameTest(template = "ddt_empty", batch = "night_moth_flight", skyAccess = true, timeoutTicks = 120)
    public static void minimumChargeReleasesOneMothForFiveSeconds(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        // 露天向上发射。固定散布方向，使五秒内的水平偏移小于两格，始终处于测试场地的区块内。
        player.moveTo(helper.absoluteVec(new Vec3(8, 4, 8)), 0, -90);
        player.getRandom().setSeed(1L);
        var item = Weapons.NIGHT_MOTH.get();
        var stack = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        int timeLeft = item.getUseDuration(stack, player) - MoonwormQueenItem.FIRING_TIME;
        item.releaseUsing(stack, helper.getLevel(), player, timeLeft);
        helper.assertEntityNotPresent(Weapons.NIGHT_MOTH_ENTITY.get());
        helper.assertTrue(stack.getDamageValue() == 0, "蓄力不足时不应消耗耐久度。");
        item.releaseUsing(stack, helper.getLevel(), player, timeLeft - 1);
        var moths = helper.getEntities(Weapons.NIGHT_MOTH_ENTITY.get());
        helper.assertTrue(moths.size() == 1, "达到最低蓄力时应当释放一只小飞蛾。");
        var moth = moths.getFirst();
        Vec3 origin = moth.position();
        helper.assertTrue(moth.getOwner() == player && moth.getDeltaMovement().y > 0.54, "小飞蛾应当沿使用者的视线向上发射。");
        helper.assertTrue(moth.getHealth() == 2 && moth.getMaxHealth() == 2, "小飞蛾应当具有两点生命值。");
        helper.assertTrue(stack.getDamageValue() == 2, "每次释放小飞蛾应当消耗两点耐久度。");
        helper.assertTrue(item.isValidRepairItem(stack, new ItemStack(TFItems.TORCHBERRIES.get())), "夜蛾应当可用火炬浆果修复。");
        helper.succeedWhen(() -> {
            helper.assertTrue(moth.isRemoved(), "小飞蛾应当在寿命结束时消失，当前已飞行 " + moth.tickCount + " 刻。");
            helper.assertTrue(moth.tickCount == 100, "小飞蛾的寿命应当为一百刻。");
            helper.assertTrue(moth.getY() - origin.y > 54, "上方没有障碍时，小飞蛾应当持续飞行至寿命结束。");
        });
    }

    @GameTest(template = "ddt_empty", batch = "night_moth")
    public static void longerChargeRaisesChanceOfExtraMoths(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(helper.absoluteVec(new Vec3(8, 4, 4)), 0, 0);
        // 同一组随机数随蓄力时间依次通过三次判定。满蓄后更换种子，数量仍可变化。
        checkVolley(helper, player, 13, 1L, 1);
        checkVolley(helper, player, 20, 1L, 2);
        checkVolley(helper, player, 25, 1L, 3);
        checkVolley(helper, player, 30, 1L, 4);
        checkVolley(helper, player, 30, 0L, 3);
        checkVolley(helper, player, 100, 0L, 3);
        helper.succeed();
    }

    private static void checkVolley(GameTestHelper helper, Player player, int charge, long seed, int expected) {
        var item = Weapons.NIGHT_MOTH.get();
        var stack = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.getRandom().setSeed(seed);
        item.releaseUsing(stack, helper.getLevel(), player, item.getUseDuration(stack, player) - charge);
        var moths = helper.getEntities(Weapons.NIGHT_MOTH_ENTITY.get());
        helper.assertTrue(moths.size() == expected, "蓄力 " + charge + " 刻时，该组随机数应当释放 " + expected + " 只小飞蛾。");
        helper.assertTrue(stack.getDamageValue() == 2, "整批小飞蛾只应消耗两点耐久度。");
        helper.assertTrue(
                moths.stream().map(NightMothEntity::position).distinct().count() == expected, "空旷处的同批小飞蛾应当从不同位置出发。");
        helper.assertTrue(
                moths.stream().map(NightMothEntity::getDeltaMovement).distinct().count() == expected,
                "同批小飞蛾应当各自随机选取发射方向。");
        for (var moth : moths) {
            helper.assertTrue(moth.getOwner() == player && moth.getDeltaMovement().z > 0, "同批小飞蛾应当保留发射者和飞行方向。");
            moth.discard();
        }
    }

    @GameTest(template = "ddt_empty", batch = "night_moth")
    public static void launchSpreadFollowsAim(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        var moth = new NightMothEntity(Weapons.NIGHT_MOTH_ENTITY.get(), helper.getLevel());
        for (float pitch : new float[] {-90, -30, 0, 90}) {
            player.moveTo(helper.absoluteVec(new Vec3(8, 4, 4)), 37, pitch);
            player.getRandom().setSeed(87L);
            Vec3 aim = player.getLookAngle().normalize();
            double minDot = 1;
            for (int i = 0; i < 48; i++) {
                moth.launch(player);
                Vec3 velocity = moth.getDeltaMovement();
                helper.assertTrue(Math.abs(velocity.length() - 0.55) < 1.0E-6, "随机散布不应改变发射速度。");
                minDot = Math.min(minDot, velocity.normalize().dot(aim));
            }
            helper.assertTrue(
                    minDot >= Math.cos(Math.toRadians(10.01)) && minDot < Math.cos(Math.toRadians(9)),
                    "不同俯仰角下的最大散布角均应接近十度。");
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "night_moth")
    public static void fliesTowardHostileAndBitesAtContact(GameTestHelper helper) {
        var target = helper.spawnWithNoFreeWill(EntityType.CREEPER, 10, 4, 8);
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, 5, 4, 8);
        target.setNoGravity(true);
        cow.setNoGravity(true);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(target.position().add(-6, 0, 0), 0, 0);
        player.getRandom().setSeed(73L);
        var moth = launch(helper, player);
        Vec3 origin = moth.position();
        Vec3 initial = moth.getDeltaMovement();
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(moth.getTarget() == target, "小飞蛾应当绕过近处的被动生物，追逐敌对生物。");
            helper.assertTrue(target.getHealth() == 20, "小飞蛾接近目标前不应造成伤害。");
            helper.assertTrue(
                    moth.position().distanceTo(origin.add(initial.scale(moth.tickCount))) < 0.01,
                    "即使已锁定侧方目标，小飞蛾在发射初期仍应沿初速度飞行。");
        });
        helper.runAfterDelay(7, () -> {
            Vec3 motion = moth.getDeltaMovement();
            helper.assertTrue(motion.x > 0.1 && motion.z > 0.05, "小飞蛾转向侧方目标时应保留向前的惯性。");
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(target.getHealth() == 18, "小飞蛾应当对目标造成两点伤害。");
            helper.assertTrue(moth.getBoundingBox().inflate(0.2).intersects(target.getBoundingBox()), "小飞蛾应当贴近目标后再攻击。");
            helper.assertTrue(cow.getHealth() == cow.getMaxHealth(), "小飞蛾不应伤害被动生物。");
        });
    }

    @GameTest(template = "ddt_empty", batch = "night_moth")
    public static void climbsToAttackGhast(GameTestHelper helper) {
        var ghast = helper.spawnWithNoFreeWill(EntityType.GHAST, 8, 9, 8);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(ghast.position().add(0, -7, 0), 0, 0);
        var moth = launch(helper, player);
        helper.succeedWhen(() -> {
            helper.assertTrue(ghast.getHealth() == ghast.getMaxHealth() - 2, "小飞蛾应当能够攻击空中的恶魂。");
            helper.assertTrue(moth.getBoundingBox().inflate(0.2).intersects(ghast.getBoundingBox()), "小飞蛾应当飞抵恶魂身边。");
        });
    }

    @GameTest(template = "ddt_empty", batch = "night_moth_flight")
    public static void maintainsFlightWithoutPrey(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(helper.absoluteVec(new Vec3(8, 3, 2)), 0, -30);
        var moth = launch(helper, player);
        Vec3 origin = moth.position();
        Vec3 velocity = moth.getDeltaMovement();
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(moth.getTarget() == null && moth.tickCount >= 10, "小飞蛾应当已经无目标飞行至少十刻。");
            Vec3 expected = origin.add(velocity.scale(moth.tickCount));
            helper.assertTrue(moth.position().distanceTo(expected) < 0.01, "无目标时应沿发射方向匀速飞行。");
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "night_moth")
    public static void resumesLastHeadingAfterBiting(GameTestHelper helper) {
        var target = helper.spawnWithNoFreeWill(EntityType.CREEPER, 8, 4, 8);
        target.setNoGravity(true);
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(target.position().add(-4, 0, 0), 0, 0);
        player.getRandom().setSeed(35L);
        var moth = launch(helper, player);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        target.getHealth() == 18 && moth.getDeltaMovement().lengthSqr() == 0, "小飞蛾应当已经停下并咬中目标。"))
                .thenExecute(target::discard)
                .thenExecuteAfter(
                        8,
                        () -> helper.assertTrue(
                                moth.getTarget() == null
                                        && moth.getX() > target.getX() + 1
                                        && moth.getZ() < target.getZ(),
                                "失去目标后应沿转弯后的追击方向继续飞行。"))
                .thenSucceed();
    }

    @GameTest(template = "ddt_empty", batch = "night_moth")
    public static void idleHuskCanStrikeBack(GameTestHelper helper) {
        var husk = helper.spawn(EntityType.HUSK, 8, 4, 8);
        husk.setNoGravity(true);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(husk.position().add(-0.4, 0, 0));
        var moth = launch(helper, player);
        helper.succeedWhen(() -> {
            var source = moth.getLastDamageSource();
            helper.assertTrue(source != null && source.getEntity() == husk, "闲置的尸壳应当能够主动攻击小飞蛾。");
            helper.assertTrue(!moth.isAlive(), "尸壳的一次近战攻击应当足以杀死小飞蛾。");
        });
    }

    @GameTest(template = "ddt_empty", batch = "night_moth")
    public static void mothsShareDefenseAndYieldToOtherTargets(GameTestHelper helper) {
        var husk = helper.spawnWithNoFreeWill(EntityType.HUSK, 8, 4, 8);
        husk.setNoGravity(true);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        var original = helper.spawnWithNoFreeWill(EntityType.COW, 8, 4, 6);
        original.setNoGravity(true);
        husk.setTarget(original);
        int goals = husk.targetSelector.getAvailableGoals().size();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(husk.position().add(-0.4, 0, 0));
        var first = launch(helper, player);
        var second = launch(helper, player);
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(husk.getHealth() < husk.getMaxHealth() && husk.getTarget() == original, "虫咬不应使敌怪放弃已有目标。");
            helper.assertTrue(husk.targetSelector.getAvailableGoals().size() == goals + 1, "多只小飞蛾应当共用一项防御任务。");
            husk.setTarget(null);
        });
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(husk.getTarget() == first || husk.getTarget() == second, "失去原有目标后，敌怪应当能够转向小飞蛾。");
            husk.setTarget(original);
            first.discard();
            second.discard();
        });
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(husk.getTarget() == original, "移除小飞蛾时不得清除敌怪的新目标。");
            helper.assertTrue(husk.targetSelector.getAvailableGoals().size() == goals, "小飞蛾消失后应当撤销临时防御任务。");
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "night_moth")
    public static void simultaneousBitesHaveIndependentCooldowns(GameTestHelper helper) {
        var target = helper.spawnWithNoFreeWill(EntityType.CREEPER, 8, 4, 8);
        target.setNoGravity(true);
        target.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(target.position());
        launch(helper, player);
        launch(helper, player);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(target.getHealth() == 16, "两只小飞蛾同时攻击应当合计造成四点伤害。");
            var source = target.getLastDamageSource();
            helper.assertTrue(
                    source != null
                            && source.is(DamageTypes.MOB_ATTACK)
                            && source.getDirectEntity() instanceof NightMothEntity
                            && source.getEntity() == player,
                    "近战伤害应当保留小飞蛾及其使用者。");
            helper.assertFalse(target.hurt(player.damageSources().playerAttack(player), 2), "其他近战伤害仍应受无敌时间限制。");
        });
        helper.runAfterDelay(14, () -> {
            helper.assertTrue(target.getHealth() == 12, "接触期间每只小飞蛾应当独立重复攻击。");
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "night_moth_placement")
    public static void moonwormsAttachToEveryHitFace(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(8, 6, 8));
        var moths = new EnumMap<Direction, NightMothEntity>(Direction.class);
        for (Direction direction : Direction.values()) {
            level.setBlockAndUpdate(origin.relative(direction, 2), Blocks.STONE.defaultBlockState());
            if (direction == Direction.DOWN) {
                level.setBlockAndUpdate(origin.below(), Blocks.WATER.defaultBlockState());
            }
            moths.put(direction, launchFromCenter(helper, origin, direction));
        }
        helper.runAfterDelay(5, () -> {
            moths.forEach((direction, moth) -> {
                var worm = level.getBlockState(origin.relative(direction));
                helper.assertTrue(
                        worm.is(TFBlocks.MOONWORM.get()) && moth.isRemoved(), "小飞蛾应在撞击后放置月光蠕虫并消失，飞行方向为 " + direction);
                helper.assertTrue(
                        worm.getValue(BlockStateProperties.FACING) == direction.getOpposite(), "月光蠕虫应当朝向命中面的外侧。");
                helper.assertTrue(
                        worm.getValue(BlockStateProperties.WATERLOGGED) == (direction == Direction.DOWN),
                        "月光蠕虫应保留落点的水源。");
            });
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "night_moth_placement")
    public static void occupiedOrUnsupportedFacesKeepMothAlive(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(8, 6, 8));
        level.setBlockAndUpdate(origin.south(2), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(
                origin.south(),
                Blocks.WALL_TORCH
                        .defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        level.setBlockAndUpdate(origin.below(2), Blocks.STONE_SLAB.defaultBlockState());
        var blocked = launchFromCenter(helper, origin, Direction.SOUTH);
        var unsupported = launchFromCenter(helper, origin, Direction.DOWN);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(
                    blocked.horizontalCollision
                            && blocked.isAlive()
                            && level.getBlockState(origin.south()).is(Blocks.WALL_TORCH),
                    "放置空间被占用时，小飞蛾应当保留原方块并继续存活。");
            helper.assertTrue(
                    unsupported.verticalCollision && unsupported.isAlive() && level.isEmptyBlock(origin.below()),
                    "下半砖的上方无法支撑月光蠕虫，撞上半砖的小飞蛾应当继续存活。");
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "night_moth_combat")
    public static void mothPursuingEnemyDoesNotPlaceMoonworm(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(8, 6, 8));
        level.setBlockAndUpdate(origin.south(2), Blocks.STONE.defaultBlockState());
        var enemy = helper.spawnWithNoFreeWill(EntityType.CREEPER, 3, 6, 8);
        enemy.setNoGravity(true);
        var moth = launchFromCenter(helper, origin, Direction.SOUTH);
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(
                    moth.horizontalCollision && moth.isAlive() && moth.getTarget() == enemy, "锁定敌人后即使撞上墙面也应继续追击。");
            helper.assertTrue(level.isEmptyBlock(origin.south()), "追击期间不应放置月光蠕虫。");
            helper.succeed();
        });
    }

    private static NightMothEntity launchFromCenter(GameTestHelper helper, BlockPos origin, Direction direction) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(
                origin.getCenter().subtract(0, player.getEyeHeight(), 0),
                direction.toYRot(),
                -90 * direction.getStepY());
        player.getRandom().setSeed(45L);
        return launch(helper, player);
    }

    private static NightMothEntity launch(GameTestHelper helper, Player player) {
        var moth = new NightMothEntity(Weapons.NIGHT_MOTH_ENTITY.get(), helper.getLevel());
        moth.launch(player);
        helper.getLevel().addFreshEntity(moth);
        return moth;
    }
}
