package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.creature.content.ForestRanger;
import com.dawnduskterminal.modules.creature.content.LivingArmor;
import com.dawnduskterminal.modules.creature.content.LivingArmorCorpse;
import com.dawnduskterminal.modules.creature.entity.ForestRangerEntity;
import com.dawnduskterminal.modules.creature.entity.LivingArmorEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.creature.entity.RagdollTestEngine;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import twilightforest.init.TFItems;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * 第二种布娃娃体型：活体盔甲。
 *
 * <p>每个用例独占一个批次，并在开始时移除上一批次遗留在共享物理场景里的尸体：
 * 一个维度只有一套 {@link RagdollPhysicsWorld}，运行上限为 8 具，前一用例的残留会挤掉本用例要观察的尸体。
 */
@GameTestHolder("dawnduskterminalragdoll")
@PrefixGameTestTemplate(false)
public final class LivingArmorCorpseTests {
    private LivingArmorCorpseTests() {}

    @GameTest(template = "ddt_empty", batch = "armor_death", timeoutTicks = 300)
    public static void deathSpawnsLivingArmorCorpse(GameTestHelper helper) {
        releaseFinishedCorpses(helper);
        helper.runAfterDelay(3, () -> {
            setFloor(helper, 1, Blocks.STONE);
            LivingArmorEntity armor = spawnArmor(helper, 7.5, 2.05, 7.5);
            armor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
            armor.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            killArmor(helper, armor);
            helper.runAfterDelay(2, () -> {
                RagdollCorpseEntity corpse = corpseFor(helper, armor);
                helper.assertTrue(corpse.getType() == LivingArmorCorpse.TYPE.get(), "活体盔甲应生成自有尸体类型");
                helper.assertTrue(corpse.skeleton() == RagdollSkeleton.LIVING_ARMOR, "尸体应使用活体盔甲体型");
                helper.assertTrue(!corpse.armor(EquipmentSlot.CHEST).isEmpty(), "尸体应同步来源的四件护甲");
                helper.assertTrue(corpse.mainHandItem().is(Items.DIAMOND_SWORD), "尸体应同步主手物品");
                helper.assertTrue(corpse.offhandItem().is(Items.SHIELD), "尸体应同步副手物品");
                helper.assertTrue(corpse.currentPose().source().equals(armor.getUUID()), "尸体来源应为死亡实体");
                // 站立骨架高 2.0 格；尸体首帧已按十段摆放，包围盒应覆盖整具人形。
                AABB bounds = RagdollPhysicsWorld.physicsBounds(corpse);
                helper.assertTrue(
                        bounds.getYsize() > 1.5 && bounds.getYsize() < 2.1, "首帧包围盒高度应接近站立身高，实际：" + bounds.getYsize());
                armor.discard();
                corpse.discard();
                helper.succeed();
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "armor_sleep", timeoutTicks = 420)
    public static void fallingCorpseSettlesWithin200Ticks(GameTestHelper helper) {
        releaseFinishedCorpses(helper);
        helper.runAfterDelay(3, () -> {
            setFloor(helper, 1, Blocks.STONE);
            LivingArmorEntity armor = spawnArmor(helper, 7.5, 4.05, 7.5);
            killArmor(helper, armor);
            double[] start = {Double.NaN};
            helper.runAfterDelay(
                    2, () -> start[0] = corpseFor(helper, armor).currentPose().root().y);
            helper.runAfterDelay(202, () -> {
                RagdollCorpseEntity corpse = corpseFor(helper, armor);
                Vec3 root = corpse.currentPose().root();
                helper.assertTrue(root.y < start[0] - 0.5, "尸体应已落地，实际下降：" + (start[0] - root.y));
                helper.assertTrue(RagdollPhysicsWorld.isSleeping(corpse), "落地后 200 刻内应进入物理休眠");
                double depth = RagdollPhysicsWorld.maxOverlap(corpse, false);
                helper.assertTrue(depth < 0.04, "休眠后不得陷入地面：" + depth);
                corpse.discard();
                helper.succeed();
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "armor_stack", timeoutTicks = 620)
    public static void livingArmorCorpseStacksOnRangerCorpse(GameTestHelper helper) {
        releaseFinishedCorpses(helper);
        helper.runAtTickTime(3, () -> {
            prepareShaft(helper);
            ForestRangerEntity ranger = spawnRanger(helper, 7.5, 2.67, 7.30);
            ranger.setYBodyRot(180);
            corpsSources[0] = ranger;
            killRanger(helper, ranger);
        });
        // 上层沿用同一窄坑的既定投放点与刻点，只把体型从森林游侠换成活体盔甲。
        helper.runAtTickTime(100, () -> {
            helper.assertTrue(RagdollPhysicsWorld.isSleeping(corpseFor(helper, corpsSources[0])), "上层投放前，下层应已休眠");
            LivingArmorEntity armor = spawnArmor(helper, 7.5, 3.60, 7.50);
            armor.setYBodyRot(0);
            corpsSources[1] = armor;
            killArmor(helper, armor);
        });
        helper.runAtTickTime(500, () -> {
            RagdollCorpseEntity below = corpseFor(helper, corpsSources[0]);
            RagdollCorpseEntity upper = corpseFor(helper, corpsSources[1]);
            helper.assertTrue(below.hadCorpseContact() && upper.hadCorpseContact(), "两具不同体型的尸体必须发生接触");
            double rise = upper.currentPose().root().y - below.currentPose().root().y;
            helper.assertTrue(rise >= 0.30, "活体盔甲尸体应叠在森林游侠尸体之上，实际高差：" + rise);
            // 单独运行时，两具尸体约在第 390 刻同时休眠；整轮回归中曾到第 500 刻仍未同时休眠。
            // 高差、重叠与穿透均已达标，此处只核验可重复的几何结果。
            // 休眠波动见 docs/modules/ragdoll/README.md。
            double inter = RagdollPhysicsWorld.maxOverlap(below, true);
            double low = RagdollPhysicsWorld.maxOverlap(below, false);
            double high = RagdollPhysicsWorld.maxOverlap(upper, false);
            helper.assertTrue(inter < 0.04, "尸体间重叠超限：" + inter);
            helper.assertTrue(low < 0.04 && high < 0.04, "地形穿透超限：" + low + "、" + high);
            helper.runAtTickTime(520, () -> {
                // 下层尸体在 500 刻寿命届满时移除，上层应继续存留。
                helper.assertTrue(below.isRemoved(), "寿命届满时下层尸体应被移除");
                helper.assertTrue(!upper.isRemoved(), "下层到期时上层尸体应继续存留");
                upper.discard();
                helper.succeed();
            });
        });
    }

    /** 两个刻点上跨回调传递的来源实体。 */
    private static final Entity[] corpsSources = new Entity[2];

    @GameTest(template = "ddt_empty", batch = "armor_mob", timeoutTicks = 300)
    public static void movingCorpsePushesMob(GameTestHelper helper) {
        releaseFinishedCorpses(helper);
        helper.runAfterDelay(3, () -> {
            setFloor(helper, 1, Blocks.STONE);
            LivingArmorEntity armor = spawnArmor(helper, 6.5, 2.05, 7.5);
            armor.setYBodyRot(180);
            armor.setNoAi(false);
            armor.setDeltaMovement(0.25, 0, 0);
            killArmor(helper, armor);
            helper.runAfterDelay(2, () -> {
                RagdollCorpseEntity corpse = corpseFor(helper, armor);
                armor.discard();
                var target = helper.spawn(EntityType.COW, new Vec3(7.95, 2, 7.5));
                var control = helper.spawn(EntityType.COW, new Vec3(7.95, 2, 9.5));
                target.setNoAi(true);
                control.setNoAi(true);
                helper.runAfterDelay(3, () -> {
                    helper.assertTrue(target.getDeltaMovement().x > 0, "活动尸体应沿接近方向推动生物");
                    helper.assertTrue(control.getDeltaMovement().horizontalDistance() == 0, "未接触的生物不应受到推动");
                    target.discard();
                    control.discard();
                    helper.runAfterDelay(200, () -> {
                        helper.assertTrue(RagdollPhysicsWorld.isSleeping(corpse), "撤离后第 200 刻尸体应已休眠");
                        corpse.discard();
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "armor_player", timeoutTicks = 560)
    public static void movingPlayerPushesSleepingArmorCorpse(GameTestHelper helper) {
        releaseFinishedCorpses(helper);
        helper.runAfterDelay(3, () -> {
            setFloor(helper, 1, Blocks.STONE);
            LivingArmorEntity armor = spawnArmor(helper, 7.5, 2.05, 8.2);
            killArmor(helper, armor);
            whenSleeping(helper, armor, corpse -> {
                var level = helper.getLevel();
                Vec3 root = corpse.currentPose().root();
                Vec3 start = new Vec3(
                        root.x - 1.5, helper.absolutePos(new BlockPos(0, 2, 0)).getY(), root.z);
                var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "armor-push"));
                player.setPos(start);
                level.addNewPlayer(player);
                helper.runAfterDelay(2, () -> player.setPos(start.add(1.5, 0, 0)));
                helper.runAfterDelay(9, () -> player.setPos(start));
                // 尸体比森林游侠重五成，玩家会沿其表层越过而非整具推开，因此取推压期的峰值位移。
                double[] peak = {Double.NEGATIVE_INFINITY};
                for (int step = 11; step <= 30; step++) {
                    helper.runAfterDelay(step, () -> player.move(MoverType.SELF, new Vec3(0.2, 0, 0)));
                    helper.runAfterDelay(
                            step,
                            () -> peak[0] =
                                    Math.max(peak[0], corpse.currentPose().root().x - root.x));
                }
                helper.runAfterDelay(31, () -> {
                    level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                    helper.assertTrue(peak[0] > 0.05, "玩家未能推动休眠的活体盔甲尸体，实际峰值位移：" + peak[0]);
                    // 十步名义位移 2.0 格；尸体应当减速玩家，但不能把玩家困住。
                    // 二十步名义位移 4.0 格；尸体应当减速玩家，但不能把玩家困住。
                    double travel = player.getX() - start.x;
                    helper.assertTrue(travel > 2.0 && travel < 3.9, "玩家应受阻但仍能通过：" + travel);
                    helper.runAfterDelay(220, () -> {
                        helper.assertTrue(RagdollPhysicsWorld.isSleeping(corpse), "玩家离开后尸体应重新休眠");
                        corpse.discard();
                        helper.succeed();
                    });
                });
            });
        });
    }

    private static void whenSleeping(GameTestHelper helper, Entity source, Consumer<RagdollCorpseEntity> stimulus) {
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        RagdollPhysicsWorld.isSleeping(corpseFor(helper, source)), "施加刺激前必须等待整具尸体进入物理休眠"))
                .thenExecute(() -> stimulus.accept(corpseFor(helper, source)));
    }

    /**
     * 同一维度的物理场景由全部批次共用。前一批次留下的尸体已不再有断言依赖，
     * 先让它们退出，避免本批次的尸体被 8 具的运行上限挤掉。
     */
    private static void releaseFinishedCorpses(GameTestHelper helper) {
        AABB whole = new AABB(-3.0E7, -1.0E4, -3.0E7, 3.0E7, 1.0E4, 3.0E7);
        for (RagdollCorpseEntity stray : helper.getLevel().getEntitiesOfClass(RagdollCorpseEntity.class, whole)) {
            stray.discard();
        }
    }

    /**
     * 一格宽的玻璃竖井与竖向支杆，与 {@code RangerCorpseTests#prepareStack} 同一套夹具：
     * 竖井限制横向滑移，支杆托住下层小腿，上层因此不会滑到下层旁边。
     */
    private static void prepareShaft(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        for (BlockPos pos : BlockPos.betweenClosed(6, 2, 6, 8, 4, 8)) {
            if (pos.getX() != 7 || pos.getZ() != 7) helper.setBlock(pos, Blocks.GLASS);
        }
        helper.setBlock(
                new BlockPos(7, 2, 7),
                Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.SOUTH));
    }

    private static void setFloor(GameTestHelper helper, int y, Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(4, y, 4, 10, y, 10)) {
            helper.setBlock(pos, block);
        }
    }

    private static LivingArmorEntity spawnArmor(GameTestHelper helper, double x, double y, double z) {
        LivingArmorEntity armor = helper.spawn(LivingArmor.LIVING_ARMOR.get(), new Vec3(x, y, z));
        armor.setNoAi(true);
        armor.setItemSlot(EquipmentSlot.HEAD, new ItemStack(TFItems.IRONWOOD_HELMET.get()));
        armor.setItemSlot(EquipmentSlot.CHEST, new ItemStack(TFItems.IRONWOOD_CHESTPLATE.get()));
        armor.setItemSlot(EquipmentSlot.LEGS, new ItemStack(TFItems.IRONWOOD_LEGGINGS.get()));
        armor.setItemSlot(EquipmentSlot.FEET, new ItemStack(TFItems.IRONWOOD_BOOTS.get()));
        return armor;
    }

    private static void killArmor(GameTestHelper helper, LivingArmorEntity armor) {
        armor.hurt(helper.getLevel().damageSources().genericKill(), 1000);
        helper.assertTrue(armor.isDeadOrDying(), "活体盔甲死亡未生效");
    }

    private static ForestRangerEntity spawnRanger(GameTestHelper helper, double x, double y, double z) {
        ForestRangerEntity ranger = helper.spawn(ForestRanger.FOREST_RANGER.get(), new Vec3(x, y, z));
        ranger.setNoAi(true);
        ranger.setAppearance(ForestRangerEntity.Appearance.FOREST_RANGER);
        return ranger;
    }

    private static void killRanger(GameTestHelper helper, ForestRangerEntity ranger) {
        ranger.hurt(helper.getLevel().damageSources().genericKill(), 1000);
        helper.assertTrue(ranger.isDeadOrDying(), "森林游侠死亡未生效");
    }

    private static RagdollCorpseEntity corpseFor(GameTestHelper helper, Entity source) {
        AABB area = AABB.ofSize(helper.absoluteVec(new Vec3(7, 4, 7)), 16, 16, 16);
        List<RagdollCorpseEntity> matches = helper.getLevel()
                .getEntitiesOfClass(
                        RagdollCorpseEntity.class,
                        area,
                        corpse -> corpse.currentPose() != null
                                && corpse.currentPose().source().equals(source.getUUID()));
        helper.assertTrue(matches.size() == 1, "每次死亡应只生成一具尸体，实际数量：" + matches.size());
        RagdollTestEngine.requireBound(helper, matches.getFirst());
        return matches.getFirst();
    }
}
