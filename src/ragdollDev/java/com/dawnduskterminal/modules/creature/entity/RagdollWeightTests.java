package com.dawnduskterminal.modules.creature.entity;

import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaternionf;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@GameTestHolder("dawnduskterminalragdoll")
@PrefixGameTestTemplate(false)
public final class RagdollWeightTests {
    private RagdollWeightTests() {}

    @GameTest(template = "ddt_empty", batch = "ragdoll_weight")
    public static void weightFactorsFollowSkeletonMass(GameTestHelper helper) {
        double ranger = RagdollSkeleton.FOREST_RANGER.speedFactor(0);
        double armor = RagdollSkeleton.LIVING_ARMOR.speedFactor(0);
        double fruity = RagdollSkeleton.GHAST_FRUITY.speedFactor(0);
        double mother = RagdollSkeleton.GHAYELLIUPITER.speedFactor(0);
        helper.assertTrue(ranger > 0.65 && ranger < 0.72, "森林游侠系数异常：" + ranger);
        helper.assertTrue(armor > 0.48 && armor < 0.58, "活体盔甲系数异常：" + armor);
        helper.assertTrue(fruity > 0.95 && fruity < 1.0, "恶果系数异常：" + fruity);
        helper.assertTrue(mother > 0.62 && mother < 0.75, "母体系数异常：" + mother);
        helper.assertTrue(
                RagdollSkeleton.PUSH_FACTOR_FLOOR == 0.35, "推挤速度下限应为 0.35：" + RagdollSkeleton.PUSH_FACTOR_FLOOR);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_weight")
    public static void ghastDisplayBoundsMatchModelOccupancy(GameTestHelper helper) {
        var elite = bindPose(RagdollSkeleton.GHAST_ELITE);
        var body = RagdollCorpseEntity.partDisplayBound(elite, 0);
        var tentacle = RagdollCorpseEntity.partDisplayBound(elite, 1);
        helper.assertTrue(
                body.getYsize() > 10.9
                        && body.getYsize() < 11.1
                        && body.getYsize()
                                > RagdollCorpseEntity.partBound(elite, 0).getYsize(),
                "精英恶魂头部显示盒未覆盖下摆：" + body);
        helper.assertTrue(
                tentacle.getXsize() > 2.7 && tentacle.getXsize() < 2.8 && tentacle.getXsize() > tentacle.getYsize(),
                "精英恶魂触手显示盒长轴应沿 X 轴：" + tentacle);
        var fruity = bindPose(RagdollSkeleton.GHAST_FRUITY);
        var ribbon = RagdollCorpseEntity.partDisplayBound(fruity, 1);
        helper.assertTrue(
                ribbon.getXsize() > 0.27
                        && ribbon.getXsize() < 0.29
                        && ribbon.getYsize() > 0.45
                        && ribbon.getYsize() < 0.48,
                "恶果飘带显示盒未按模型尺寸计算：" + ribbon);
        var drone = bindPose(RagdollSkeleton.GHASBIGAIL);
        helper.assertTrue(
                RagdollCorpseEntity.partDisplayBound(drone, 0).getYsize() > 3.7,
                "无人机主体显示盒未覆盖下摆：" + RagdollCorpseEntity.partDisplayBound(drone, 0));
        var carrier = bindPose(RagdollSkeleton.GHAYELLIUPITER);
        var head = RagdollCorpseEntity.partDisplayBound(carrier, 0);
        var stem = RagdollCorpseEntity.partDisplayBound(carrier, 14);
        helper.assertTrue(
                head.getYsize() > 11.2 && head.getYsize() < 11.3 && Math.abs(stem.getXsize() - 1.5) < 1e-6,
                "母体显示盒未覆盖外筒躯干或中柱宽度：" + head + " / " + stem);
        var tower = bindPose(RagdollSkeleton.TOWER_GHAST);
        var torso = RagdollCorpseEntity.partDisplayBound(tower, 0);
        helper.assertTrue(
                torso.getXsize() > 1.3 && torso.getYsize() > 3.7 && torso.getZsize() > 2.3,
                "高塔恶魂显示盒未按缩放后模型计算：" + torso);
        var slime = bindPose(RagdollSkeleton.GHASLIME);
        helper.assertTrue(
                RagdollCorpseEntity.partDisplayBound(slime, 0).equals(RagdollCorpseEntity.partBound(slime, 0)),
                "史莱姆显示盒应与碰撞形状一致。");
        helper.succeed();
    }

    private static RagdollCorpseEntity.Frame bindPose(RagdollSkeleton skeleton) {
        var root = skeleton.bone(skeleton.root());
        List<RagdollCorpseEntity.Part> parts = new ArrayList<>();
        for (int i = 0; i < skeleton.size(); i++) {
            var bone = skeleton.bone(i);
            parts.add(new RagdollCorpseEntity.Part(
                    bone.x() - root.x(), bone.y() - root.y(), bone.z() - root.z(), new Quaternionf()));
        }
        return new RagdollCorpseEntity.Frame(skeleton, Vec3.ZERO, List.copyOf(parts), UUID.randomUUID(), 0, false);
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_weight")
    public static void dragPointAllowsTwelveBlocks(GameTestHelper helper) {
        Vec3 eye = new Vec3(0, 2, 0);
        Vec3 look = new Vec3(1, 0, 0);
        helper.assertTrue(RagdollPhysicsWorld.dragPoint(eye, look, eye.add(9, 0, 0)) != null, "超过 5 格仍应保持拖拽");
        helper.assertTrue(RagdollPhysicsWorld.dragPoint(eye, look, eye.add(12, 0, 0)) != null, "12 格边界应保持拖拽");
        helper.assertTrue(RagdollPhysicsWorld.dragPoint(eye, look, eye.add(12.01, 0, 0)) == null, "超过 12 格应松手");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_weight")
    public static void springDragFollowsTargetAndAveragesPlayers(GameTestHelper helper) {
        Vec3 target = new Vec3(1.5, 0, 0);
        Vec3 center = Vec3.ZERO;
        Vec3 velocity = Vec3.ZERO;
        double mass = RagdollSkeleton.GHASLIME.bone(0).shape().mass();
        for (int tick = 0; tick < 20; tick++) {
            for (int step = 0; step < 3; step++) {
                Vec3 delta = RagdollPhysicsWorld.dragVelocityDelta(center, velocity, List.of(target), mass);
                velocity = velocity.add(delta);
                center = center.add(velocity.scale(1.0 / 60.0));
            }
        }
        helper.assertTrue(center.x > 0.9, "弹簧跟随应把分段拖到目标附近，实际：" + center.x);
        helper.assertTrue(velocity.length() < 0.1, "到达目标后临界阻尼应把速度衰减到静止：" + velocity);
        Vec3 far = Vec3.ZERO;
        for (int step = 0; step < 30; step++) {
            far = far.add(RagdollPhysicsWorld.dragVelocityDelta(Vec3.ZERO, far, List.of(new Vec3(10, 0, 0)), 1));
            helper.assertTrue(far.length() <= 6.0 + 1e-9, "弹簧跟随速度不得超过拖拽速度上限：" + far.length());
        }
        Vec3 single = RagdollPhysicsWorld.dragVelocityDelta(Vec3.ZERO, Vec3.ZERO, List.of(new Vec3(.6, 0, 0)), 1);
        Vec3 twice = RagdollPhysicsWorld.dragVelocityDelta(
                Vec3.ZERO, Vec3.ZERO, List.of(new Vec3(.6, 0, 0), new Vec3(.6, 0, 0)), 1);
        helper.assertTrue(single.distanceTo(twice) < 1e-12, "同段多人平均后应与单人共享同一速度预算");
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    private static Map<UUID, ServerPlayer> playerList(PlayerList list) {
        try {
            Field field = PlayerList.class.getDeclaredField("playersByUUID");
            field.setAccessible(true);
            return (Map<UUID, ServerPlayer>) field.get(list);
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError("无法访问玩家列表", failure);
        }
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_weight")
    public static void releaseAllowsImmediateSegmentChange(GameTestHelper helper) {
        var level = helper.getLevel();
        var server = level.getServer();
        var settings = RagdollSettings.get(server);
        settings.setMode(server, RagdollSettings.Mode.SERVER);
        var skeleton = RagdollSkeleton.FOREST_RANGER;
        Vec3 spawn = helper.absoluteVec(new Vec3(7.5, 4, 7.5));
        helper.assertTrue(
                RagdollPhysicsWorld.spawnDirect(level, settings.direct(server, skeleton), skeleton, spawn, 0, List.of())
                        == RagdollPhysicsWorld.SpawnOutcome.SPAWNED,
                "森林游侠遗体投放失败。");
        var corpses = level.getEntitiesOfClass(RagdollCorpseEntity.class, AABB.ofSize(spawn, 6, 6, 6));
        helper.assertTrue(corpses.size() == 1, "应仅生成一具森林游侠遗体。");
        var corpse = corpses.getFirst();
        int id = corpse.getId();
        var pose = corpse.currentPose();
        var torso = pose.parts().getFirst();
        Vec3 center = pose.root().add(torso.x(), torso.y(), torso.z());
        var first = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "drag-first"));
        var second = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "drag-second"));
        var players = playerList(server.getPlayerList());
        for (var player : List.of(first, second)) {
            player.setPos(center.add(-2, -player.getEyeHeight(), 0));
            player.setYRot(-90);
            level.addNewPlayer(player);
            players.put(player.getUUID(), player);
        }
        try {
            helper.assertTrue(!RagdollPhysicsWorld.dragHeartbeat(first, id, -1), "不得抓取无效分段。");
            helper.assertTrue(RagdollPhysicsWorld.dragHeartbeat(first, id, 0), "应能抓住躯干。");
            helper.assertTrue(!RagdollPhysicsWorld.dragHeartbeat(first, id, 1), "心跳不得将抓取段改为头部。");
            RagdollPhysicsWorld.releaseGrip(first, id, 1);
            RagdollPhysicsWorld.releaseGrip(first, id + 1, 0);
            RagdollPhysicsWorld.releaseGrip(second, id, 0);
            helper.assertTrue(RagdollPhysicsWorld.frictionOf(corpse) == 0.15, "错误的松手通知不得解除抓取。");
            RagdollPhysicsWorld.releaseGrip(first, id, 0);
            helper.assertTrue(RagdollPhysicsWorld.frictionOf(corpse) == 0.8, "松手应立即恢复摩擦。");
            helper.assertTrue(RagdollPhysicsWorld.dragHeartbeat(first, id, 1), "同刻重新抓取头部应成功。");
            RagdollPhysicsWorld.releaseGrip(first, id, 0);
            helper.assertTrue(RagdollPhysicsWorld.frictionOf(corpse) == 0.15, "旧段的松手通知不得解除新抓取。");
            helper.assertTrue(RagdollPhysicsWorld.dragHeartbeat(second, id, 1), "另一名玩家应能同时抓住头部。");
            RagdollPhysicsWorld.releaseGrip(first, id, 1);
            RagdollPhysicsWorld.releaseGrip(first, id, 1);
            helper.assertTrue(RagdollPhysicsWorld.frictionOf(corpse) == 0.15, "重复松手不得影响其他玩家。");
            helper.assertTrue(RagdollPhysicsWorld.dragHeartbeat(first, id, 1), "松手后应能立即重抓同一分段。");
            RagdollPhysicsWorld.releaseGrip(first, id, 1);
            RagdollPhysicsWorld.releaseGrip(second, id, 1);
            helper.assertTrue(RagdollPhysicsWorld.frictionOf(corpse) == 0.8, "最后一名玩家松手后应恢复摩擦。");
            helper.assertTrue(RagdollPhysicsWorld.dragHeartbeat(first, id, 0), "应能重新抓住躯干。");
            first.setPos(center.add(-12, -first.getEyeHeight(), 0));
            helper.assertTrue(RagdollPhysicsWorld.dragHeartbeat(first, id, 0), "眼睛距躯干 12 格时应能续期。");
            first.setPos(center.add(-12.01, -first.getEyeHeight(), 0));
            helper.assertTrue(!RagdollPhysicsWorld.dragHeartbeat(first, id, 0), "超距心跳不得续期。");
            helper.assertTrue(RagdollPhysicsWorld.frictionOf(corpse) == 0.8, "超距后应立即恢复摩擦。");
        } finally {
            for (var player : List.of(first, second)) {
                RagdollPhysicsWorld.release(player);
                players.remove(player.getUUID());
                level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            }
            corpse.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_weight", timeoutTicks = 160)
    public static void dragLowersFrictionAndReleaseRestores(GameTestHelper helper) {
        var level = helper.getLevel();
        var server = level.getServer();
        var settings = RagdollSettings.get(server);
        settings.setMode(server, RagdollSettings.Mode.SERVER);
        for (BlockPos pos : BlockPos.betweenClosed(5, 1, 5, 9, 1, 9)) helper.setBlock(pos, Blocks.STONE);
        for (BlockPos pos : BlockPos.betweenClosed(6, 2, 6, 8, 2, 8)) helper.setBlock(pos, Blocks.STONE);
        double floor = helper.absolutePos(new BlockPos(7, 2, 7)).getY();
        double pedestal = helper.absolutePos(new BlockPos(7, 3, 7)).getY();
        var skeleton = RagdollSkeleton.GHASLIME;
        var decision = settings.direct(server, skeleton);
        Vec3 spawn = new Vec3(7.5, pedestal + 0.55, 7.5);
        helper.assertTrue(
                RagdollPhysicsWorld.spawnDirect(level, decision, skeleton, spawn, 0, List.of())
                        == RagdollPhysicsWorld.SpawnOutcome.SPAWNED,
                "史莱姆遗体投放失败。");
        ServerPlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "drag-test"));
        player.setPos(spawn.x - 2.0, floor, spawn.z);
        player.setYRot(-90.0F);
        player.setXRot(0.0F);
        level.addNewPlayer(player);
        playerList(server.getPlayerList()).put(player.getUUID(), player);
        double[] startX = {Double.NaN};
        RagdollCorpseEntity[] held = new RagdollCorpseEntity[1];
        boolean[] dragging = {false};
        // 每一刻续期不超过心跳超时；回调只切换标志与检查，不在计时回调内继续排程，避免迭代中改动计时表。
        helper.onEachTick(() -> {
            if (dragging[0]) RagdollPhysicsWorld.dragHeartbeat(player, held[0].getId(), 0);
        });
        helper.startSequence()
                .thenExecuteAfter(2, () -> {
                    var matches = level.getEntitiesOfClass(
                            RagdollCorpseEntity.class, AABB.ofSize(spawn, 6, 6, 6), corpse -> !corpse.isRemoved());
                    helper.assertTrue(matches.size() == 1, "应存在唯一史莱姆遗体：" + matches.size());
                    held[0] = matches.getFirst();
                    startX[0] = held[0].currentPose().root().x;
                    dragging[0] = true;
                })
                .thenExecuteAfter(
                        10,
                        () -> helper.assertTrue(
                                RagdollPhysicsWorld.frictionOf(held[0]) == 0.15,
                                "拖拽期间摩擦应降为 0.15：" + RagdollPhysicsWorld.frictionOf(held[0])))
                .thenExecuteAfter(21, () -> {
                    var corpse = held[0];
                    dragging[0] = false;
                    double moved = corpse.currentPose().root().x - startX[0];
                    helper.assertTrue(moved > 0.2, "持续拖拽二十刻后目标段应产生明显位移：" + moved);
                    RagdollPhysicsWorld.release(player);
                    helper.assertTrue(
                            RagdollPhysicsWorld.frictionOf(corpse) == 0.8,
                            "松手后摩擦应恢复 0.8：" + RagdollPhysicsWorld.frictionOf(corpse));
                    helper.assertTrue(RagdollPhysicsWorld.dragHeartbeat(player, corpse.getId(), 0), "重新抓取应成功");
                    helper.assertTrue(
                            RagdollPhysicsWorld.frictionOf(corpse) == 0.15,
                            "重新抓取后摩擦应降为 0.15：" + RagdollPhysicsWorld.frictionOf(corpse));
                })
                .thenExecuteAfter(4, () -> {
                    helper.assertTrue(RagdollPhysicsWorld.frictionOf(held[0]) == 0.15, "第 4 刻不应提前松手。");
                    RagdollPhysicsWorld.dragHeartbeat(player, held[0].getId(), 1);
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(
                            RagdollPhysicsWorld.frictionOf(held[0]) == 0.8,
                            "心跳超时后摩擦应恢复 0.8：" + RagdollPhysicsWorld.frictionOf(held[0]));
                    playerList(server.getPlayerList()).remove(player.getUUID());
                    level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                    held[0].discard();
                    helper.succeed();
                });
    }
}
