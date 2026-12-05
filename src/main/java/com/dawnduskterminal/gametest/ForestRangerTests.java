package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.creature.content.ForestRanger;
import com.dawnduskterminal.modules.creature.entity.CylinderTargetGoal;
import com.dawnduskterminal.modules.creature.entity.ForestRangerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.entity.projectile.SeekerArrow;
import twilightforest.init.TFEntities;
import twilightforest.init.TFItems;

import java.util.EnumSet;
import java.util.Set;

@GameTestHolder("dawnduskterminal")
@PrefixGameTestTemplate(false)
public final class ForestRangerTests {
    /** 梯子所在的列 */
    private static final int LADDER_X = 7;
    /** 梯子背后的墙 */
    private static final int WALL_X = 8;

    private static final int LANE_Z = 5;
    /** 游侠的落脚格，脚下垫着石板 */
    private static final BlockPos LADDER_FOOT = new BlockPos(6, 1, LANE_Z);
    /** 梯顶上方那一格：寻路的目标 */
    private static final BlockPos LADDER_TOP = new BlockPos(LADDER_X, 8, LANE_Z);
    /** 墙顶上方那一格：没有梯子时不该到得了 */
    private static final BlockPos TOP_OF_WALL = new BlockPos(WALL_X, 9, LANE_Z);

    /**
     * 抽查外观时的样本数
     *
     * <p>外观是随机的，用例只能要求「两种都出现过」：24 只全部落在同一种的概率约 1.2×10⁻⁷
     */
    private static final int APPEARANCE_SAMPLES = 24;

    private ForestRangerTests() {}

    @GameTest(template = "ddt_empty")
    public static void forestRangerSpawnsWithAnEnchantedSeekerBow(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        helper.assertTrue(ranger.getMaxHealth() == 30.0F && ranger.getHealth() == 30.0F, "Expected 30 health");
        helper.assertTrue(
                ranger.getAttributeValue(Attributes.FOLLOW_RANGE) == 100.0, "Expected 100-block follow range");
        var bow = ranger.getMainHandItem();
        helper.assertTrue(bow.is(TFItems.SEEKER_BOW.get()) && bow.isEnchanted(), "Expected an enchanted Seeker Bow");

        ForestRangerEntity loaded = ForestRanger.FOREST_RANGER.get().create(helper.getLevel());
        loaded.load(ranger.saveWithoutId(new CompoundTag()));
        helper.assertTrue(
                net.minecraft.world.item.ItemStack.matches(loaded.getMainHandItem(), bow),
                "Expected the same enchanted bow after loading");
        helper.succeed();
    }

    /**
     * 外观在出生时定格
     *
     * <p>外观本身是随机的，因此这里不指定某一只是哪一种，而是连刷一批，要求两种外观都出现。
     */
    @GameTest(template = "ddt_empty", timeoutTicks = 80)
    public static void forestRangerSpawnsWithBothAppearances(GameTestHelper helper) {
        Set<ForestRangerEntity.Appearance> seen = EnumSet.noneOf(ForestRangerEntity.Appearance.class);
        for (int index = 0; index < APPEARANCE_SAMPLES; index++) {
            BlockPos pos = new BlockPos(2 + index % 5, 1, 2 + index / 5);
            seen.add(spawnRangerAt(helper, pos).getAppearance());
        }
        helper.assertTrue(
                seen.size() == ForestRangerEntity.Appearance.values().length,
                "both appearances must be rolled at spawn, got " + seen);
        helper.succeed();
    }

    /**
     * 外观随存档保存
     *
     * <p>外观只是看起来不同，但它跟着实体一起进出存档：读档后重掷一次，同一只游侠就会换个样子。
     * 加外观之前存下的实体没有这一项，按基础外观处理。
     */
    @GameTest(template = "ddt_empty")
    public static void forestRangerAppearanceSurvivesSave(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        ranger.setAppearance(ForestRangerEntity.Appearance.FOREST_RANGER_2);
        CompoundTag tag = ranger.saveWithoutId(new CompoundTag());
        ForestRangerEntity loaded = ForestRanger.FOREST_RANGER.get().create(helper.getLevel());
        loaded.load(tag);
        helper.assertTrue(
                loaded.getAppearance() == ForestRangerEntity.Appearance.FOREST_RANGER_2,
                "the appearance must survive a save, got " + loaded.getAppearance());

        tag.remove("Appearance");
        ForestRangerEntity legacy = ForestRanger.FOREST_RANGER.get().create(helper.getLevel());
        legacy.load(tag);
        helper.assertTrue(
                legacy.getAppearance() == ForestRangerEntity.Appearance.FOREST_RANGER,
                "a save without the appearance tag must fall back to the base appearance, got "
                        + legacy.getAppearance());
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 170)
    public static void forestRangerShootsAt100Blocks(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        ranger.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        Pig target = helper.spawn(EntityType.PIG, new BlockPos(4, 4, 4));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60.0);
        target.setHealth(60.0F);
        target.setNoAi(true);
        target.setNoGravity(true);
        ranger.setNoGravity(true);
        ranger.setPos(ranger.getX(), 150.0, ranger.getZ());
        target.setPos(ranger.getX(), ranger.getY() + 101.0, ranger.getZ());
        ranger.setTarget(target);

        BlockPos obstruction = BlockPos.containing(ranger.getX(), ranger.getY() + 4.0, ranger.getZ());
        helper.runAtTickTime(25, () -> {
            helper.assertTrue(!ranger.isUsingItem(), "The ranger must not draw at 101 blocks");
            helper.getLevel().setBlockAndUpdate(obstruction, Blocks.STONE.defaultBlockState());
            target.setPos(ranger.getX(), ranger.getY() + 99.0, ranger.getZ());
            ranger.setTarget(target);
        });
        helper.runAtTickTime(50, () -> {
            helper.getLevel().setBlockAndUpdate(obstruction, Blocks.AIR.defaultBlockState());
            helper.assertTrue(!ranger.isUsingItem(), "The ranger must not draw at 99 blocks through a solid block");
            target.setPos(ranger.getX(), ranger.getY() + 100.0, ranger.getZ());
            ranger.setTarget(target);
        });
        helper.succeedWhen(() -> helper.assertTrue(
                target.hasEffect(MobEffects.POISON),
                "The ranger must hit the target at 100 blocks with a poison arrow"));
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 85)
    public static void forestRangerArrowTurnsAndPoisons(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        ranger.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        Pig target = helper.spawn(EntityType.PIG, new BlockPos(14, 4, 4));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60.0);
        target.setHealth(60.0F);
        target.setNoAi(true);
        target.setNoGravity(true);
        ranger.setTarget(target);
        var power = helper.getLevel()
                .registryAccess()
                .registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(Enchantments.POWER);
        ranger.getMainHandItem().enchant(power, 4);
        var sequence = helper.startSequence();
        sequence.thenWaitUntil(() -> helper.assertTrue(
                        ranger.getTicksUsingItem() == BowItem.MAX_DRAW_DURATION - 1, "Expected a nearly drawn bow"))
                .thenExecute(() -> {
                    ranger.setYRot(ranger.getYRot() + 180.0F);
                    ranger.setYBodyRot(ranger.getYRot());
                })
                .thenExecuteAfter(
                        2,
                        () -> helper.assertTrue(
                                ranger.isUsingItem() && findArrow(helper, ranger) == null,
                                "The ranger must hold the drawn bow while turning back toward the target"))
                .thenWaitUntil(() -> helper.assertTrue(findArrow(helper, ranger) != null, "Expected a Seeker Arrow"))
                .thenExecute(() -> target.setPos(target.getX(), target.getY(), target.getZ() + 2.0))
                .thenWaitUntil(() -> {
                    var arrow = findArrow(helper, ranger);
                    helper.assertTrue(
                            arrow != null && arrow.getDeltaMovement().z > 0.05, "Arrow must turn toward its target");
                    helper.assertTrue(
                            arrow.getWeaponItem() != null
                                    && arrow.getWeaponItem().isEnchanted(),
                            "Arrow must retain bow enchantments");
                })
                .thenWaitUntil(() -> {
                    var poison = target.getEffect(MobEffects.POISON);
                    helper.assertTrue(poison != null && poison.getAmplifier() == 0, "Expected Poison I");
                })
                .thenSucceed();
    }

    /**
     * 敌对关系对称：游侠也把友善阵营当作目标
     *
     * <p>铁傀儡的目标里写死了「打所有 {@code Enemy}」，本模组的敌怪若只索敌玩家，就只能单方面挨打。
     * 这条用例放一只不还手的铁傀儡，检查游侠自己把它锁定为目标。
     */
    @GameTest(template = "ddt_empty", timeoutTicks = 120)
    public static void forestRangerTargetsFriendlyFaction(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        ranger.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0D);
        Mob golem = still(helper.spawn(EntityType.IRON_GOLEM, new BlockPos(10, 4, 4)));
        helper.succeedWhen(() -> helper.assertTrue(
                ranger.getTarget() == golem,
                "The ranger must take the iron golem as a target, got " + ranger.getTarget()));
    }

    /**
     * 索敌范围按圆柱判定：高度差不吃水平射程
     *
     * <p>玩家目标与阵营目标最终都走 {@link CylinderTargetGoal#inRange}，玩家那一档只是候选的枚举方式不同，
     * 因此这里直接量这个判定，不必真的把玩家放进世界。
     */
    @GameTest(template = "ddt_empty")
    public static void forestRangerTargetRangeIgnoresHeight(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        Pig probe = still(helper.spawn(EntityType.PIG, new BlockPos(4, 4, 5)));
        double range = ranger.getAttributeValue(Attributes.FOLLOW_RANGE);
        helper.assertTrue(range == 100.0D, "the ranger must keep a 100-block follow range, got " + range);

        probe.setPos(ranger.getX() + 90.0D, ranger.getY() + 60.0D, ranger.getZ());
        helper.assertTrue(
                CylinderTargetGoal.inRange(ranger, probe, range),
                "a target 90 blocks away and 60 blocks up is inside the cylinder, its 3D distance is "
                        + Math.sqrt(90.0 * 90.0 + 60.0 * 60.0));
        probe.setPos(ranger.getX(), ranger.getY() + 60.0D, ranger.getZ());
        helper.assertTrue(
                CylinderTargetGoal.inRange(ranger, probe, range), "a target straight above is inside the cylinder");
        probe.setPos(ranger.getX() + 101.0D, ranger.getY(), ranger.getZ());
        helper.assertTrue(!CylinderTargetGoal.inRange(ranger, probe, range), "101 blocks horizontally is out of range");
        probe.setPos(ranger.getX(), ranger.getY() + 101.0D, ranger.getZ());
        helper.assertTrue(!CylinderTargetGoal.inRange(ranger, probe, range), "101 blocks vertically is out of range");
        helper.succeed();
    }

    /**
     * 高处的敌人在索敌范围内
     *
     * <p>傀儡站在同一列的 8 格高处：原版把搜索盒竖直只放宽 4 格，这样的目标连候选都不是。
     * 走的是与玩家索敌同一个目标类，区别只在候选的枚举方式。
     * 高度取模板内部，视线才穿过空气，量到的才是搜索盒而不是遮挡。
     */
    @GameTest(template = "ddt_empty", timeoutTicks = 120)
    public static void forestRangerTargetsGolemAboveTheOldSearchBox(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        Mob golem = still(helper.spawn(EntityType.IRON_GOLEM, new BlockPos(5, 12, 4)));
        golem.setPos(ranger.getX(), ranger.getY() + 8.0D, ranger.getZ());
        helper.succeedWhen(() -> helper.assertTrue(
                ranger.getTarget() == golem,
                "the ranger must take a golem 8 blocks above as a target, got " + ranger.getTarget()));
    }

    /**
     * 命中飞行中的玩家打断一次飞行
     *
     * <p>箭的真实飞行要求以玩家身份命中，用例改为投递一次伤害结算之后的事件：判定用的正是这条事件，
     * 「伤害确实落地」与「命中来自游侠的箭」两处门槛都在覆盖之内。
     */
    @GameTest(template = "ddt_empty")
    public static void forestRangerArrowInterruptsFlight(GameTestHelper helper) {
        ForestRangerEntity ranger = spawnRanger(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        SeekerArrow arrow = new SeekerArrow(TFEntities.SEEKER_ARROW.get(), helper.getLevel());
        arrow.setOwner(ranger);
        DamageSource source = helper.getLevel().damageSources().arrow(arrow, ranger);

        player.getAbilities().flying = true;
        player.startFallFlying();
        helper.assertTrue(player.isFallFlying(), "the mock player must start out gliding");
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(player, new DamageContainer(source, 4.0F)));
        helper.assertTrue(!player.getAbilities().flying, "a damaging arrow must switch creative flight off");
        helper.assertTrue(!player.isFallFlying(), "a damaging arrow must end the elytra glide");

        player.getAbilities().flying = true;
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(player, new DamageContainer(source, 0.0F)));
        helper.assertTrue(player.getAbilities().flying, "zero damage must not interrupt the flight");

        SeekerArrow foreign = new SeekerArrow(TFEntities.SEEKER_ARROW.get(), helper.getLevel());
        foreign.setOwner(player);
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(
                player, new DamageContainer(helper.getLevel().damageSources().arrow(foreign, player), 4.0F)));
        helper.assertTrue(
                player.getAbilities().flying, "an arrow that is not the ranger's must not interrupt the flight");
        helper.succeed();
    }

    /**
     * 追踪箭穿过同类
     *
     * <p>另一名游侠站在射线正中：箭必须从它身上穿过去打目标，否则同族会互相误伤。
     * 目标中毒说明箭确实飞到了终点，被穿过的那只满血说明途中没有结算伤害。
     */
    @GameTest(template = "ddt_empty", timeoutTicks = 140)
    public static void forestRangerArrowPassesThroughFellowRangers(GameTestHelper helper) {
        ForestRangerEntity shooter = spawnRanger(helper);
        shooter.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0D);
        ForestRangerEntity blocker = still(helper.spawn(ForestRanger.FOREST_RANGER.get(), new BlockPos(7, 4, 4)));
        Pig target = still(helper.spawn(EntityType.PIG, new BlockPos(11, 4, 4)));
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60.0D);
        target.setHealth(60.0F);
        shooter.setTarget(target);
        helper.succeedWhen(() -> {
            helper.assertTrue(
                    target.hasEffect(MobEffects.POISON), "The arrow must reach the target behind the fellow ranger");
            helper.assertTrue(
                    blocker.getHealth() == blocker.getMaxHealth(),
                    "The fellow ranger must take no arrow damage, health " + blocker.getHealth());
        });
    }

    /**
     * 攀爬：梯子进得了寻路图，游侠也会顺着梯子爬上去
     *
     * <p>寻路那一半先断言「从地面到梯顶上方那一格有可达路线」。
     * 运动那一半每刻把目标钉回梯子——随机漫步会挑别的落脚点，不钉住就会把路线抢走。
     */
    @GameTest(template = "ddt_empty", timeoutTicks = 200)
    public static void forestRangerClimbsLadders(GameTestHelper helper) {
        buildTower(helper, true);
        ForestRangerEntity ranger = spawnRangerAt(helper, LADDER_FOOT);
        // 寻路与移动控制吃的是世界坐标，相对坐标必须先换算
        BlockPos top = helper.absolutePos(LADDER_TOP);
        int footY = helper.absolutePos(LADDER_FOOT).getY();
        helper.runAtTickTime(5, () -> {
            Path path = ranger.getNavigation().createPath(top, 1);
            helper.assertTrue(path != null && path.canReach(), "a ladder must be routable, got " + describe(path));
        });
        helper.succeedWhen(() -> {
            Vec3 centre = Vec3.atBottomCenterOf(top);
            ranger.getNavigation().moveTo(centre.x, centre.y, centre.z, 1.0D);
            helper.assertTrue(
                    ranger.getBlockY() >= footY + 4,
                    "the ranger must climb the ladder, still at y=" + ranger.getY() + " from " + footY);
        });
    }

    /**
     * 攀爬不是爬墙：同样一面墙，没有梯子就到不了墙顶
     *
     * <p>这条用例挡住「把 {@code PathType#OPEN} 一律当成可走」的写法：那样墙侧的空格会被当成落脚点，
     * 寻路器会给出爬墙的路线
     */
    @GameTest(template = "ddt_empty", timeoutTicks = 40)
    public static void forestRangerDoesNotClimbBareWalls(GameTestHelper helper) {
        buildTower(helper, false);
        ForestRangerEntity ranger = spawnRangerAt(helper, LADDER_FOOT);
        helper.runAtTickTime(5, () -> {
            Path path = ranger.getNavigation().createPath(helper.absolutePos(TOP_OF_WALL), 1);
            helper.assertTrue(
                    path == null || !path.canReach(), "a bare wall must not be routable, got a reachable path");
            helper.succeed();
        });
    }

    /**
     * 一面八格高的墙，西面可以贴梯子，梯脚垫一块石板
     *
     * <p>梯子的 {@code FACING} 指向背离支撑面的一侧：墙在东，梯子朝西
     */
    private static void buildTower(GameTestHelper helper, boolean withLadder) {
        helper.setBlock(LADDER_FOOT.below(), Blocks.STONE);
        helper.setBlock(new BlockPos(LADDER_X, 0, LANE_Z), Blocks.STONE);
        for (int y = 1; y <= 8; y++) {
            helper.setBlock(new BlockPos(WALL_X, y, LANE_Z), Blocks.STONE);
            if (withLadder && y <= 7) {
                helper.setBlock(
                        new BlockPos(LADDER_X, y, LANE_Z),
                        Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
            }
        }
    }

    private static String describe(Path path) {
        if (path == null) {
            return "no path";
        }
        StringBuilder builder = new StringBuilder(path.canReach() ? "a reached path:" : "an unreached path:");
        for (int i = 0; i < path.getNodeCount(); i++) {
            builder.append(' ').append(path.getNodePos(i).toShortString());
        }
        return builder.toString();
    }

    private static <T extends Mob> T still(T mob) {
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setDeltaMovement(Vec3.ZERO);
        return mob;
    }

    private static ForestRangerEntity spawnRanger(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 4, 4);
        helper.setBlock(pos.below(), Blocks.STONE);
        return spawnRangerAt(helper, pos);
    }

    private static ForestRangerEntity spawnRangerAt(GameTestHelper helper, BlockPos pos) {
        ForestRangerEntity ranger = helper.spawn(ForestRanger.FOREST_RANGER.get(), pos);
        ranger.finalizeSpawn(
                helper.getLevel(),
                helper.getLevel().getCurrentDifficultyAt(ranger.blockPosition()),
                MobSpawnType.COMMAND,
                null);
        return ranger;
    }

    private static SeekerArrow findArrow(GameTestHelper helper, ForestRangerEntity ranger) {
        return helper
                .getLevel()
                .getEntitiesOfClass(
                        SeekerArrow.class, ranger.getBoundingBox().inflate(18.0), arrow -> arrow.getOwner() == ranger)
                .stream()
                .findFirst()
                .orElse(null);
    }
}
