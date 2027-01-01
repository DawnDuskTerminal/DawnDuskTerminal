package com.dawnduskterminal.gametest;

import static com.dawnduskterminal.gametest.ExperimentFixtures.aim;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.experiment.content.Experiment043;
import com.dawnduskterminal.modules.experiment.item.Experiment043Item;
import com.dawnduskterminal.modules.experiment.item.FireJetProcess;
import com.dawnduskterminal.modules.experiment.registry.ExperimentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 试验物品 043 的规格
 *
 * <p>验证物品与粒子注册、耐久消耗以及单次触发后的完整流程。预热持续 80 刻，期间点火三次。
 * 喷火前 60 刻每 5 刻判定一次伤害，共 12 次。第 61 刻仅计数并结束流程。
 * 测试还涵盖射程、点燃、无敌帧、瞄准方向变化、切换物品后的自身伤害及免疫规则。
 *
 * <p>时间线直接数 {@link com.dawnduskterminal.modules.experiment.item.FireJetProcess} 的计数器，不靠 GameTest 等 141 tick
 * 自然刻；目标用猪（无护甲，掉血正好等于面板伤害）
 */
@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class Experiment043Tests {
    private static final String SUBJECT = "dawnduskterminal:experiment_043";
    private static final float PIG_HEALTH = 10.0F;
    private static final double PLAYER_X = 8.5;
    private static final double PLAYER_Z = 2.5;

    @GameTest(template = "ddt_empty")
    public static void itemReplacesThePlaceholder(GameTestHelper helper) {
        helper.assertFalse(
                ExperimentRegistry.placeholders().containsKey(Integer.valueOf(43)),
                "number 43 must not be a placeholder anymore, it has a real item now");
        ItemStack stack = new ItemStack(Experiment043.ITEM.get());
        helper.assertTrue(
                stack.getItem() instanceof Experiment043Item,
                "dawnduskterminal:experiment_043 must be an " + Experiment043Item.class.getSimpleName() + ", got "
                        + stack.getItem());
        helper.assertTrue(
                stack.getMaxStackSize() == 1,
                "dawnduskterminal:experiment_043 is damageable, it must not stack, got " + stack.getMaxStackSize());
        helper.assertTrue(
                stack.getMaxDamage() == 256,
                "dawnduskterminal:experiment_043 must have 256 uses, got " + stack.getMaxDamage());
        helper.assertTrue(
                BuiltInRegistries.PARTICLE_TYPE.containsKey(DawnDuskTerminal.id("particle_jet_flame")),
                "dawnduskterminal:particle_jet_flame must be registered");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void singleClickRunsTheWholeProcess(GameTestHelper helper) {
        Player player = aimPlayer(helper);
        FireJetProcess process = FireJetProcess.detached(helper.getLevel(), player);

        for (int i = 0; i < 80; i++) {
            process.tick();
        }

        helper.assertTrue(
                process.pops() == 3, "the preheat phase must pop three times (tick 20, 40, 60), got " + process.pops());
        helper.assertTrue(
                process.flameTicks() == 0,
                "the flame phase must not start before tick 80, got " + process.flameTicks());
        helper.assertTrue(
                process.damagePulses() == 0,
                "nothing may be hurt before the flame starts, got " + process.damagePulses());

        for (int flame = 1; flame <= 60; flame++) {
            process.tick();
            helper.assertTrue(process.flameTicks() == flame, "unexpected flame timer at flame tick " + flame);
            helper.assertTrue(
                    process.damagePulses() == flame / 5,
                    "unexpected damage pulse count at flame tick " + flame + ": " + process.damagePulses());
        }
        helper.assertFalse(process.finished(), "the process must still be active after flame tick 60");
        process.tick();

        helper.assertTrue(
                process.flameTicks() == 61, "the flame phase must last 61 ticks, got " + process.flameTicks());
        helper.assertTrue(
                process.damagePulses() == 12,
                "flame tick 61 must not add a damage pulse, got " + process.damagePulses());
        helper.assertTrue(process.finished(), "the process must finish after 141 ticks");
        helper.assertTrue(process.age() == 141, "the process must stop at 141, got " + process.age());
        int age = process.age();

        for (int i = 0; i < 10; i++) {
            process.tick();
        }

        helper.assertTrue(process.age() == age, "a finished process must not tick further");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void singleClickCostsDurabilityAndCooldown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = aimPlayer(helper);
        ItemStack stack = new ItemStack(Experiment043.ITEM.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        InteractionResultHolder<ItemStack> result = stack.use(level, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(
                result.getResult().consumesAction(),
                "right clicking dawnduskterminal:experiment_043 must consume the click, got " + result.getResult());
        helper.assertTrue(
                stack.getDamageValue() == 1, "one shot must cost one durability, got " + stack.getDamageValue());
        helper.assertTrue(player.getCooldowns().isOnCooldown(stack.getItem()), "one shot must start the cooldown");
        helper.assertTrue(
                stack.use(level, player, InteractionHand.MAIN_HAND).getResult() == InteractionResult.PASS,
                "a second click inside the cooldown must not fire another jet");
        FireJetProcess.clear();
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void jetBurnsWhatIsInFront(GameTestHelper helper) {
        Player player = aimPlayer(helper);
        Pig pig = helper.spawn(EntityType.PIG, 8, 1, 5);
        FireJetProcess process = FireJetProcess.detached(helper.getLevel(), player);

        for (int i = 0; i < 85; i++) {
            process.tick();
        }

        helper.assertTrue(
                process.targetsHit() >= 1,
                "the pig must be inside the damage volume, targets=" + process.targetsHit() + " pig=" + pig.position()
                        + " box=" + pig.getBoundingBox());
        helper.assertTrue(
                Math.abs(pig.getHealth() - 6.0F) < 1.0E-4F,
                "the first damage pulse must hit for 4.0, pig has "
                        + pig.getHealth()
                        + " (pulses="
                        + process.damagePulses()
                        + " targets="
                        + process.targetsHit()
                        + ")");
        helper.assertTrue(
                pig.getRemainingFireTicks() == 300,
                "the jet must set the target on fire for 300 ticks, got " + pig.getRemainingFireTicks());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void jetMissesWhatIsBehind(GameTestHelper helper) {
        Player player = aimPlayer(helper, 8.5, 8.5);
        Pig pig = helper.spawn(EntityType.PIG, 8, 1, 4);
        int fireBefore = pig.getRemainingFireTicks();
        runToTheEnd(FireJetProcess.detached(helper.getLevel(), player));
        helper.assertTrue(
                pig.getHealth() == 10.0F, "the pig behind the player must keep its health, got " + pig.getHealth());
        helper.assertTrue(
                pig.getRemainingFireTicks() == fireBefore,
                "the pig behind the player must not be set on fire, before " + fireBefore + " after "
                        + pig.getRemainingFireTicks());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void jetStopsAtFourteenBlocks(GameTestHelper helper) {
        Player player = aimPlayer(helper, 1.5, 1.5);
        aim(player, -45.0F, 0.0F);
        Pig near = helper.spawn(EntityType.PIG, 6, 1, 6);
        Pig far = helper.spawn(EntityType.PIG, 14, 1, 14);
        runToTheEnd(FireJetProcess.detached(helper.getLevel(), player));
        helper.assertTrue(
                near.getHealth() < 10.0F, "the pig 6 blocks down the jet must be hit, got " + near.getHealth());
        helper.assertTrue(
                far.getHealth() == 10.0F, "the pig 17 blocks down the jet must stay untouched, got " + far.getHealth());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void jetBreaksInvulnerability(GameTestHelper helper) {
        Player player = aimPlayer(helper);
        Pig pig = helper.spawn(EntityType.PIG, 8, 1, 5);
        FireJetProcess process = FireJetProcess.detached(helper.getLevel(), player);

        for (int i = 0; i < 85; i++) {
            process.tick();
        }

        helper.assertTrue(
                Math.abs(pig.getHealth() - 6.0F) < 1.0E-4F, "the first pulse must land, pig has " + pig.getHealth());

        for (int i = 0; i < 5; i++) {
            process.tick();
        }

        helper.assertTrue(
                Math.abs(pig.getHealth() - 2.0F) < 1.0E-4F,
                "the second pulse must land through the hurt cooldown, pig has " + pig.getHealth());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void jetFollowsThePlayer(GameTestHelper helper) {
        Player player = aimPlayer(helper);
        FireJetProcess process = FireJetProcess.detached(helper.getLevel(), player);

        for (int i = 0; i < 10; i++) {
            process.tick();
        }

        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        player.setPos(origin.getX() + 4.5, origin.getY(), origin.getZ() + 8.5);
        aim(player, 90.0F, 0.0F);
        Pig pig = helper.spawn(EntityType.PIG, 0, 1, 8);

        for (int i = 0; i < 75; i++) {
            process.tick();
        }

        helper.assertTrue(
                Math.abs(pig.getHealth() - 6.0F) < 1.0E-4F,
                "the jet must follow the player to the new spot and aim, pig has " + pig.getHealth() + " targets="
                        + process.targetsHit());
        helper.assertTrue(
                pig.getRemainingFireTicks() == 300,
                "the followed jet must set the target on fire, got " + pig.getRemainingFireTicks());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void jetMissesWhatIsToTheSide(GameTestHelper helper) {
        Player player = aimPlayer(helper);
        Pig pig = helper.spawn(EntityType.PIG, 12, 1, 6);
        runToTheEnd(FireJetProcess.detached(helper.getLevel(), player));
        helper.assertTrue(pig.getHealth() == 10.0F, "the pig to the side must keep its health, got " + pig.getHealth());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void jetSkipsFireImmuneTargets(GameTestHelper helper) {
        Player player = aimPlayer(helper);
        Blaze blaze = helper.spawn(EntityType.BLAZE, 8, 1, 6);
        helper.assertTrue(blaze.fireImmune(), "sanity: a blaze must be fire immune");
        float healthBefore = blaze.getHealth();
        int fireBefore = blaze.getRemainingFireTicks();
        runToTheEnd(FireJetProcess.detached(helper.getLevel(), player));
        helper.assertTrue(
                blaze.getHealth() == healthBefore,
                "the blaze must keep its health, before " + healthBefore + " after " + blaze.getHealth());
        helper.assertTrue(
                blaze.getRemainingFireTicks() == fireBefore,
                "the blaze must not be set on fire, before " + fireBefore + " after " + blaze.getRemainingFireTicks());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty")
    public static void switchingItemsBurnsFromTheFeet(GameTestHelper helper) {
        Player player = aimPlayer(helper);
        helper.getLevel().addFreshEntity(player);
        Pig pig = helper.spawn(EntityType.PIG, 8, 1, 5);
        FireJetProcess process = FireJetProcess.detached(helper.getLevel(), player);

        for (int i = 0; i < 84; i++) {
            process.tick();
        }

        helper.assertTrue(process.aimed(), "sanity: the jet must still be aimed while the item is held");
        helper.assertTrue(player.getHealth() == 20.0F, "sanity: the player must be untouched so far");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        process.tick();
        helper.assertFalse(process.aimed(), "the jet must switch to the feet mode once the item is gone");
        helper.assertTrue(
                Math.abs(player.getHealth() - 16.0F) < 1.0E-4F,
                "the player must be burned by their own jet, health=" + player.getHealth() + " targets="
                        + process.targetsHit());
        helper.assertTrue(
                pig.getHealth() == 10.0F,
                "the pig in front must no longer be hit once the jet points up, got " + pig.getHealth());
        helper.succeed();
    }

    private static void runToTheEnd(FireJetProcess process) {
        for (int i = 0; i < 141; i++) {
            process.tick();
        }
    }

    private static Player aimPlayer(GameTestHelper helper) {
        return aimPlayer(helper, 8.5, 2.5);
    }

    private static Player aimPlayer(GameTestHelper helper, double x, double z) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(origin.getX() + x, origin.getY(), origin.getZ() + z);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Experiment043.ITEM.get()));
        aim(player, 0.0F, 0.0F);
        return player;
    }

    private Experiment043Tests() {}
}
