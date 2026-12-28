package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.content.GhaslimeCorpse;
import com.dawnduskterminal.modules.creature.content.GhastElite;
import com.dawnduskterminal.modules.creature.content.GhastFruity;
import com.dawnduskterminal.modules.creature.content.LivingArmor;
import com.dawnduskterminal.modules.creature.content.Strings;
import com.dawnduskterminal.modules.creature.content.VirtualImage;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.LinkedHashMap;
import java.util.List;

@GameTestHolder("dawnduskterminalragdoll")
@PrefixGameTestTemplate(false)
public final class FrostfleeeSkeletonTests {
    private FrostfleeeSkeletonTests() {}

    private static int command(GameTestHelper helper, String command) {
        var level = helper.getLevel();
        var server = level.getServer();
        var source = server.createCommandSourceStack()
                .withLevel(level)
                .withPosition(helper.absoluteVec(new Vec3(7.5, 7, 7.5)))
                .withPermission(2);
        try {
            return server.getCommands().getDispatcher().execute("ddt " + command, source);
        } catch (CommandSyntaxException failure) {
            throw new AssertionError(command, failure);
        }
    }

    @GameTest(template = "ddt_large", batch = "ragdoll_turn", timeoutTicks = 60)
    public static void dyingBodiesKeepWrappedTurnWithoutTranslation(GameTestHelper helper) {
        List<Mob> sources = List.of(
                helper.spawn(LivingArmor.LIVING_ARMOR.get(), new Vec3(5, 8, 5)),
                helper.spawn(GhastFruity.GHASTFRUITY.get(), new Vec3(24, 8, 5)),
                helper.spawn(GhastElite.GHAST_ELITE.get(), new Vec3(16, 21, 16)));
        for (var source : sources) {
            source.setNoAi(true);
            source.setNoGravity(true);
        }
        helper.runAfterDelay(3, () -> {
            for (var source : sources) {
                source.yBodyRotO = 175;
                source.yBodyRot = -175;
                source.hurt(helper.getLevel().damageSources().genericKill(), 1000);
                source.setDeltaMovement(Vec3.ZERO);
                helper.assertTrue(source.isDeadOrDying(), "致命伤未生效。" + source.getType());
            }
        });
        helper.runAfterDelay(4, () -> {
            var frames = new LinkedHashMap<RagdollCorpseEntity, RagdollCorpseEntity.Frame>();
            var area = AABB.ofSize(helper.absoluteVec(new Vec3(16, 16, 16)), 32, 32, 32);
            for (var source : sources) {
                var matches = helper.getLevel()
                        .getEntitiesOfClass(
                                RagdollCorpseEntity.class,
                                area,
                                body -> body.currentPose() != null
                                        && source.getUUID()
                                                .equals(body.currentPose().source()));
                helper.assertTrue(matches.size() == 1, "未产生唯一的尸体。" + source.getType());
                var body = matches.getFirst();
                helper.assertTrue(
                        RagdollPhysicsWorld.boundEngine(body) == RagdollBackend.FROSTFLEEE, "尸体未由 Frostfleee 接管。");
                frames.put(body, body.currentPose());
            }
            helper.runAfterDelay(RagdollCorpseEntity.SNAPSHOT_INTERVAL, () -> {
                frames.forEach((body, first) -> {
                    var next = body.currentPose();
                    var id = first.skeleton().id();
                    float turn = new Quaternionf(next.parts().getFirst().rotation())
                            .div(first.parts().getFirst().rotation())
                            .y;
                    double drift = center(first).subtract(center(next)).horizontalDistance();
                    DawnDuskTerminal.LOGGER.info("RAGDOLL_TURN {} turn={} drift={}", id, turn, drift);
                    helper.assertTrue(turn < -0.05F && turn > -0.25F, id + " 的转身方向或幅度异常：" + turn);
                    helper.assertTrue(drift < 0.001, id + " 的转身引入了额外平移动量：" + drift);
                    body.discard();
                });
                helper.succeed();
            });
        });
    }

    private static Vec3 center(RagdollCorpseEntity.Frame frame) {
        Vec3 sum = Vec3.ZERO;
        double mass = 0;
        for (int i = 0; i < frame.parts().size(); i++) {
            var part = frame.parts().get(i);
            double weight = frame.skeleton().bone(i).shape().mass();
            sum = sum.add(part.x() * weight, part.y() * weight, part.z() * weight);
            mass += weight;
        }
        return frame.root().add(sum.scale(1 / mass));
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_marked_target", timeoutTicks = 480)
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
                DawnDuskTerminal.LOGGER.info("RAGDOLL_MOTION virtual_image left={} right={}", left, right);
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

    @GameTest(template = "ddt_empty", batch = "string_death")
    public static void smallStringKeepsNormalDeath(GameTestHelper helper) {
        checkStringDeath(helper, false);
    }

    @GameTest(template = "ddt_empty", batch = "string_death")
    public static void largeStringKeepsNormalDeath(GameTestHelper helper) {
        checkStringDeath(helper, true);
    }

    private static void checkStringDeath(GameTestHelper helper, boolean large) {
        var source = helper.spawn(Strings.STRING.get(), new Vec3(7.5, 9, 7.5));
        source.setVariant(large, large ? 1.11f : 0.87f);
        source.setNoAi(true);
        source.setNoGravity(true);
        var level = helper.getLevel();
        var area = source.getBoundingBox().inflate(16);
        source.hurt(level.damageSources().genericKill(), 1000);
        helper.assertTrue(source.isDeadOrDying(), "弦未进入死亡流程。");
        Runnable checkNoCorpse = () -> helper.assertTrue(
                level.getEntitiesOfClass(
                                RagdollCorpseEntity.class,
                                area,
                                body -> body.currentPose() != null
                                        && source.getUUID()
                                                .equals(body.currentPose().source()))
                        .isEmpty(),
                "弦死亡后生成了遗体。");
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(!source.isRemoved() && source.deathTime > 0, "弦未保留死亡计时。");
            checkNoCorpse.run();
        });
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(source.isRemoved(), "弦在死亡计时结束后仍然存在。");
            checkNoCorpse.run();
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "frostfleee_push", timeoutTicks = 455)
    public static void frostfleeeSprintingPlayersCannotPushThroughWall(GameTestHelper helper) {
        RangerCorpseTests.sprintingPlayers(
                helper,
                RagdollBackend.FROSTFLEEE,
                () -> helper.runAfterDelay(2, () -> {
                    helper.assertTrue(!RagdollPhysicsWorld.hasWorld(helper.getLevel()), "多人离开并移除遗体后场景未释放。");
                    DawnDuskTerminal.LOGGER.info("FROSTFLEEE_PUSH players=2 wall=true sleeping=true released=true");
                    helper.succeed();
                }));
    }

    @GameTest(template = "ddt_empty", batch = "ghaslime_command", timeoutTicks = 80)
    public static void ghaslimeCommandDefaultsToMedium(GameTestHelper helper) {
        String command = "ragdoll spawn dawnduskterminal:ghaslime 1";
        helper.assertTrue(command(helper, command) == 1, "史莱姆遗体未入队。");
        helper.runAfterDelay(4, () -> {
            var area = AABB.ofSize(helper.absoluteVec(new Vec3(8, 8, 8)), 16, 16, 16);
            var corpses = helper.getLevel().getEntitiesOfClass(RagdollCorpseEntity.class, area);
            helper.assertTrue(corpses.size() == 1, "指令应仅投放一具史莱姆遗体。");
            var corpse = corpses.getFirst();
            helper.assertTrue(
                    corpse.getType() == GhaslimeCorpse.TYPE.get()
                            && RagdollPhysicsWorld.boundEngine(corpse) == RagdollBackend.FROSTFLEEE
                            && corpse.currentPose().appearance() == 2
                            && corpse.currentPose().parts().size() == 1,
                    "指令应默认投放中型史莱姆遗体。");
            corpse.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "frostfleee_fast_fall", timeoutTicks = 80, skyAccess = true)
    public static void fastFallingGhaslimeLandsOnSingleLayer(GameTestHelper helper) {
        var level = helper.getLevel();
        var server = level.getServer();
        var settings = RagdollSettings.get(server);
        settings.setMode(server, RagdollSettings.Mode.SERVER);
        var platform = new BlockPos(7, 8, 7);
        for (var pos : BlockPos.betweenClosed(platform.offset(-2, 0, -2), platform.offset(2, 0, 2))) {
            helper.setBlock(pos, Blocks.STONE);
        }
        // 第 60 刻结束时，箱体中心距平台方块底面约 3.41 格，下一刻的自由落体位移超过 4 格。
        var base = Vec3.atBottomCenterOf(helper.absolutePos(platform));
        var origin = base.add(0, 147, 0);
        var shaft = new AABB(base.add(-1, 1, -1), origin.add(1, 2, 1));
        helper.assertTrue(shaft.maxY <= level.getMaxBuildHeight() && level.noCollision(shaft), "平台上方缺少下落所需的净空。");
        var skeleton = RagdollSkeleton.GHASLIME;
        var result = RagdollPhysicsWorld.spawnDirect(
                level, settings.direct(server, skeleton), skeleton, origin, 0, List.of());
        helper.assertTrue(result == RagdollPhysicsWorld.SpawnOutcome.SPAWNED, "史莱姆遗体投放失败：" + result);
        var bodies = level.getEntitiesOfClass(RagdollCorpseEntity.class, AABB.ofSize(origin, 3, 3, 3));
        helper.assertTrue(bodies.size() == 1, "起点应只有一具史莱姆遗体。");
        var body = bodies.getFirst();
        helper.runAfterDelay(60, () -> {
            double before = RagdollPhysicsWorld.physicsBounds(body).getCenter().y - base.y;
            helper.runAfterDelay(1, () -> {
                var after = RagdollPhysicsWorld.physicsBounds(body).move(base.scale(-1));
                body.discard();
                helper.assertTrue(before > 3 && before < 4, "高速下落前一刻的相对中心高度异常：" + before);
                helper.assertTrue(
                        after.minY >= .95 && after.minY < 1.1, "遗体未落在单层平台上：前一刻中心高度=" + before + "，当前边界=" + after);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "frostfleee_terrain", timeoutTicks = 120)
    public static void frostfleeeEscapesInsertedBlockAndLosesSupport(GameTestHelper helper) {
        var level = helper.getLevel();
        var server = level.getServer();
        var settings = RagdollSettings.get(server);
        settings.setMode(server, RagdollSettings.Mode.SERVER);
        var support = new BlockPos(7, 3, 7);
        helper.setBlock(support, Blocks.STONE);
        var origin = helper.absoluteVec(new Vec3(7.5, 4, 7.5));
        var skeleton = RagdollSkeleton.GHASLIME;
        var decision = settings.direct(server, skeleton);
        helper.assertTrue(
                RagdollPhysicsWorld.spawnDirect(level, decision, skeleton, origin, 0, java.util.List.of())
                        == RagdollPhysicsWorld.SpawnOutcome.SPAWNED,
                "史莱姆遗体投放失败。");
        helper.runAfterDelay(60, () -> {
            var body = level.getEntitiesOfClass(RagdollCorpseEntity.class, AABB.ofSize(origin, 3, 3, 3))
                    .getFirst();
            helper.assertTrue(RagdollPhysicsWorld.isSleeping(body), "新增方块前应已休眠。");
            helper.setBlock(support.above(), Blocks.STONE);
            helper.runAfterDelay(2, () -> {
                var box = RagdollPhysicsWorld.physicsBounds(body);
                helper.assertTrue(
                        box.minY >= origin.y + .98 && RagdollPhysicsWorld.maxOverlap(body, false) < .02,
                        "未脱离新增地形：" + box);
                helper.setBlock(support.above(), Blocks.AIR);
                helper.runAfterDelay(5, () -> {
                    helper.assertTrue(RagdollPhysicsWorld.physicsBounds(body).minY < box.minY - .3, "移除支撑后未下落。");
                    body.discard();
                    helper.runAfterDelay(2, () -> {
                        DawnDuskTerminal.LOGGER.info("FROSTFLEEE_TERRAIN escaped=true dropped=true");
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "ddt_large", batch = "frostfleee_support", timeoutTicks = 490)
    public static void frostfleeeStandingMobLoadsAndReleasesSleepingBody(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        RagdollSettings.get(server).setMode(server, RagdollSettings.Mode.SERVER);
        standingMob(helper, helper::succeed);
    }

    private static void standingMob(GameTestHelper helper, Runnable done) {
        var corpse = dropElite(helper, false);
        // 低重力下首次接地已超过 80 刻；只延后加载时刻，不延长加载或卸载后的休眠期限。
        helper.startSequence().thenIdle(240).thenExecute(() -> {
            var body = corpse.get();
            helper.assertTrue(RagdollPhysicsWorld.isSleeping(body), "生物着地前，下方尸体应已休眠。");
            long placed = helper.getTick();
            var top = RagdollPhysicsWorld.physicsBounds(body).maxY;
            var source = helper.spawn(
                    net.minecraft.world.entity.EntityType.COW,
                    helper.relativeVec(body.currentPose().root()).add(0, 4.05, 0));
            source.setNoAi(true);
            source.setDeltaMovement(Vec3.ZERO);
            boolean[] loaded = {false}, released = {false};
            double[] response = {0};
            long[] off = {-1};
            helper.onEachTick(() -> {
                long tick = helper.getTick();
                if (off[0] == Long.MAX_VALUE) return;
                var bounds = RagdollPhysicsWorld.physicsBounds(body);
                if (off[0] == -1) {
                    // 禁用自主寻路后，牛不会自行执行重力试移。沿用原版移动与碰撞路径取得接地状态。
                    source.move(MoverType.SELF, new Vec3(0, -0.08, 0));
                    helper.assertTrue(tick - placed <= 200, "生物站立期间，尸体未恢复休眠。");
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
                                "FROSTFLEEE_SUPPORT response={} release={} resleep={}", response[0], off[0], tick);
                        body.discard();
                        off[0] = Long.MAX_VALUE;
                        done.run();
                    }
                }
            });
        });
    }

    @GameTest(template = "ddt_large", batch = "frostfleee_steps", timeoutTicks = 430)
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
                        "RAGDOLL_STEPS contact={} sleep={} depth={}", first[0], helper.getTick(), depth);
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
            var server = helper.getLevel().getServer();
            helper.assertTrue(
                    matches.size() == 1
                            && RagdollSettings.get(server)
                                            .decide(server, RagdollBackend.Kind.GHAST_ELITE)
                                            .backend()
                                    == RagdollBackend.FROSTFLEEE
                            && RagdollPhysicsWorld.boundEngine(matches.getFirst()) == RagdollBackend.FROSTFLEEE,
                    "精英恶魂死亡未产生唯一的 Frostfleee 实例。");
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
            helper.assertTrue(RagdollPhysicsWorld.boundEngine(corpse) == RagdollBackend.FROSTFLEEE, "非 Frostfleee 实例。");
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
