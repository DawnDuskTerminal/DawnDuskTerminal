package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.content.GhastElite;
import com.dawnduskterminal.modules.creature.content.Strings;
import com.dawnduskterminal.modules.creature.content.VirtualImage;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@GameTestHolder("dawnduskterminaljoltrigs")
@PrefixGameTestTemplate(false)
public final class JoltSkeletonTests {
    @GameTest(template = "ddt_empty", batch = "jolt_marked_target", timeoutTicks = 480)
    public static void freshCorpseHitsMarkedTarget(GameTestHelper helper) {
        RangerCorpseTests.checkMarkedTarget(helper);
    }

    @GameTest(template = "ddt_empty", batch = "virtual_image", timeoutTicks = 480)
    public static void virtualImageFallsAndWakes(GameTestHelper helper) {
        var source = helper.spawn(VirtualImage.VIRTUAL_IMAGE.get(), new Vec3(7.5, 9, 7.5));
        source.setSizeScale(1.13f);
        fall(helper, source, RagdollSkeleton.VIRTUAL_IMAGE, 1.13f);
    }

    @GameTest(template = "ddt_empty", batch = "virtual_motion", timeoutTicks = 60)
    public static void virtualImageKeepsLegMotion(GameTestHelper helper) {
        var image = helper.spawn(VirtualImage.VIRTUAL_IMAGE.get(), new Vec3(7.5, 9, 7.5));
        image.setNoGravity(true);
        image.setNoAi(false);
        image.setSizeScale(1);
        helper.runAtTickTime(4, () -> {
            image.move(MoverType.SELF, new Vec3(0.15, 0, 0));
            image.hurt(helper.getLevel().damageSources().genericKill(), 1000);
        });
        helper.runAtTickTime(5, () -> {
            var area = AABB.ofSize(helper.absoluteVec(new Vec3(8, 8, 8)), 16, 16, 16);
            var matches = helper.getLevel()
                    .getEntitiesOfClass(
                            RagdollCorpseEntity.class,
                            area,
                            c -> c.currentPose() != null
                                    && c.currentPose().source().equals(image.getUUID()));
            helper.assertTrue(matches.size() == 1, "虚像死亡未生成唯一尸体。");
            var body = matches.getFirst();
            var first = body.currentPose();
            helper.assertTrue(
                    pitch(first, Segment.LEFT_THIGH) > 0 && pitch(first, Segment.RIGHT_THIGH) < 0,
                    "虚像首帧未保留步态。" + pitch(first, Segment.LEFT_THIGH));
            helper.runAfterDelay(RagdollCorpseEntity.SNAPSHOT_INTERVAL, () -> {
                var next = body.currentPose();
                float left = pitch(next, Segment.LEFT_THIGH) - pitch(first, Segment.LEFT_THIGH);
                float right = pitch(next, Segment.RIGHT_THIGH) - pitch(first, Segment.RIGHT_THIGH);
                helper.assertTrue(left < -0.06 && right > 0.06, "虚像未保留摆腿惯性：" + left + " / " + right);
                DawnDuskTerminal.LOGGER.info("JOLT_MOTION virtual_image left={} right={}", left, right);
                body.discard();
                helper.succeed();
            });
        });
    }

    private static float pitch(RagdollCorpseEntity.Frame frame, Segment part) {
        return new Quaternionf(frame.part(Segment.TORSO).rotation())
                .invert()
                .mul(frame.part(part).rotation())
                .getEulerAnglesXYZ(new Vector3f())
                .x;
    }

    @GameTest(template = "ddt_empty", batch = "small_ring", timeoutTicks = 480)
    public static void smallRingFallsAndWakes(GameTestHelper helper) {
        var source = helper.spawn(Strings.STRING.get(), new Vec3(7.5, 9, 7.5));
        source.setVariant(false, 0.87f);
        fall(helper, source, RagdollSkeleton.STRING_SMALL, 0.87f);
    }

    @GameTest(template = "ddt_empty", batch = "large_ring", timeoutTicks = 480)
    public static void largeRingFallsAndWakes(GameTestHelper helper) {
        var source = helper.spawn(Strings.STRING.get(), new Vec3(7.5, 9, 7.5));
        source.setVariant(true, 1.11f);
        fall(helper, source, RagdollSkeleton.STRING_LARGE, 1.11f);
    }

    @GameTest(template = "ddt_empty", batch = "ring_command", timeoutTicks = 80)
    public static void ringCommandKeepsVariant(GameTestHelper helper) {
        String prefix = "corpse spawn dawnduskterminal:";
        helper.assertTrue(JoltRangerTests.command(helper, prefix + "virtual_image 1 large") == 0, "非弦实体不得接受大型参数。");
        helper.assertTrue(JoltRangerTests.command(helper, prefix + "string 1") == 1, "小型弦未入队。");
        helper.runAfterDelay(
                12,
                () -> helper.assertTrue(JoltRangerTests.command(helper, prefix + "string 1 large") == 1, "大型弦未入队。"));
        helper.runAfterDelay(16, () -> {
            var area = AABB.ofSize(helper.absoluteVec(new Vec3(8, 9, 8)), 20, 32, 20);
            var corpses = helper.getLevel().getEntitiesOfClass(RagdollCorpseEntity.class, area);
            var sizes = corpses.stream()
                    .map(c -> c.currentPose().parts().size())
                    .sorted()
                    .toList();
            helper.assertTrue(sizes.equals(java.util.List.of(8, 12)), "指令投放的分段数量不符：" + sizes);
            corpses.forEach(RagdollCorpseEntity::discard);
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_large", batch = "jolt_support", timeoutTicks = 490)
    public static void standingMobLoadsAndReleasesSleepingBody(GameTestHelper helper) {
        var corpse = dropElite(helper, false);
        helper.startSequence().thenIdle(80).thenExecute(() -> {
            var body = corpse.get();
            helper.assertTrue(RagdollPhysicsWorld.isSleeping(body), "生物着地前，下方尸体应已休眠。");
            var top = RagdollPhysicsWorld.physicsBounds(body).maxY;
            var source = helper.spawn(
                    EntityType.COW,
                    helper.relativeVec(body.currentPose().root()).add(0, 4.05, 0));
            source.setNoAi(true);
            source.setDeltaMovement(Vec3.ZERO);
            boolean[] loaded = {false}, released = {false};
            double[] response = {0};
            long[] off = {-1};
            helper.onEachTick(() -> {
                long tick = helper.getTick();
                var bounds = RagdollPhysicsWorld.physicsBounds(body);
                if (off[0] == -1) {
                    // 禁用自主寻路后，牛不会自行执行重力试移。沿用原版移动与碰撞路径取得接地状态。
                    source.move(MoverType.SELF, new Vec3(0, -0.08, 0));
                    helper.assertTrue(tick <= 280, "生物站立期间，尸体未恢复休眠。");
                    if (!source.onGround()) return;
                    helper.assertTrue(
                            Math.abs(source.getY() - bounds.maxY) < 0.04,
                            "牛未站在躯干上方。" + source.getY() + " / " + bounds.maxY);
                    helper.assertTrue(
                            !helper.getLevel()
                                    .getBlockCollisions(
                                            source, source.getBoundingBox().move(0, -0.01, 0))
                                    .iterator()
                                    .hasNext(),
                            "牛由地形支撑。");
                    response[0] = Math.max(response[0], Math.abs(top - bounds.maxY));
                    if (!RagdollPhysicsWorld.isSleeping(body)) loaded[0] = true;
                    else if (loaded[0]) {
                        helper.assertTrue(response[0] > 1e-6, "载荷未产生物理位移。");
                        off[0] = tick;
                        source.discard();
                    }
                } else {
                    helper.assertTrue(tick - off[0] <= 200, "生物撤离后，尸体未恢复休眠。");
                    if (!RagdollPhysicsWorld.isSleeping(body)) released[0] = true;
                    else if (released[0]) {
                        DawnDuskTerminal.LOGGER.info(
                                "JOLT_SUPPORT response={} release={} resleep={}", response[0], off[0], tick);
                        body.discard();
                        helper.succeed();
                    }
                }
            });
        });
    }

    @GameTest(template = "ddt_large", batch = "jolt_steps", timeoutTicks = 300)
    public static void eliteLandsAcrossContinuousSteps(GameTestHelper helper) {
        var corpse = dropElite(helper, true);
        long[] first = {-1};
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            var body = corpse.get();
            int base = helper.absolutePos(new BlockPos(16, 2, 16)).getY();
            helper.onEachTick(() -> {
                double depth = RagdollPhysicsWorld.maxOverlap(body, false);
                if (first[0] < 0 && depth > 0) first[0] = helper.getTick();
                if (first[0] < 0) return;
                helper.assertTrue(helper.getTick() - first[0] <= 200, "连续台阶首次接触后未恢复休眠。");
                if (!RagdollPhysicsWorld.isSleeping(body)) return;
                var box = RagdollPhysicsWorld.physicsBounds(body);
                helper.assertTrue(
                        depth > 0 && depth < 0.04 && box.minY >= base - 0.04,
                        "连续台阶支撑或穿透异常：" + depth + "，边界：" + box + "，地面：" + base);
                DawnDuskTerminal.LOGGER.info(
                        "JOLT_STEPS contact={} sleep={} depth={}", first[0], helper.getTick(), depth);
                body.discard();
                helper.succeed();
            });
        });
    }

    private static java.util.function.Supplier<RagdollCorpseEntity> dropElite(GameTestHelper helper, boolean stairs) {
        // 连续台阶须覆盖整个模板，避免边缘两格的空沟成为额外落差。
        int start = stairs ? 0 : 2, end = stairs ? 31 : 30;
        for (BlockPos p : BlockPos.betweenClosed(start, 1, start, end, 1, end)) {
            helper.setBlock(p, Blocks.STONE);
            if (stairs && p.getX() >= 15) helper.setBlock(p.above(), Blocks.STONE);
            if (stairs && p.getX() >= 18) helper.setBlock(p.above(2), Blocks.STONE);
        }
        var elite = helper.spawn(GhastElite.GHAST_ELITE.get(), new Vec3(16, 20, 16));
        elite.setNoAi(true);
        elite.yBodyRot = elite.yBodyRotO = 0;
        elite.hurt(helper.getLevel().damageSources().genericKill(), 1000);
        elite.setDeltaMovement(Vec3.ZERO);
        return () -> {
            var area = AABB.ofSize(helper.absoluteVec(new Vec3(16, 16, 16)), 32, 32, 32);
            var matches = helper.getLevel()
                    .getEntitiesOfClass(
                            RagdollCorpseEntity.class,
                            area,
                            c -> c.currentPose() != null
                                    && c.currentPose().source().equals(elite.getUUID()));
            helper.assertTrue(
                    matches.size() == 1 && RagdollPhysicsWorld.ownsJoltRig(matches.getFirst()), "精英恶魂死亡未产生唯一 Jolt 实例。");
            return matches.getFirst();
        };
    }

    private static void fall(GameTestHelper helper, Mob source, RagdollSkeleton skeleton, float scale) {
        for (BlockPos p : BlockPos.betweenClosed(1, 1, 1, 14, 1, 14)) {
            helper.setBlock(p, Blocks.STONE);
            helper.setBlock(p.above(4), Blocks.STONE);
        }
        source.setNoAi(true);
        source.yBodyRot = source.yBodyRotO = 0;
        source.hurt(helper.getLevel().damageSources().genericKill(), 1000);
        helper.assertTrue(source.isDeadOrDying(), "未发生真实死亡。");
        var area = AABB.ofSize(helper.absoluteVec(new Vec3(8, 8, 8)), 18, 18, 18);
        int floor = helper.absolutePos(new BlockPos(7, 6, 7)).getY();
        helper.startSequence().thenIdle(1).thenExecute(() -> {
            var matches = helper.getLevel()
                    .getEntitiesOfClass(
                            RagdollCorpseEntity.class,
                            area,
                            c -> c.currentPose() != null
                                    && c.currentPose().source().equals(source.getUUID()));
            helper.assertTrue(matches.size() == 1, "死亡未产生唯一尸体。" + matches.size());
            var corpse = matches.getFirst();
            helper.assertTrue(RagdollPhysicsWorld.ownsJoltRig(corpse), "非 Jolt 实例。");
            var first = corpse.currentPose();
            helper.assertTrue(
                    first.parts().size() == skeleton.size()
                            && first.skeleton().id().equals(skeleton.id()),
                    "首帧体型不符。");
            helper.assertTrue(
                    Float.floatToIntBits(scale) == first.appearance()
                            && Math.abs(first.skeleton().bone(0).y()
                                            - scale * skeleton.bone(0).y())
                                    < 1e-5,
                    "随机体型未同步。");
            long[] contact = {-1}, removed = {-1};
            double[] rest = {0};
            boolean[] finished = {false};
            helper.onEachTick(() -> {
                if (finished[0]) return;
                var bounds = RagdollPhysicsWorld.physicsBounds(corpse);
                long tick = helper.getTick();
                if (removed[0] < 0) {
                    if (bounds.minY <= floor + 0.003 && contact[0] < 0) contact[0] = tick;
                    if (contact[0] >= 0) helper.assertTrue(tick - contact[0] <= 200, "首次接地后未休眠。");
                    if (!RagdollPhysicsWorld.isSleeping(corpse)) return;
                    helper.assertTrue(contact[0] >= 0 && Math.abs(bounds.minY - floor) < 0.02, "休眠时缺少真实支撑。");
                    rest[0] = corpse.currentPose().root().y;
                    removed[0] = tick;
                    for (BlockPos p : BlockPos.betweenClosed(1, 5, 1, 14, 5, 14)) helper.setBlock(p, Blocks.AIR);
                } else {
                    helper.assertTrue(tick - removed[0] <= 200, "撤地后未重新休眠。");
                    if (tick == removed[0] + 8)
                        helper.assertTrue(
                                !RagdollPhysicsWorld.isSleeping(corpse)
                                        && corpse.currentPose().root().y < rest[0] - 0.2,
                                "撤地后未自动唤醒并下落。");
                    if (tick <= removed[0] + 8 || !RagdollPhysicsWorld.isSleeping(corpse)) return;
                    helper.assertTrue(
                            Math.abs(bounds.minY - floor + 4) < 0.02
                                    && RagdollPhysicsWorld.maxOverlap(corpse, false) < 0.02,
                            "下层接地或穿透不符合要求。");
                    DawnDuskTerminal.LOGGER.info(
                            "RIG_FALL {} contact={} sleep={} resleep={} drop={}",
                            skeleton.id(),
                            contact[0],
                            removed[0],
                            tick,
                            rest[0] - corpse.currentPose().root().y);
                    finished[0] = true;
                    corpse.discard();
                    helper.succeed();
                }
            });
        });
    }
}
