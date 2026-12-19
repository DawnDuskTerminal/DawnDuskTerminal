package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.content.ForestRanger;
import com.dawnduskterminal.modules.creature.content.RangerCorpse;
import com.dawnduskterminal.modules.creature.entity.ForestRangerEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import com.dawnduskterminal.modules.creature.entity.RagdollTestEngine;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import twilightforest.init.TFItems;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder("dawnduskterminalragdoll")
@PrefixGameTestTemplate(false)
public final class RangerCorpseTests {
    private RangerCorpseTests() {}

    @GameTest(template = "ddt_empty", batch = "ragdoll_motion")
    public static void runningRisingFallingAndKnockbackKeepMomentum(GameTestHelper helper) {
        var run = movingRanger(helper, 4, 4, new Vec3(0.25, 0, 0));
        var rise = movingRanger(helper, 4, 10, new Vec3(0, 0.3, 0));
        var fall = movingRanger(helper, 10, 4, new Vec3(0, -0.3, 0));
        var pushed = movingRanger(helper, 10, 10, Vec3.ZERO);
        // 模拟攻击方在致命伤返回后追加的击退。
        pushed.knockback(0.25, -1, 0);
        helper.runAfterDelay(1, () -> {
            var running = corpseFor(helper, run);
            var rising = corpseFor(helper, rise);
            var falling = corpseFor(helper, fall);
            var hit = corpseFor(helper, pushed);
            double x = running.currentPose().root().x;
            double up = rising.currentPose().root().y;
            double down = falling.currentPose().root().y;
            double start = hit.currentPose().root().x;
            int interval = RagdollCorpseEntity.SNAPSHOT_INTERVAL;
            helper.runAfterDelay(interval, () -> {
                double dx = (running.currentPose().root().x - x) / interval;
                double knockback = (hit.currentPose().root().x - start) / interval;
                helper.assertTrue(dx > 0.15 && dx < 0.30, "奔跑位移异常：" + dx);
                helper.assertTrue(rising.currentPose().root().y > up + 0.10 * interval, "上升动量丢失");
                helper.assertTrue(falling.currentPose().root().y < down - 0.20 * interval, "下落动量丢失");
                helper.assertTrue(knockback > 0.15 && knockback < 0.30, "击退丢失或重复：" + knockback);
                for (var corpse : List.of(running, rising, falling, hit)) corpse.discard();
                helper.succeed();
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_motion")
    public static void turningAcrossYawBoundaryKeepsDirection(GameTestHelper helper) {
        var ranger = spawnRanger(helper, 7, 6, 7, ForestRangerEntity.Appearance.FOREST_RANGER);
        helper.runAfterDelay(3, () -> {
            ranger.yBodyRotO = 175;
            ranger.yBodyRot = -175;
            killRanger(helper, ranger);
        });
        helper.runAfterDelay(4, () -> {
            var corpse = corpseFor(helper, ranger);
            var first = corpse.currentPose();
            helper.runAfterDelay(RagdollCorpseEntity.SNAPSHOT_INTERVAL, () -> {
                var next = corpse.currentPose();
                float turn = new Quaternionf(next.part(Segment.TORSO).rotation())
                        .div(first.part(Segment.TORSO).rotation())
                        .y;
                helper.assertTrue(turn < -0.05F && turn > -0.25F, "跨越角度边界后的转身方向或幅度异常：" + turn);
                helper.assertTrue(first.root().distanceToSqr(next.root()) < 0.04, "原地转身不应产生大幅平移");
                corpse.discard();
                helper.succeed();
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_motion")
    public static void sprintingThighsContinueSwinging(GameTestHelper helper) {
        var ranger = gaitRanger(helper, 7, 7, true);
        helper.runAfterDelay(6, () -> killRanger(helper, ranger));
        helper.runAfterDelay(7, () -> {
            var corpse = corpseFor(helper, ranger);
            var first = corpse.currentPose();
            helper.runAfterDelay(RagdollCorpseEntity.SNAPSHOT_INTERVAL, () -> {
                var next = corpse.currentPose();
                float left = thighPitch(next, Segment.LEFT_THIGH) - thighPitch(first, Segment.LEFT_THIGH);
                float right = thighPitch(next, Segment.RIGHT_THIGH) - thighPitch(first, Segment.RIGHT_THIGH);
                helper.assertTrue(left < -0.06F && right > 0.06F, "疾跑摆腿未延续：" + left + "，" + right);
                corpse.discard();
                helper.succeed();
            });
        });
    }

    private static float thighPitch(RagdollCorpseEntity.Frame frame, Segment thigh) {
        return new Quaternionf(frame.part(Segment.TORSO).rotation())
                .invert()
                .mul(frame.part(thigh).rotation())
                .getEulerAnglesXYZ(new Vector3f())
                .x;
    }

    private static ForestRangerEntity movingRanger(GameTestHelper helper, int x, int z, Vec3 velocity) {
        var ranger = spawnRanger(helper, x, 6, z, ForestRangerEntity.Appearance.FOREST_RANGER);
        ranger.setNoAi(false);
        ranger.setNoGravity(true);
        ranger.setDeltaMovement(velocity);
        killRanger(helper, ranger);
        return ranger;
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_gait")
    public static void walkingAndRunningReverseThighsAfterHalfCycle(GameTestHelper helper) {
        var walk = gaitRanger(helper, 4, 4, false);
        var run = gaitRanger(helper, 4, 10, true);
        var laterWalk = gaitRanger(helper, 10, 4, false);
        var laterRun = gaitRanger(helper, 10, 10, true);
        // 分别等到疾跑和行走的可见起点，再间隔约半个周期采样第二次。
        helper.runAfterDelay(4, () -> killRanger(helper, run));
        helper.runAfterDelay(5, () -> assertGait(helper, run, 1));
        helper.runAfterDelay(6, () -> killRanger(helper, walk));
        helper.runAfterDelay(7, () -> assertGait(helper, walk, 1));
        helper.runAfterDelay(11, () -> killRanger(helper, laterRun));
        helper.runAfterDelay(12, () -> assertGait(helper, laterRun, -1));
        helper.runAfterDelay(16, () -> killRanger(helper, laterWalk));
        helper.runAfterDelay(17, () -> {
            assertGait(helper, laterWalk, -1);
            // 仅检查初姿，结束后移除仍在下落的四具尸体，避免参与下一批次的接触求解。
            for (var source : List.of(walk, run, laterWalk, laterRun)) {
                corpseFor(helper, source).discard();
            }
            helper.succeed();
        });
    }

    private static ForestRangerEntity gaitRanger(GameTestHelper helper, int x, int z, boolean running) {
        var ranger = spawnRanger(helper, x, 4, z, ForestRangerEntity.Appearance.FOREST_RANGER);
        ranger.setNoGravity(true);
        ranger.setOnGround(true);
        ranger.setSprinting(running);
        // 固定步幅输入，仅改变动作持续时间。
        helper.onEachTick(() -> ranger.walkAnimation.setSpeed(0.6F));
        return ranger;
    }

    private static void assertGait(GameTestHelper helper, ForestRangerEntity ranger, int direction) {
        var frame = corpseFor(helper, ranger).currentPose();
        var torso = frame.part(Segment.TORSO).rotation();
        float left = new Quaternionf(torso)
                .invert()
                .mul(frame.part(Segment.LEFT_THIGH).rotation())
                .x;
        float right = new Quaternionf(torso)
                .invert()
                .mul(frame.part(Segment.RIGHT_THIGH).rotation())
                .x;
        helper.assertTrue((left - right) * direction > 0.15F, "双腿相位不符：" + left + "，" + right);
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_jump")
    public static void airborneThighsKeepTheirLead(GameTestHelper helper) {
        var ranger = spawnRanger(helper, 7, 5, 7, ForestRangerEntity.Appearance.FOREST_RANGER);
        ranger.setNoAi(false);
        ranger.setOnGround(false);
        ranger.setNoGravity(true);
        ranger.setDeltaMovement(0, 0.12, 0);
        helper.runAfterDelay(10, () -> killRanger(helper, ranger));
        helper.runAfterDelay(11, () -> {
            var corpse = corpseFor(helper, ranger);
            var frame = corpse.currentPose();
            var inverse = new Quaternionf(frame.part(Segment.TORSO).rotation()).invert();
            float left =
                    new Quaternionf(inverse).mul(frame.part(Segment.LEFT_THIGH).rotation()).x;
            float right = inverse.mul(frame.part(Segment.RIGHT_THIGH).rotation()).x;
            helper.assertTrue(left > 0.25F && right - left > 0.03F && right < 0.42F, "腾空双髋姿态异常：" + left + "，" + right);
            corpse.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_pose", timeoutTicks = 300)
    public static void drawingBowKeepsBentElbowAndSettles(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        ForestRangerEntity source = killDrawingRanger(helper, 7);
        helper.runAfterDelay(1, () -> {
            var corpse = corpseFor(helper, source);
            var initial = corpse.currentPose();
            checkBowElbow(helper, initial);
            // 初姿在首次步进前发布，下一次活动采样才包含求解结果。
            helper.runAfterDelay(RagdollCorpseEntity.SNAPSHOT_INTERVAL, () -> {
                var solved = corpse.currentPose();
                helper.assertTrue(
                        solved != initial && !solved.still() && solved.root().y < initial.root().y, "首次求解后的活动快照未记录下落");
                checkBowElbow(helper, solved);
                whenSleeping(helper, source, settled -> {
                    helper.assertTrue(RagdollPhysicsWorld.maxOverlap(settled, false) < 0.04, "休眠后尸体不应陷入地面");
                    helper.succeed();
                });
            });
        });
    }

    private static void checkBowElbow(GameTestHelper helper, RagdollCorpseEntity.Frame frame) {
        var arm = frame.part(Segment.LEFT_ARM);
        var forearm = frame.part(Segment.LEFT_FOREARM);
        Quaternionf elbow = new Quaternionf(arm.rotation()).invert().mul(forearm.rotation());
        helper.assertTrue(
                Math.abs(2 * Math.atan2(elbow.x, elbow.w) - Math.toRadians(72.5)) < Math.toRadians(5),
                "左肘未保留拉弓弯曲角，实际旋转：" + elbow);
        Vector3f upper = new Vector3f(-0.045F, -0.13F, 0).rotate(arm.rotation()).add(arm.x(), arm.y(), arm.z());
        Vector3f lower =
                new Vector3f(0.06F, 0.15F, 0).rotate(forearm.rotation()).add(forearm.x(), forearm.y(), forearm.z());
        helper.assertTrue(upper.distance(lower) < 0.005F, "左肘两侧锚点发生分离");
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_pose")
    public static void wallBlocksBowPoseButNotBindPose(GameTestHelper helper) {
        for (int x = 6; x <= 7; x++) helper.setBlock(new BlockPos(x, 4, 8), Blocks.STONE);
        ForestRangerEntity source = killDrawingRanger(helper, 7.7);
        helper.runAfterDelay(1, () -> {
            var frame = corpseFor(helper, source).currentPose();
            Quaternionf elbow = new Quaternionf(frame.part(Segment.LEFT_ARM).rotation())
                    .invert()
                    .mul(frame.part(Segment.LEFT_FOREARM).rotation());
            helper.assertTrue(Math.abs(elbow.x) < 0.05, "拉弓姿势穿墙时应恢复绑定姿势");
            helper.assertTrue(RagdollPhysicsWorld.maxOverlap(corpseFor(helper, source), false) < 0.002, "回退后尸体仍与墙壁相交");
            // 贴墙夹具没有地板，断言完成后不得让其自由落体参与同批次的休眠检查。
            corpseFor(helper, source).discard();
            helper.succeed();
        });
    }

    private static ForestRangerEntity killDrawingRanger(GameTestHelper helper, double z) {
        ForestRangerEntity source = spawnRanger(helper, 7, 3, z, ForestRangerEntity.Appearance.FOREST_RANGER_2);
        source.setYBodyRot(0);
        source.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TFItems.SEEKER_BOW.get()));
        source.startUsingItem(InteractionHand.MAIN_HAND);
        helper.assertTrue(source.isUsingItem(), "死亡前游侠应在使用追踪弓");
        killRanger(helper, source);
        return source;
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_items", timeoutTicks = 300)
    public static void deathKeepsMainHandAndOffhandItems(GameTestHelper helper) {
        AABB whole = new AABB(-3.0E7, -1.0E4, -3.0E7, 3.0E7, 1.0E4, 3.0E7);
        for (RagdollCorpseEntity stray : helper.getLevel().getEntitiesOfClass(RagdollCorpseEntity.class, whole)) {
            stray.discard();
        }
        setFloor(helper, 1, Blocks.STONE);
        ForestRangerEntity source = spawnRanger(helper, 7, 2.05, 7, ForestRangerEntity.Appearance.FOREST_RANGER);
        source.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TFItems.SEEKER_BOW.get()));
        source.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        killRanger(helper, source);
        helper.runAfterDelay(2, () -> {
            RagdollCorpseEntity corpse = corpseFor(helper, source);
            helper.assertTrue(corpse.mainHandItem().is(TFItems.SEEKER_BOW.get()), "尸体应同步主手弓");
            helper.assertTrue(corpse.offhandItem().is(Items.SHIELD), "尸体应同步副手物品");
            RagdollCorpseEntity late = RangerCorpse.TYPE.get().create(helper.getLevel());
            helper.assertTrue(late != null, "尸体类型应可按注册工厂构造");
            late.getEntityData().assignValues(corpse.getEntityData().getNonDefaultValues());
            helper.assertTrue(
                    late.mainHandItem().is(TFItems.SEEKER_BOW.get())
                            && late.offhandItem().is(Items.SHIELD),
                    "晚加入者应从初始同步取得主副手物品");
            late.discard();
            corpse.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 300)
    public static void rangerCorpsesCollideAndProvideLateTrackingPose(GameTestHelper helper) {
        for (int x = 3; x <= 11; x++) {
            for (int z = 3; z <= 11; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                if (z == 7) {
                    helper.setBlock(new BlockPos(x, 2, z), Blocks.STONE_STAIRS);
                }
            }
        }
        ForestRangerEntity first = killRanger(helper, 7.0, 2.5, 7.25, ForestRangerEntity.Appearance.FOREST_RANGER);
        List<ForestRangerEntity> sources = List.of(
                first,
                killRanger(helper, 7.22, 3.2, 7.35, ForestRangerEntity.Appearance.FOREST_RANGER_2),
                killRanger(helper, 6.85, 4.15, 7.05, ForestRangerEntity.Appearance.FOREST_RANGER));
        helper.runAfterDelay(5, () -> {
            for (ForestRangerEntity source : sources) {
                RagdollCorpseEntity corpse = corpseFor(helper, source);
                helper.assertTrue(
                        corpse.currentPose().appearance()
                                == source.getAppearance().ordinal(),
                        "外观未同步");
                helper.assertTrue(!corpse.shouldBeSaved() && !corpse.canBeCollidedWith(), "尸体不应存档或启用整具硬碰撞箱");
            }
        });
        helper.succeedWhen(() -> {
            boolean hasStillPose = false;
            for (ForestRangerEntity source : sources) {
                RagdollCorpseEntity corpse = corpseFor(helper, source);
                helper.assertTrue(corpse.hadCorpseContact(), "每具尸体都应与其他尸体发生接触");
                hasStillPose |= corpse.currentPose().still();
                helper.assertTrue(
                        corpse.getY()
                                > helper.absolutePos(new BlockPos(0, 2, 0)).getY(),
                        "尸体穿过了测试地面");
                // 从追踪器使用的完整初始数据恢复，不回放之前的任何增量。
                RagdollCorpseEntity late = RangerCorpse.TYPE.get().create(helper.getLevel());
                helper.assertTrue(late != null, "尸体类型应可按注册工厂构造");
                late.getEntityData().assignValues(corpse.getEntityData().getNonDefaultValues());
                helper.assertTrue(corpse.currentPose().equals(late.interpolatedPose(0)), "迟到观察者应立即取得服务端最新姿势");
            }
            helper.assertTrue(hasStillPose, "应在测试期限内至少观察到一具静止尸体");
        });
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 260)
    public static void overlappingDeathsStayOnThePlatform(GameTestHelper helper) {
        for (int x = 2; x <= 12; x++) {
            for (int z = 2; z <= 12; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                if (x >= 4 && x <= 10 && z >= 7) {
                    helper.setBlock(new BlockPos(x, 2, z), z == 7 ? Blocks.STONE_STAIRS : Blocks.STONE);
                }
            }
        }
        List<ForestRangerEntity> sources = List.of(
                spawnRanger(helper, 7.50, 2.58, 7.65, ForestRangerEntity.Appearance.FOREST_RANGER),
                spawnRanger(helper, 7.50, 2.58, 7.65, ForestRangerEntity.Appearance.FOREST_RANGER_2),
                spawnRanger(helper, 7.50, 2.58, 7.65, ForestRangerEntity.Appearance.FOREST_RANGER));
        // 模拟禁用 AI 的实体积累了尚未用于移动的挤压速度。
        sources.get(1).push(0.8, 0, -0.8);
        sources.forEach(source -> killRanger(helper, source));
        helper.runAfterDelay(1, () -> {
            List<Vec3> roots = sources.stream()
                    .map(source -> corpseFor(helper, source).currentPose().root())
                    .toList();
            for (int i = 0; i < roots.size(); i++) {
                for (int j = i + 1; j < roots.size(); j++) {
                    helper.assertTrue(roots.get(i).distanceTo(roots.get(j)) >= 0.20, "同一刻生成的尸体初始位置应分开");
                }
            }
        });
        AABB platform = AABB.encapsulatingFullBlocks(
                helper.absolutePos(new BlockPos(2, 2, 2)), helper.absolutePos(new BlockPos(12, 7, 12)));
        helper.onEachTick(() -> {
            if (helper.getTick() < 5) {
                return;
            }
            for (ForestRangerEntity source : sources) {
                RagdollCorpseEntity corpse = corpseFor(helper, source);
                helper.assertTrue(platform.contains(corpse.currentPose().root()), "尸体被弹出了台阶测试平台");
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getTick() >= 220, "等待尸体完成台阶上的运动");
            for (ForestRangerEntity source : sources) {
                helper.assertTrue(corpseFor(helper, source).currentPose().still(), "尸体应在平台内静止");
            }
        });
    }

    @GameTest(template = "ddt_empty")
    public static void blockedDeathKeepsTheOriginalEntity(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(5, 1, 5, 9, 6, 9)) {
            helper.setBlock(pos, Blocks.STONE);
        }
        ForestRangerEntity source = killRanger(helper, 7.5, 2.5, 7.5, ForestRangerEntity.Appearance.FOREST_RANGER);
        helper.runAtTickTime(5, () -> {
            helper.assertTrue(!source.isRemoved(), "无法放置尸体时应保留原版死亡过程");
            helper.assertTrue(corpsesFor(helper, source).isEmpty(), "不能将尸体生成在实体方块内部");
            helper.succeed();
        });
    }

    static void checkMarkedTarget(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        var source = dropRanger(helper, 7.5, 2.05, 8.2, 180);
        whenSleeping(helper, source, target -> {
            helper.assertTrue(
                    !target.hadCorpseContact() && RagdollPhysicsWorld.boundEngine(target) == RagdollBackend.FROSTFLEEE,
                    "目标应为未接触的遗体。");
            var first = dropAbove(helper, target);
            helper.runAfterDelay(30, () -> {
                var impact = corpseFor(helper, first);
                helper.assertTrue(target.hadCorpseContact() && impact.hadCorpseContact(), "首次撞击应标记双方。");
                impact.discard();
                whenSleeping(helper, source, marked -> {
                    helper.assertTrue(marked == target && marked.hadCorpseContact(), "目标应保留首次接触标记。");
                    var next = dropAbove(helper, marked);
                    helper.runAfterDelay(1, () -> {
                        var fresh = corpseFor(helper, next);
                        helper.assertTrue(
                                !fresh.hadCorpseContact()
                                        && RagdollPhysicsWorld.boundEngine(fresh) == RagdollBackend.FROSTFLEEE,
                                "新遗体应尚未接触。");
                        helper.runAfterDelay(29, () -> {
                            helper.assertTrue(fresh.hadCorpseContact(), "新遗体与已标记目标相撞后应获得标记。");
                            fresh.discard();
                            marked.discard();
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    private static ForestRangerEntity dropAbove(GameTestHelper helper, RagdollCorpseEntity target) {
        Vec3 drop = helper.relativeVec(target.currentPose().root()).add(0.20, 2.5, 0.15);
        return dropRanger(helper, drop.x, drop.y, drop.z, 180);
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_impact", timeoutTicks = 240)
    public static void newCorpseMovesSleepingCorpse(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        ForestRangerEntity source = dropRanger(helper, 7.5, 2.05, 8.2, 180);
        whenSleeping(helper, source, target -> {
            helper.assertTrue(!target.hadCorpseContact(), "撞击前不得已有其他尸体接触");
            Vec3 before = target.currentPose().root();
            Vec3 drop = helper.relativeVec(before).add(0.20, 2.5, 0.15);
            ForestRangerEntity impactSource = dropRanger(helper, drop.x, drop.y, drop.z, 180);
            helper.runAfterDelay(30, () -> {
                RagdollCorpseEntity impact = corpseFor(helper, impactSource);
                helper.assertTrue(target.hadCorpseContact() && impact.hadCorpseContact(), "新尸体必须与原先休眠的尸体接触");
                double movement = target.currentPose().root().distanceTo(before);
                helper.assertTrue(!target.isRemoved() && movement >= 0.12, "撞击后 30 刻内，躯干应至少移动 0.12 格，实际：" + movement);
                helper.succeed();
                target.discard();
                impact.discard();
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_floor", timeoutTicks = 240)
    public static void sleepingCorpseFallsWhenSupportBlockIsRemoved(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        setFloor(helper, 5, Blocks.STONE);
        ForestRangerEntity source = dropRanger(helper, 7.5, 6.05, 8.2, 180);
        whenSleeping(helper, source, corpse -> {
            Vec3 before = corpse.currentPose().root();
            helper.assertTrue(
                    AABB.encapsulatingFullBlocks(
                                    helper.absolutePos(new BlockPos(4, 6, 4)),
                                    helper.absolutePos(new BlockPos(10, 6, 10)))
                            .contains(before),
                    "休眠尸体必须位于待移除的支撑平台上");
            setFloor(helper, 5, Blocks.AIR);
            helper.runAfterDelay(25, () -> {
                double fall = before.y - corpse.currentPose().root().y;
                helper.assertTrue(!corpse.isRemoved() && fall >= 0.50, "移除支撑方块后 25 刻内，躯干应至少下降 0.50 格，实际：" + fall);
                helper.succeed();
                corpse.discard();
            });
        });
    }

    private static void prepareStack(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        for (BlockPos pos : BlockPos.betweenClosed(6, 2, 6, 8, 4, 8)) {
            if (pos.getX() != 7 || pos.getZ() != 7) {
                helper.setBlock(pos, Blocks.GLASS);
            }
        }
        // 纵向支杆托住下层小腿，避免上层的重量使下层滑向侧壁并持续抖动。
        helper.setBlock(
                new BlockPos(7, 2, 7),
                Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.SOUTH));
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_expiry", timeoutTicks = 540)
    public static void sleepingUpperCorpseFallsWhenLowerCorpseExpires(GameTestHelper helper) {
        expiryOnSupport(helper, false);
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_wide_expiry", timeoutTicks = 540)
    public static void sleepingUpperCorpseFallsOnWideSupport(GameTestHelper helper) {
        expiryOnSupport(helper, true);
    }

    private static void expiryOnSupport(GameTestHelper helper, boolean wide) {
        prepareStack(helper);
        var support = new BlockPos(7, 2, 7);
        // 六层积雪的实体碰撞面高 10/16 格，与横向末地烛相同。上层仍须与支撑面相隔半格以上。
        if (wide) helper.setBlock(support, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 6));
        var absolute = helper.absolutePos(support);
        var shape = helper.getBlockState(support).getCollisionShape(helper.getLevel(), absolute);
        helper.assertTrue(shape.max(Direction.Axis.Y) == 10.0 / 16, "支面高度不符。");
        // 相反朝向的两具尸体在一格竖井内形成两层，验证期间不改变地形。
        ForestRangerEntity lowerSource = dropRanger(helper, 7.5, 2.67, 7.30, 180);
        int[] first = {-1, -1}, off = {-1, -1};
        for (int tick = 1; tick < 100; tick++) {
            int step = tick;
            helper.runAtTickTime(tick, () -> {
                var lower = corpseFor(helper, lowerSource);
                for (int i = 0; i < 2; i++) {
                    Segment shin = i == 0 ? Segment.LEFT_SHIN : Segment.RIGHT_SHIN;
                    if (first[i] == -1 && RagdollPhysicsWorld.touchesBlock(lower, shin, absolute)) first[i] = step;
                    // 小腿滑出顶面后仍可能接触支杆侧面，不能把侧面接触记作未滑出。
                    if (first[i] >= 0
                            && off[i] < 0
                            && lower.collisionShapes()
                                            .get(lower.skeleton().index(shin))
                                            .bounds()
                                            .minY
                                    < absolute.getY() + 0.60) {
                        off[i] = step;
                    }
                }
            });
        }
        helper.runAtTickTime(100, () -> {
            var lower = corpseFor(helper, lowerSource);
            DawnDuskTerminal.LOGGER.info(
                    "RIG_SHAFT engine={} wide={} contact={}/{} slip={}/{} lower={} bounds={} sleeping={}",
                    RagdollTestEngine.requireBound(helper, lower).id(),
                    wide,
                    first[0],
                    first[1],
                    off[0],
                    off[1],
                    helper.relativeVec(lower.currentPose().root()),
                    RagdollPhysicsWorld.physicsBounds(lower),
                    RagdollPhysicsWorld.isSleeping(lower));
            ForestRangerEntity upperSource = dropRanger(helper, 7.5, 3.60, 7.50, 0);
            helper.runAfterDelay(
                    1,
                    () -> DawnDuskTerminal.LOGGER.info(
                            "RIG_SHAFT upper={}",
                            helper.relativeVec(
                                    corpseFor(helper, upperSource).currentPose().root())));
            helper.runAtTickTime(
                    RagdollCorpseEntity.LIFE_TICKS - 20,
                    () -> verifyExpiry(helper, corpseFor(helper, lowerSource), corpseFor(helper, upperSource)));
        });
    }

    private static void verifyExpiry(GameTestHelper helper, RagdollCorpseEntity lower, RagdollCorpseEntity upper) {
        Vec3 before = upper.currentPose().root();
        // 死亡事件在第 0 刻发出，下层尸体在第 1 刻进入物理世界。
        int expiryTick = RagdollCorpseEntity.LIFE_TICKS + 1;
        // 逐刻确认两具尸体的所有刚体均休眠，不能只检查等待窗口的两端。
        assertSleepingStack(helper, lower, upper, before);
        for (long tick = helper.getTick() + 1; tick < expiryTick; tick++) {
            helper.runAtTickTime(tick, () -> assertSleepingStack(helper, lower, upper, before));
        }
        helper.runAtTickTime(expiryTick, () -> {
            helper.assertTrue(lower.isRemoved(), "下层尸体应在自然寿命满 500 刻时移除");
            helper.assertTrue(!upper.isRemoved(), "下层尸体到期时，上层尸体应继续存留");
        });
        helper.runAtTickTime(expiryTick + 25, () -> {
            helper.assertTrue(!upper.isRemoved(), "下层尸体到期后，上层尸体应继续存留");
            double fall = before.y - upper.currentPose().root().y;
            DawnDuskTerminal.LOGGER.info("RIG_SHAFT expiryDrop={}", fall);
            helper.assertTrue(fall >= 0.50, "下层尸体到期后 25 刻内，上层躯干应至少下降 0.50 格，实际：" + fall);
            helper.succeed();
            upper.discard();
        });
    }

    private static void assertSleepingStack(
            GameTestHelper helper, RagdollCorpseEntity lower, RagdollCorpseEntity upper, Vec3 before) {
        helper.assertTrue(
                !lower.isRemoved() && helper.getLevel().isPositionEntityTicking(lower.blockPosition()),
                "自然到期前，下层尸体仍应存在于实体刻范围内");
        helper.assertTrue(
                RagdollPhysicsWorld.isSleeping(lower) && RagdollPhysicsWorld.isSleeping(upper),
                "下层到期前至少 20 刻，两具尸体的所有刚体均应持续处于物理休眠");
        helper.assertTrue(before.distanceTo(upper.currentPose().root()) <= 0.03, "下层到期前，上层躯干不应发生可测位移");
        helper.assertTrue(
                lower.hadCorpseContact()
                        && upper.hadCorpseContact()
                        && upper.currentPose().root().y - lower.currentPose().root().y >= 0.50,
                "两具尸体必须已接触，且上层躯干应位于下层躯干上方至少 0.50 格：" + lower.currentPose().root() + "，"
                        + upper.currentPose().root() + "，接触：" + upper.hadCorpseContact());
        assertUpperCannotRestOnTerrain(helper, upper);
    }

    private static void assertUpperCannotRestOnTerrain(GameTestHelper helper, RagdollCorpseEntity upper) {
        AABB shaft = AABB.encapsulatingFullBlocks(
                helper.absolutePos(new BlockPos(7, 2, 7)), helper.absolutePos(new BlockPos(7, 4, 7)));
        AABB bounds = RagdollPhysicsWorld.physicsBounds(upper);
        double margin = 0.02;
        double rodTop = shaft.minY + 10.0 / 16;
        helper.assertTrue(
                bounds.minY > rodTop + 0.50 && bounds.maxY < shaft.maxY - margin,
                "上层尸体不得接触支杆、井底或井口的水平面：" + bounds + "，井：" + shaft);
        // 接触摩擦系数小于 1；单侧或相邻的竖壁不能独自提供水平平衡与竖向支撑。
        helper.assertTrue(
                (bounds.minX > shaft.minX + margin || bounds.maxX < shaft.maxX - margin)
                        && (bounds.minZ > shaft.minZ + margin || bounds.maxZ < shaft.maxZ - margin),
                "上层尸体不得被相对的井壁夹持");
    }

    private static void whenSleeping(
            GameTestHelper helper, ForestRangerEntity source, Consumer<RagdollCorpseEntity> stimulus) {
        whenSleeping(helper, source, RagdollBackend.FROSTFLEEE, stimulus);
    }

    private static void whenSleeping(
            GameTestHelper helper,
            ForestRangerEntity source,
            RagdollBackend expected,
            Consumer<RagdollCorpseEntity> stimulus) {
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(
                        RagdollPhysicsWorld.isSleeping(corpseFor(helper, source, expected)), "施加刺激前必须等待整具尸体进入物理休眠"))
                .thenExecute(() -> stimulus.accept(corpseFor(helper, source, expected)));
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_push", timeoutTicks = 455)
    public static void movingPlayerPushesSleepingCorpse(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        var source = dropRanger(helper, 7.5, 2.05, 8.2, 180);
        whenSleeping(helper, source, corpse -> {
            var level = helper.getLevel();
            Vec3 root = corpse.currentPose().root();
            Vec3 start = new Vec3(
                    root.x - 1.5, helper.absolutePos(new BlockPos(0, 2, 0)).getY(), root.z);
            var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "push-test"));
            player.setPos(start);
            level.addNewPlayer(player);
            var spectator = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "push-observer")) {
                @Override
                public boolean isSpectator() {
                    return true;
                }
            };
            spectator.setPos(start);
            level.addNewPlayer(spectator);
            // 先跨越大段距离进入尸体内部并停留，再返回起点。旁观者同时穿过尸体。
            helper.runAfterDelay(2, () -> player.setPos(start.add(1.5, 0, 0)));
            helper.runAfterDelay(9, () -> player.setPos(start));
            boolean[] disturbed = {false};
            for (int i = 1; i <= 9; i++) {
                int step = i;
                helper.runAfterDelay(i + 1, () -> disturbed[0] |= !RagdollPhysicsWorld.isSleeping(corpse));
                helper.runAfterDelay(i, () -> spectator.setPos(start.add(0.2 * step, 0, 0)));
                helper.runAfterDelay(i + 11, () -> player.move(MoverType.SELF, new Vec3(0.2, 0, 0)));
            }
            helper.runAfterDelay(11, () -> level.removePlayerImmediately(spectator, Entity.RemovalReason.DISCARDED));
            helper.runAfterDelay(26, () -> {
                level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                helper.assertTrue(!disturbed[0], "瞬移、静止和旁观者不得唤醒尸体");
                helper.assertTrue(corpse.currentPose().root().x > root.x + 0.15, "玩家未能推动休眠尸体");
                double travel = player.getX() - start.x;
                helper.assertTrue(travel > 1.1 && travel < 1.78, "玩家应受阻但仍能通过：" + travel);
                helper.runAfterDelay(220, () -> {
                    helper.assertTrue(RagdollPhysicsWorld.isSleeping(corpse), "玩家离开后尸体应重新休眠");
                    corpse.discard();
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_push", timeoutTicks = 455)
    public static void mobPushesAndSettles(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        var source = dropRanger(helper, 7.5, 2.05, 8.2, 180);
        whenSleeping(helper, source, corpse -> {
            Vec3 root = corpse.currentPose().root();
            var pig = helper.spawn(EntityType.PIG, new Vec3(6, 2, 8));
            pig.setNoAi(true);
            pig.setPos(root.x - 1.5, helper.absolutePos(new BlockPos(0, 2, 0)).getY(), root.z);
            double start = pig.getX();
            for (int tick = 1; tick <= 10; tick++) {
                helper.runAfterDelay(tick, () -> pig.move(MoverType.SELF, new Vec3(0.2, 0, 0)));
            }
            helper.runAfterDelay(15, () -> {
                double travel = pig.getX() - start;
                pig.discard();
                helper.assertTrue(travel > 1.2 && travel < 1.98, "生物应受阻但不能被困：" + travel);
                helper.assertTrue(corpse.currentPose().root().x > root.x + 0.10, "生物未能推动尸体");
                helper.runAfterDelay(220, () -> {
                    helper.assertTrue(RagdollPhysicsWorld.isSleeping(corpse), "生物离开后尸体应恢复休眠");
                    corpse.discard();
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_push", timeoutTicks = 455)
    public static void resistanceFollowsContactWeight(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        var source = dropRanger(helper, 7.5, 2.05, 8.2, 180);
        whenSleeping(helper, source, corpse -> {
            var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "push-weight"));
            Vec3 root = corpse.currentPose().root();
            double floor = helper.absolutePos(new BlockPos(0, 2, 0)).getY();
            player.setPos(root.x - 0.44, floor, root.z);
            double resisted = RagdollCorpseEntity.resist(player, new Vec3(0.20, 0, 0)).x / 0.20;
            helper.assertTrue(resisted > 0.6 && resisted < 0.75, "森林游侠接触段的减速系数异常：" + resisted);
            Vec3 retreat = new Vec3(-0.20, 0.1, 0);
            helper.assertTrue(RagdollCorpseEntity.resist(player, retreat).equals(retreat), "离开接触面时不应受到牵引");
            var pose = corpse.currentPose();
            AABB torso = RagdollCorpseEntity.partBound(pose, 0);
            double centerY = pose.root().y + pose.parts().get(0).y();
            player.setPos(root.x - 0.1, centerY + (torso.maxY - centerY) * 0.5, root.z);
            helper.assertTrue(player.getBoundingBox().minY > centerY, "测试必须先站到该段质心上方");
            Vec3 topMove = new Vec3(0.20, 0, 0);
            Vec3 top = RagdollCorpseEntity.resist(player, topMove);
            helper.assertTrue(top.equals(topMove), "站在尸体上方不应减速：" + top);
            corpse.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_push", timeoutTicks = 520)
    public static void sustainedCornerPressureRemainsBounded(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        for (BlockPos pos : BlockPos.betweenClosed(5, 2, 5, 9, 4, 9)) {
            if (pos.getX() == 9 || pos.getZ() == 9) helper.setBlock(pos, Blocks.STONE);
        }
        var source = dropRanger(helper, 8.1, 2.05, 8.2, 180);
        var level = helper.getLevel();
        var corner = helper.absolutePos(new BlockPos(9, 2, 9));
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "push-corner"));
        player.setPos(corner.getX() - 2.2, corner.getY(), corner.getZ() - 2.2);
        // 全部步骤预先排好，不使用无界等待序列，超时以断言文本给出。
        int waitTicks = 200;
        int pushTicks = 60;
        int recoverTicks = 200;
        int pushAt = waitTicks + 1;
        int recoverAt = pushAt + pushTicks;
        int doneAt = recoverAt + recoverTicks + 1;
        double[] peak = {Double.NEGATIVE_INFINITY};
        boolean[] hit = {false};
        boolean[] pushing = {false};
        for (int tick = 1; tick <= waitTicks; tick++) {
            helper.runAtTickTime(tick, () -> {
                if (RagdollPhysicsWorld.isSleeping(corpseFor(helper, source))) pushing[0] = true;
            });
        }
        helper.runAtTickTime(pushAt, () -> {
            helper.assertTrue(RagdollPhysicsWorld.isSleeping(corpseFor(helper, source)), "施加推压前必须等待整具尸体进入物理休眠");
            level.addNewPlayer(player);
        });
        for (int tick = pushAt + 1; tick <= recoverAt; tick++) {
            helper.runAtTickTime(tick, () -> {
                player.move(MoverType.SELF, new Vec3(0.14, 0, 0.14));
                var bounds = RagdollPhysicsWorld.physicsBounds(corpseFor(helper, source));
                peak[0] = Math.max(peak[0], Math.max(bounds.maxX - corner.getX(), bounds.maxZ - corner.getZ()));
                hit[0] |= !RagdollPhysicsWorld.isSleeping(corpseFor(helper, source));
            });
        }
        helper.runAtTickTime(recoverAt, () -> level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED));
        for (int tick = recoverAt + 1; tick <= recoverAt + recoverTicks; tick++) {
            helper.runAtTickTime(tick, () -> {
                if (!RagdollPhysicsWorld.isSleeping(corpseFor(helper, source))) pushing[0] = false;
            });
        }
        helper.runAtTickTime(doneAt, () -> {
            boolean slept = RagdollPhysicsWorld.isSleeping(corpseFor(helper, source));
            helper.assertTrue(pushing[0] || hit[0], "推压期间尸体必须被唤醒");
            helper.assertTrue(hit[0] && peak[0] < 0.04, "墙角持续推动应有接触且不得穿墙：" + peak[0]);
            helper.assertTrue(slept, "推压结束后 " + recoverTicks + " 刻内尸体应恢复休眠");
            corpseFor(helper, source).discard();
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_push", timeoutTicks = 455)
    public static void sprintingPlayersCannotPushThroughWall(GameTestHelper helper) {
        sprintingPlayers(helper, RagdollBackend.FROSTFLEEE, helper::succeed);
    }

    static void sprintingPlayers(GameTestHelper helper, RagdollBackend expected, Runnable done) {
        setFloor(helper, 1, Blocks.STONE);
        for (BlockPos pos : BlockPos.betweenClosed(9, 2, 4, 9, 4, 10)) helper.setBlock(pos, Blocks.STONE);
        var source = dropRanger(helper, 8.1, 2.05, 8.2, 180);
        whenSleeping(helper, source, expected, corpse -> {
            var level = helper.getLevel();
            Vec3 root = corpse.currentPose().root();
            double wall = helper.absolutePos(new BlockPos(9, 2, 0)).getX();
            double floor = helper.absolutePos(new BlockPos(0, 2, 0)).getY();
            var players = List.of(
                    new FakePlayer(level, new GameProfile(UUID.randomUUID(), "push-left")),
                    new FakePlayer(level, new GameProfile(UUID.randomUUID(), "push-right")));
            for (int i = 0; i < players.size(); i++) {
                var player = players.get(i);
                Vec3 start = new Vec3(wall - 3.36, floor, root.z + (i == 0 ? -0.31 : 0.31));
                player.setPos(start);
                level.addNewPlayer(player);
                for (int step = 1; step <= 10; step++) {
                    Vec3 next = start.add(0.30 * step, 0, 0);
                    helper.runAfterDelay(step, () -> player.setPos(next));
                }
            }
            double[] peak = {Double.NEGATIVE_INFINITY};
            double[] peakRoot = {root.x};
            for (int tick = 1; tick <= 25; tick++) {
                helper.runAfterDelay(tick, () -> {
                    peak[0] = Math.max(peak[0], RagdollPhysicsWorld.physicsBounds(corpse).maxX);
                    peakRoot[0] = Math.max(peakRoot[0], corpse.currentPose().root().x);
                });
            }
            helper.runAfterDelay(26, () -> {
                for (var player : players) level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                // 强推后遗体可在离开玩家后回弹，故按峰值位移判定。
                helper.assertTrue(peakRoot[0] > root.x + 0.15, "疾跑未推动尸体，峰值位移：" + (peakRoot[0] - root.x));
                helper.assertTrue(peak[0] >= wall && peak[0] < wall + 0.04, "应触及墙面且不得穿墙：" + (peak[0] - wall));
                helper.runAfterDelay(200, () -> {
                    helper.assertTrue(RagdollPhysicsWorld.isSleeping(corpse), "多人离开后尸体应重新休眠");
                    corpse.discard();
                    done.run();
                });
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_insert", timeoutTicks = 260)
    public static void newTerrainLiftsSleepingCorpse(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        ForestRangerEntity source = dropRanger(helper, 7.5, 2.05, 8.2, 180);
        whenSleeping(helper, source, corpse -> {
            double y = corpse.currentPose().root().y;
            setFloor(helper, 2, Blocks.STONE_SLAB);
            helper.runAfterDelay(25, () -> {
                double rise = corpse.currentPose().root().y - y;
                double depth = RagdollPhysicsWorld.maxOverlap(corpse, false);
                helper.assertTrue(depth < 0.04, "半砖残余穿透过深：" + depth);
                helper.assertTrue(!corpse.isRemoved() && rise >= 0.35, "新增半砖后躯干应上升至少 0.35 格，实际：" + rise);
                helper.succeed();
                corpse.discard();
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_mob", timeoutTicks = 240)
    public static void movingCorpsePushesMobOnlyOnContact(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        var source = spawnRanger(helper, 6.5, 2.05, 7.5, ForestRangerEntity.Appearance.FOREST_RANGER);
        source.setYBodyRot(180);
        source.setNoAi(false);
        source.setDeltaMovement(0.25, 0, 0);
        killRanger(helper, source);
        helper.startSequence().thenExecuteAfter(2, () -> {
            // 排除仍在播放死亡动画的原实体产生的原版推挤。
            var corpse = corpseFor(helper, source);
            source.discard();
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
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_idle", timeoutTicks = 455)
    public static void slowPushPublishesFinalSleepingPose(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        var source = dropRanger(helper, 7.5, 2.05, 8.2, 180);
        whenSleeping(helper, source, corpse -> {
            var level = helper.getLevel();
            var initial = corpse.currentPose();
            helper.assertTrue(initial.still(), "首次休眠时应立即发布静止姿态");
            var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "push-slow"));
            double floor = helper.absolutePos(new BlockPos(0, 2, 0)).getY();
            player.setPos(initial.root().x - 0.9, floor, initial.root().z);
            level.addNewPlayer(player);
            for (int tick = 1; tick <= 50; tick++) {
                helper.runAfterDelay(tick, () -> player.move(MoverType.SELF, new Vec3(0.02, 0, 0)));
            }
            helper.runAfterDelay(51, () -> {
                level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                whenSleeping(helper, source, settled -> {
                    var pose = settled.currentPose();
                    DawnDuskTerminal.LOGGER.info(
                            "RIG_SLOW still={} initial={} player={} motion={}",
                            pose.still(),
                            helper.relativeVec(initial.root()),
                            helper.relativeVec(player.position()),
                            pose.root().subtract(initial.root()));
                    helper.assertTrue(pose.still() && pose.root().x > initial.root().x, "轻推后再次休眠时应同步实际位移");
                    helper.runAfterDelay(25, () -> {
                        helper.assertTrue(settled.currentPose() == pose, "持续休眠时不得重复更新姿态");
                        settled.discard();
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_idle", timeoutTicks = 520)
    public static void sleepingCorpsePublishesAndExpires(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        ForestRangerEntity source = dropRanger(helper, 7.5, 2.05, 8.2, 180);
        helper.runAtTickTime(300, () -> {
            RagdollCorpseEntity corpse = corpseFor(helper, source);
            helper.assertTrue(RagdollPhysicsWorld.isSleeping(corpse), "尸体应已进入物理休眠");
            RagdollCorpseEntity late = RangerCorpse.TYPE.get().create(helper.getLevel());
            helper.assertTrue(late != null, "尸体类型应可按注册工厂构造");
            late.getEntityData().assignValues(corpse.getEntityData().getNonDefaultValues());
            helper.assertTrue(
                    corpse.currentPose().still() && corpse.currentPose().equals(late.interpolatedPose(0)),
                    "休眠后应发布静止姿态，迟到观察者应直接恢复该姿态");
            helper.runAtTickTime(
                    500,
                    () -> helper.assertTrue(
                            !corpse.isRemoved() && RagdollPhysicsWorld.isSleeping(corpse), "寿命届满前尸体应仍在休眠"));
            helper.runAtTickTime(501, () -> {
                helper.assertTrue(corpse.isRemoved(), "全程静止的尸体应在寿命满 500 刻时移除");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "escape_side", timeoutTicks = 260)
    public static void sideInsertion(GameTestHelper helper) {
        checkWall(helper, false);
    }

    @GameTest(template = "ddt_empty", batch = "escape_roof", timeoutTicks = 260)
    public static void lowCeiling(GameTestHelper helper) {
        checkWall(helper, true);
    }

    private static void checkWall(GameTestHelper helper, boolean roof) {
        setFloor(helper, 1, Blocks.STONE);
        ForestRangerEntity source = dropRanger(helper, 7.25, 2.05, 8.2, 180);
        whenSleeping(helper, source, corpse -> {
            Vec3 before = corpse.currentPose().root();
            if (roof) {
                for (BlockPos p : BlockPos.betweenClosed(4, 3, 4, 10, 3, 10)) {
                    helper.setBlock(
                            p,
                            Blocks.STONE_SLAB
                                    .defaultBlockState()
                                    .setValue(
                                            net.minecraft.world.level.block.SlabBlock.TYPE,
                                            net.minecraft.world.level.block.state.properties.SlabType.TOP));
                }
            }
            for (int z = 4; z <= 10; z++) helper.setBlock(new BlockPos(7, 2, z), Blocks.STONE);
            helper.runAfterDelay(25, () -> {
                Vec3 after = corpse.currentPose().root();
                helper.assertTrue(
                        !corpse.isRemoved() && before.x - after.x > 0.25 && after.y - before.y < 0.35,
                        "新增侧墙后应向较近的空侧脱离：" + after.subtract(before));
                helper.assertTrue(RagdollPhysicsWorld.maxOverlap(corpse, false) < 0.04, "不得穿透地形或顶板");
                if (roof)
                    helper.assertTrue(
                            RagdollPhysicsWorld.physicsBounds(corpse).maxY
                                    < helper.absolutePos(new BlockPos(7, 3, 7)).getY() + 0.54,
                            "不得越过顶板");
                helper.succeed();
                corpse.discard();
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "escape_closed", timeoutTicks = 260)
    public static void closedSpace(GameTestHelper helper) {
        setFloor(helper, 1, Blocks.STONE);
        ForestRangerEntity source = dropRanger(helper, 7.5, 2.05, 8.2, 180);
        whenSleeping(helper, source, corpse -> {
            Vec3 before = corpse.currentPose().root();
            for (int y = 2; y <= 4; y++) setFloor(helper, y, Blocks.STONE);
            for (long tick = helper.getTick() + 1; tick <= helper.getTick() + 25; tick++) {
                helper.runAtTickTime(
                        tick,
                        () -> helper.assertTrue(
                                !corpse.isRemoved()
                                        && corpse.currentPose().root().distanceTo(before) < 1.25,
                                "封闭空间内不得删除或弹飞尸体"));
            }
            helper.runAfterDelay(26, () -> {
                helper.succeed();
                corpse.discard();
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "escape_stack", timeoutTicks = 510)
    public static void stackedInsertion(GameTestHelper helper) {
        stackWindow(helper, 470, 25);
    }

    @GameTest(template = "ddt_empty", batch = "escape_long", timeoutTicks = 510)
    public static void stackedInsertionLong(GameTestHelper helper) {
        stackWindow(helper, 400, 90);
    }

    private static void stackWindow(GameTestHelper helper, int insert, int window) {
        prepareStack(helper);
        ForestRangerEntity a = dropRanger(helper, 7.5, 2.67, 7.30, 180);
        ForestRangerEntity[] b = new ForestRangerEntity[1];
        RagdollCorpseEntity[] pair = new RagdollCorpseEntity[2];
        Vec3[] roots = new Vec3[2];
        helper.runAtTickTime(100, () -> b[0] = dropRanger(helper, 7.5, 3.60, 7.50, 0));
        helper.runAtTickTime(insert, () -> {
            pair[0] = corpseFor(helper, a);
            pair[1] = corpseFor(helper, b[0]);
            for (int i = 0; i < 2; i++) roots[i] = pair[i].currentPose().root();
            assertSleepingStack(helper, pair[0], pair[1], roots[1]);
            helper.setBlock(new BlockPos(7, 2, 7), Blocks.STONE);
        });
        for (int i = 1; i <= window; i++) {
            int age = i;
            helper.runAtTickTime(insert + age, () -> {
                RagdollCorpseEntity lower = pair[0], upper = pair[1];
                helper.assertTrue(!lower.isRemoved() && !upper.isRemoved(), "不得提前移除堆叠尸体");
                double inter = RagdollPhysicsWorld.maxOverlap(lower, true);
                double low = RagdollPhysicsWorld.maxOverlap(lower, false);
                double high = RagdollPhysicsWorld.maxOverlap(upper, false);
                boolean sleeping = RagdollPhysicsWorld.isSleeping(lower) && RagdollPhysicsWorld.isSleeping(upper);
                helper.assertTrue(inter < 0.04, "新增支撑不得引起尸体间深度重叠，实际：" + inter);
                if (age >= 25) helper.assertTrue(low < 0.04 && high < 0.04, "地形穿透超限：" + low + "、" + high);
                for (int j = 0; j < 2; j++) {
                    helper.assertTrue(pair[j].currentPose().root().distanceTo(roots[j]) < 1.25, "堆叠尸体不得异常弹飞");
                }
                if (age == 90) helper.assertTrue(sleeping, "双具脱离后应在 90 刻内恢复休眠");
            });
        }
        helper.runAtTickTime(insert + window + 1, () -> {
            helper.succeed();
            for (RagdollCorpseEntity corpse : pair) corpse.discard();
        });
    }

    private static void setFloor(GameTestHelper helper, int y, Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(4, y, 4, 10, y, 10)) {
            helper.setBlock(pos, block);
        }
    }

    private static ForestRangerEntity dropRanger(GameTestHelper helper, double x, double y, double z, float yaw) {
        ForestRangerEntity ranger = spawnRanger(helper, x, y, z, ForestRangerEntity.Appearance.FOREST_RANGER);
        ranger.setYBodyRot(yaw);
        killRanger(helper, ranger);
        return ranger;
    }

    private static ForestRangerEntity killRanger(
            GameTestHelper helper, double x, double y, double z, ForestRangerEntity.Appearance appearance) {
        ForestRangerEntity ranger = spawnRanger(helper, x, y, z, appearance);
        killRanger(helper, ranger);
        return ranger;
    }

    private static ForestRangerEntity spawnRanger(
            GameTestHelper helper, double x, double y, double z, ForestRangerEntity.Appearance appearance) {
        ForestRangerEntity ranger = helper.spawn(ForestRanger.FOREST_RANGER.get(), new Vec3(x, y, z));
        ranger.setNoAi(true);
        ranger.setAppearance(appearance);
        return ranger;
    }

    private static void killRanger(GameTestHelper helper, ForestRangerEntity ranger) {
        ranger.hurt(helper.getLevel().damageSources().genericKill(), 1000);
        helper.assertTrue(ranger.isDeadOrDying(), "森林游侠死亡未生效");
    }

    private static RagdollCorpseEntity corpseFor(GameTestHelper helper, ForestRangerEntity source) {
        return corpseFor(helper, source, RagdollBackend.FROSTFLEEE);
    }

    private static RagdollCorpseEntity corpseFor(
            GameTestHelper helper, ForestRangerEntity source, RagdollBackend expected) {
        List<RagdollCorpseEntity> matches = corpsesFor(helper, source);
        helper.assertTrue(matches.size() == 1, "每次死亡应只生成一具尸体，实际数量：" + matches.size());
        RagdollTestEngine.requireBound(helper, matches.getFirst(), expected);
        return matches.getFirst();
    }

    private static List<RagdollCorpseEntity> corpsesFor(GameTestHelper helper, ForestRangerEntity source) {
        AABB area = AABB.ofSize(helper.absoluteVec(new Vec3(7, 4, 7)), 16, 16, 16);
        return helper.getLevel()
                .getEntitiesOfClass(
                        RagdollCorpseEntity.class,
                        area,
                        corpse -> corpse.currentPose() != null
                                && corpse.currentPose().source().equals(source.getUUID()));
    }
}
