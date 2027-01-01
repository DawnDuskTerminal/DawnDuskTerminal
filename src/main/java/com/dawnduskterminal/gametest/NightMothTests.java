package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.creature.livingarmor.content.LivingArmor;
import com.dawnduskterminal.modules.equipment.content.Weapons;
import com.dawnduskterminal.modules.equipment.entity.NightMothEntity;
import com.dawnduskterminal.modules.equipment.item.NightMothItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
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

    @GameTest(template = "ddt_empty", batch = "night_moth")
    public static void blockUseLeavesMoonwormPlacementToLaunchedMoths(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(5, 3, 5));
        level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(pos.getCenter().add(0, 1, -2));
        var stack = Weapons.NIGHT_MOTH.toStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(pos.getCenter().add(0, 0.5, 0), Direction.UP, pos, false);
        var result = stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(
                result == InteractionResult.PASS && level.isEmptyBlock(pos.above()) && stack.getDamageValue() == 0,
                "直接点击方块时不得放置月光蠕虫或消耗耐久。");
        stack.use(level, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.isUsingItem(), "直接点击方块后仍应能够蓄力。");
        helper.assertTrue(NightMothItem.chargeStage(stack, null) == 0, "无持有者时应显示普通贴图。");
        for (int tick = 0; tick <= 31; tick++) {
            int expected = tick < 13 ? 1 : tick < 30 ? 2 : 3;
            helper.assertTrue(NightMothItem.chargeStage(stack, player) == expected, "夜蛾的蓄力贴图与刻数不符，当前刻数为 " + tick);
            helper.assertTrue(NightMothItem.isFullyCharged(stack, player) == (tick >= 30), "仅满蓄时才能启用原有的满蓄谓词。");
            helper.assertTrue(NightMothItem.chargeStage(stack.copy(), player) == 0, "其他夜蛾物品不应同时切换贴图。");
            player.tick();
        }
        stack.setDamageValue(stack.getMaxDamage() - 1);
        helper.assertTrue(NightMothItem.chargeStage(stack, player) == 0, "剩余耐久不足两点时应保持普通贴图。");
        stack.setDamageValue(stack.getMaxDamage() - 2);
        helper.assertTrue(NightMothItem.isFullyCharged(stack, player), "剩余两点耐久时仍可发射。");
        player.stopUsingItem();
        helper.assertTrue(NightMothItem.chargeStage(stack, player) == 0, "停止蓄力后应恢复普通贴图。");
        stack.use(level, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(NightMothItem.chargeStage(stack, player) == 1, "再次蓄力时应从第一阶段开始。");
        player.stopUsingItem();
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "night_moth")
    public static void mothsLaunchFromTheActiveHand(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setNoGravity(true);
        for (var arm : HumanoidArm.values()) {
            player.setMainArm(arm);
            for (var hand : InteractionHand.values()) {
                boolean right = (hand == InteractionHand.MAIN_HAND) == (arm == HumanoidArm.RIGHT);
                for (int pitch : new int[] {-90, 0, 45, 90}) {
                    var stack = Weapons.NIGHT_MOTH.toStack();
                    player.setItemInHand(hand, stack);
                    player.moveTo(helper.absoluteVec(new Vec3(7.5, 5, 7.5)), 0, pitch);
                    stack.use(helper.getLevel(), player, hand);
                    int ticks = pitch == 0 ? 30 : 13;
                    for (int i = 0; i < ticks; i++) player.tick();
                    helper.assertTrue(NightMothItem.isFullyCharged(stack, player) == (ticks == 30), "首发与满蓄时机应分别判定。");
                    player.getRandom().setSeed(1);
                    player.releaseUsingItem();
                    var moths = helper.getEntities(Weapons.NIGHT_MOTH_ENTITY.get());
                    helper.assertTrue(moths.size() == (ticks == 30 ? 4 : 1), "松开发射键后的数量应符合蓄力时长。");
                    for (var moth : moths) {
                        var offset = moth.getBoundingBox().getCenter().subtract(player.getEyePosition());
                        double side = right ? -offset.x : offset.x;
                        helper.assertTrue(side > 0.27 && side < 0.49, "整批小飞蛾必须位于持物手前方。");
                        helper.assertTrue(
                                Math.abs(offset.dot(player.getLookAngle()) - 0.55) < 1.0E-4
                                        && Math.abs(offset.dot(player.getUpVector(1)) + 0.12) < 1.0E-4,
                                "发射位置应随俯仰角转动。");
                        moth.discard();
                    }
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "night_moth")
    public static void launchStopsOnNearSideOfWall(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var wall = helper.absolutePos(new BlockPos(7, 5, 7));
        helper.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        player.moveTo(wall.getCenter().add(0, -player.getEyeHeight(), -0.85), 0, 0);
        var moth = new NightMothEntity(Weapons.NIGHT_MOTH_ENTITY.get(), helper.getLevel());
        moth.launch(player);
        helper.assertTrue(
                moth.getBoundingBox().maxZ < wall.getZ() && moth.getZ() > player.getZ(), "发射点应停在手前的障碍物表面，不得卡进墙内或退回眼睛。");
        helper.succeed();
    }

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
        helper.assertFalse(item.isValidRepairItem(stack, new ItemStack(TFItems.TORCHBERRIES.get())), "夜蛾不再使用铁砧与火炬浆果修复");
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
        Player player = playerAtBiteRange(helper, husk.position());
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
        var original = helper.spawnWithNoFreeWill(EntityType.COW, 8, 4, 6);
        original.setNoGravity(true);
        husk.setTarget(original);
        int goals = husk.targetSelector.getAvailableGoals().size();
        Player player = playerAtBiteRange(helper, husk.position());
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
    public static void blockedBiteDoesNotPushDefender(GameTestHelper helper) {
        var target = helper.spawnWithNoFreeWill(EntityType.HUSK, 8, 4, 8);
        target.setNoGravity(true);
        target.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        target.startUsingItem(InteractionHand.OFF_HAND);
        for (int i = 0; i < 6; i++) {
            target.tick();
        }
        target.setYHeadRot(180.0F);
        helper.assertTrue(target.isBlocking(), "防御者应已举盾。");
        Player player = playerAtBiteRange(helper, target.position());
        var moth = launch(helper, player);
        moth.setTarget(target);
        float health = target.getHealth();
        Vec3 motion = new Vec3(0.04, 0.0, -0.02);
        target.setDeltaMovement(motion);
        moth.tick();
        helper.assertTrue(target.invulnerableTime > 0 && target.getHealth() == health, "正面虫咬应已被盾牌格挡。");
        helper.assertTrue(target.getDeltaMovement().equals(motion), "格挡虫咬不得改变防御者的速度。");
        moth.discard();
        target.discard();
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "night_moth")
    public static void biteDoesNotRedirectLivingArmorToShooter(GameTestHelper helper) {
        var armor = helper.spawnWithNoFreeWill(LivingArmor.LIVING_ARMOR.get(), 8, 4, 8);
        armor.setNoGravity(true);
        var original = helper.spawnWithNoFreeWill(EntityType.COW, 8, 4, 12);
        armor.setTarget(original);
        Player player = playerAtBiteRange(helper, armor.position());
        var moth = launch(helper, player);
        moth.setTarget(armor);
        float health = armor.getHealth();
        moth.tick();
        helper.assertTrue(armor.getHealth() < health, "小飞蛾应当咬伤活盔甲。");
        helper.assertTrue(armor.getTarget() == original, "虫咬不得使活盔甲转向发射者。");
        helper.assertTrue(armor.getLastDamageSource().getEntity() == player, "虫咬伤害仍应归属于发射者。");
        moth.discard();
        armor.discard();
        original.discard();
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "night_moth")
    public static void contactWithoutTarget(GameTestHelper helper) {
        var cow = helper.spawnWithNoFreeWill(EntityType.COW, 8, 4, 8);
        var moth = launch(helper, playerAtBiteRange(helper, cow.position()));
        moth.setPos(cow.position().add(0, 0.4, 0));
        moth.tick();
        helper.assertTrue(moth.getTarget() == null && cow.getHealth() < cow.getMaxHealth(), "未索敌的夜蛾应当咬伤接触的牛。");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "night_moth")
    public static void simultaneousBitesHaveIndependentCooldowns(GameTestHelper helper) {
        var target = helper.spawnWithNoFreeWill(EntityType.CREEPER, 8, 4, 8);
        target.setNoGravity(true);
        Vec3 start = target.position();
        Player player = playerAtBiteRange(helper, start);
        var first = launch(helper, player);
        first.push(target);
        helper.assertTrue(target.getDeltaMovement().lengthSqr() == 0, "直接接触小飞蛾不应产生推力。");
        launch(helper, player);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(target.getHealth() == 16, "两只小飞蛾同时攻击应当合计造成四点伤害。");
            var source = target.getLastDamageSource();
            helper.assertTrue(
                    source != null
                            && source.is(DamageTypes.MOB_ATTACK)
                            && source.is(DamageTypeTags.NO_KNOCKBACK)
                            && source.getDirectEntity() instanceof NightMothEntity
                            && source.getEntity() == player,
                    "近战伤害应当保留小飞蛾及其使用者。");
            helper.assertFalse(target.hurt(player.damageSources().playerAttack(player), 2), "其他近战伤害仍应受无敌时间限制。");
        });
        helper.runAfterDelay(14, () -> {
            helper.assertTrue(target.getHealth() == 12, "接触期间每只小飞蛾应当独立重复攻击。");
            helper.assertTrue(target.position().distanceToSqr(start) < 1.0E-8, "持续接触和虫咬不得使目标偏离原位。");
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

    @GameTest(template = "ddt_empty", batch = "night_moth_obstruction")
    public static void enemyBehindWallPreventsPlacementBeforeLock(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(8, 6, 5));
        var wall = origin.south(4);
        for (var pos : BlockPos.betweenClosed(wall.offset(-2, -2, 0), wall.offset(2, 3, 0))) {
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        var moth = launchFromCenter(helper, origin, Direction.SOUTH);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(moth.getTarget() == null && !moth.horizontalCollision, "小飞蛾此时应仍在无目标飞行。");
            var enemy = helper.spawnWithNoFreeWill(EntityType.CREEPER, 8, 6, 12);
            enemy.setNoGravity(true);
            helper.startSequence()
                    .thenExecuteAfter(6, () -> {
                        helper.assertTrue(moth.horizontalCollision && moth.isAlive(), "撞墙时附近已有敌怪，小飞蛾应继续存活。");
                        helper.assertTrue(moth.getTarget() == null && !moth.hasLineOfSight(enemy), "小飞蛾不得隔墙锁定敌怪。");
                        helper.assertTrue(level.isEmptyBlock(wall.north()), "尚未锁定墙后敌怪时也不得放置月光蠕虫。");
                        for (var pos : BlockPos.betweenClosed(wall.offset(-2, -2, 0), wall.offset(2, 3, 0))) {
                            level.removeBlock(pos, false);
                        }
                    })
                    .thenWaitUntil(
                            () -> helper.assertTrue(enemy.getHealth() < enemy.getMaxHealth(), "障碍清除后，小飞蛾应恢复追击并实际咬伤敌怪。"))
                    .thenSucceed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "night_moth_lost_target")
    public static void losingPreyBeforeImpactDoesNotPlaceMoonworm(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(8, 6, 6));
        level.setBlockAndUpdate(origin.south(3), Blocks.STONE.defaultBlockState());
        var enemy = helper.spawnWithNoFreeWill(EntityType.CREEPER, 4, 6, 6);
        enemy.setNoGravity(true);
        var moth = launchFromCenter(helper, origin, Direction.SOUTH);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(moth.getTarget() == enemy && !moth.horizontalCollision, "小飞蛾应先锁定侧方敌怪。");
            enemy.discard();
        });
        helper.runAfterDelay(7, () -> {
            helper.assertTrue(
                    moth.getTarget() == null && moth.horizontalCollision && moth.isAlive(), "战斗中丢失目标的小飞蛾撞墙后应继续存活。");
            helper.assertTrue(level.isEmptyBlock(origin.south(2)), "小飞蛾不应在目标消失后立即转化为月光蠕虫。");
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "night_moth")
    public static void deathSkipsVanillaSmoke(GameTestHelper helper) {
        var moth = helper.spawn(Weapons.NIGHT_MOTH_ENTITY.get(), 8, 6, 8);
        moth.hurt(helper.getLevel().damageSources().genericKill(), 1000);
        helper.assertTrue(moth.isDeadOrDying(), "致命伤害应使小飞蛾正常死亡。");
        // 原版 POOF 处理器为每颗烟雾粒子抽取随机位置和速度。忽略事件时随机序列应保持不变。
        moth.getRandom().setSeed(18L);
        long expected = moth.getRandom().nextLong();
        moth.getRandom().setSeed(18L);
        moth.handleEntityEvent(net.minecraft.world.entity.EntityEvent.POOF);
        helper.assertTrue(moth.getRandom().nextLong() == expected, "小飞蛾不应执行原版死亡烟雾处理器。");
        helper.succeedWhen(() -> helper.assertTrue(moth.isRemoved(), "死亡的小飞蛾应按原版时限移除。"));
    }

    private static Player playerAtBiteRange(GameTestHelper helper, Vec3 target) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(target.add(0.38, 0, -0.85), 0, 0);
        return player;
    }

    private static NightMothEntity launchFromCenter(GameTestHelper helper, BlockPos origin, Direction direction) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(
                origin.getCenter().subtract(0, player.getEyeHeight(), 0),
                direction.toYRot(),
                -90 * direction.getStepY());
        player.getRandom().setSeed(45L);
        var moth = launch(helper, player);
        // 碰撞用例固定起点，手部发射偏移由发射用例单独检查。
        moth.setPos(origin.getCenter().subtract(0, moth.getBbHeight() / 2, 0));
        return moth;
    }

    private static NightMothEntity launch(GameTestHelper helper, Player player) {
        var moth = new NightMothEntity(Weapons.NIGHT_MOTH_ENTITY.get(), helper.getLevel());
        moth.launch(player);
        helper.getLevel().addFreshEntity(moth);
        return moth;
    }
}
