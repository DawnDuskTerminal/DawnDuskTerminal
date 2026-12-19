package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.content.ForestRanger;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.creature.entity.RagdollSolver;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("dawnduskterminaljolt")
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = DawnDuskTerminal.MOD_ID)
public final class JoltRangerTests {
    private static RagdollCorpseEntity awaitingUnload;
    private static UUID observedDeath;
    private static int dropEvents;

    @SubscribeEvent
    public static void selectSuiteBackend(ServerStartedEvent event) {
        if (!Boolean.getBoolean("ddt.ragdoll.joltSuite")) return;
        var server = event.getServer();
        var settings = RagdollSettings.get(server);
        settings.select(server, RagdollBackend.JOLT);
        if (settings.decide(server, RagdollBackend.Kind.FOREST_RANGER).backend() != RagdollBackend.JOLT)
            throw new AssertionError("未启用 Jolt 回归场景。");
        DawnDuskTerminal.LOGGER.info("JOLT_SUITE {}", settings.status(server));
    }

    @SubscribeEvent
    public static void drops(LivingDropsEvent event) {
        if (event.getEntity().getUUID().equals(observedDeath)) dropEvents++;
    }

    static int command(GameTestHelper helper, String command) {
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

    private static void select(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var settings = RagdollSettings.get(server);
        helper.assertTrue(settings.status(server).contains("缺少引擎"), "缺少选择时不得自动指定后端。");
        helper.assertTrue(command(helper, "ragdoll mode server") == 0, "缺少后端时不得启用求解。");
        helper.assertTrue(command(helper, "ragdoll spawn dawnduskterminal:forest_ranger 1 jolt") == 0, "不得绕过选择。");
        helper.assertTrue(command(helper, "ragdoll mode off") == 1, "关闭模拟不得依赖后端。");
        helper.assertTrue(command(helper, "ragdoll engine frostfleee") == 0, "无在线客户端时不得确认可用。");
        helper.assertTrue(command(helper, "ragdoll engine jolt") == 1, "关闭状态下应允许预选已验证的后端。");
        helper.assertTrue(command(helper, "ragdoll engine rapier") == 0, "无在线客户端时不得改写预选。");
        helper.assertTrue(command(helper, "ragdoll mode client") == 0, "Jolt 没有客户端适配器。");
        helper.assertTrue(
                settings.mode() == RagdollSettings.Mode.OFF && settings.selected() == RagdollBackend.JOLT,
                "拒绝后必须保留原设置。");
        helper.assertTrue(command(helper, "ragdoll mode server") == 1, "Jolt 启用失败。");
        helper.assertTrue(
                command(helper, "ragdoll engine frostfleee") == 1 && settings.selected() == RagdollBackend.FROSTFLEEE,
                "服务端 Frostfleee 启用失败。");
        helper.assertTrue(
                command(helper, "ragdoll engine rapier") == 1 && settings.selected() == RagdollBackend.RAPIER,
                "服务端 Rapier 启用失败。");
        helper.assertTrue(
                command(helper, "ragdoll engine jolt") == 1 && settings.selected() == RagdollBackend.JOLT,
                "未能恢复 Jolt。");
        helper.assertTrue(command(helper, "ragdoll spawn minecraft:zombie_villager 1 jolt") == 0, "不得替换不支持的骨架。");
        helper.assertTrue(
                settings.status(server).contains("Jolt ReleaseDp")
                        && settings.status(server).contains("无客户端回退"),
                "Jolt 范围声明错误。");
    }

    @GameTest(template = "ddt_empty", timeoutTicks = 300)
    public static void rangerDeathReachesGroundSleepsAndReleases(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var settings = RagdollSettings.get(level.getServer());
        helper.assertTrue(settings.mode() == RagdollSettings.Mode.SERVER, "必须使用服务端模式。");
        select(helper);
        floor(helper, Blocks.STONE);
        int ground = helper.absolutePos(new BlockPos(7, 5, 7)).getY();
        UUID source = kill(helper);
        helper.assertTrue(command(helper, "ragdoll mode off") == 1, "关闭失败。");
        helper.assertTrue(command(helper, "ragdoll spawn dawnduskterminal:forest_ranger 1 jolt") == 0, "关闭后不得新增投放。");
        long start = level.getGameTime();
        long[] contact = {-1}, sleep = {-1};
        helper.onEachTick(() -> {
            long age = level.getGameTime() - start;
            if (age <= 0 || age >= 225) return;
            var corpse = corpse(helper, source);
            double gap = RagdollPhysicsWorld.physicsBounds(corpse).minY - ground;
            if (gap <= 0.003 && contact[0] < 0) contact[0] = age;
            if (RagdollPhysicsWorld.isSleeping(corpse)) {
                if (sleep[0] < 0) sleep[0] = age;
                helper.assertTrue(Math.abs(gap) < 0.02, "休眠时未接地：" + gap);
                helper.assertTrue(RagdollPhysicsWorld.maxOverlap(corpse, false) < 0.02, "静止穿透超限。");
                helper.assertTrue(corpse.currentPose().still(), "休眠终态未同步。");
            } else {
                helper.assertTrue(!corpse.currentPose().still(), "物理休眠前不得发布静止终态。");
            }
            if (sleep[0] >= 0) helper.assertTrue(RagdollPhysicsWorld.isSleeping(corpse), "地面未变时意外唤醒。");
        });
        helper.runAfterDelay(1, () -> {
            var corpse = corpse(helper, source);
            helper.assertTrue(dropEvents == 1 && RagdollPhysicsWorld.count(level) == 1, "重复死亡不得重复求解或结算掉落。");
            helper.assertTrue(command(helper, "ragdoll mode server") == 1, "重新启用失败。");
            var initial = corpse.currentPose();
            helper.assertTrue(initial.parts().size() == RagdollSkeleton.FOREST_RANGER.size(), "同步分段不完整。");
            helper.assertTrue(corpse.mainHandItem().is(Items.BOW), "主手装备未同步。");
            helper.assertTrue(initial.root().y > ground + 2, "首帧未位于空中。");
            helper.runAfterDelay(1, () -> helper.assertTrue(corpse.currentPose() == initial, "活动帧提前采样。"));
            helper.runAfterDelay(
                    2, () -> helper.assertTrue(corpse.currentPose().root().y < initial.root().y, "两刻后未发布下落姿态。"));
            helper.runAfterDelay(225, () -> {
                helper.assertTrue(
                        contact[0] >= 0 && sleep[0] >= contact[0] && sleep[0] - contact[0] <= 200, "未在接地后 200 刻内休眠。");
                double rest = corpse.currentPose().root().y;
                helper.assertTrue(rest < initial.root().y - 1, "未同步倒地姿态。");
                DawnDuskTerminal.LOGGER.info(
                        "JOLT_RANGER source={} parts={} ground={} firstContact={} sleep={} root={} -> {}",
                        source,
                        initial.parts().size(),
                        ground,
                        contact[0],
                        sleep[0],
                        initial.root(),
                        corpse.currentPose().root());
                floor(helper, Blocks.AIR);
                helper.runAfterDelay(6, () -> {
                    helper.assertTrue(
                            !RagdollPhysicsWorld.isSleeping(corpse)
                                    && corpse.currentPose().root().y < rest - 0.15,
                            "撤地后未下落。");
                    RagdollPhysicsWorld.setLifetimeSeconds(1);
                    helper.runAfterDelay(2, () -> {
                        RagdollPhysicsWorld.setLifetimeSeconds(RagdollPhysicsWorld.DEFAULT_LIFETIME_SECONDS);
                        helper.assertTrue(corpse.isRemoved() && !RagdollPhysicsWorld.hasWorld(level), "到期未释放世界。");
                        checkClearAndUnload(helper);
                    });
                });
            });
        });
    }

    private static void checkClearAndUnload(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        UUID second = kill(helper);
        helper.runAfterDelay(1, () -> {
            var corpse = corpse(helper, second);
            helper.assertTrue(
                    RagdollPhysicsWorld.clearAll() == 1
                            && corpse.isRemoved()
                            && !RagdollPhysicsWorld.hasWorld(helper.getLevel()),
                    "清除后资源仍在使用。");
            checkQueuedAndFailure(helper);
        });
    }

    private static void checkQueuedAndFailure(GameTestHelper helper) {
        var level = helper.getLevel();
        helper.assertTrue(command(helper, "ragdoll spawn dawnduskterminal:forest_ranger 2 jolt") == 1, "指令排队失败。");
        helper.assertTrue(command(helper, "ragdoll mode off") == 1, "指令排队后关闭失败。");
        helper.runAfterDelay(4, () -> {
            helper.assertTrue(RagdollPhysicsWorld.count(level) == 2, "切换后指令队列丢失或重复。");
            helper.assertTrue(command(helper, "ragdoll clear") == 1 && !RagdollPhysicsWorld.hasWorld(level), "清除失败。");
            helper.assertTrue(command(helper, "ragdoll mode server") == 1, "无法重启 Jolt。");
            UUID fault = kill(helper);
            helper.runAfterDelay(1, () -> {
                var damaged = corpse(helper, fault);
                var frame = damaged.currentPose();
                displaceSegment(damaged);
                helper.runAfterDelay(2, () -> {
                    helper.assertTrue(
                            damaged.isRemoved()
                                    && !RagdollPhysicsWorld.hasWorld(level)
                                    && damaged.currentPose() == frame,
                            "无效姿态被发布或故障后资源未释放。");
                    UUID last = kill(helper);
                    helper.runAfterDelay(1, () -> {
                        awaitingUnload = corpse(helper, last);
                        DawnDuskTerminal.LOGGER.info(
                                "RAGDOLL_SELECTION rejection=true deathQueue=true commandQueue=true drops=1 invalidPoseReleased=true");
                        DawnDuskTerminal.LOGGER.info(
                                "JOLT_RANGER fell=true expired=true cleared=true reopened={} awaiting unload", last);
                        helper.succeed();
                    });
                });
            });
        });
    }

    // 仅在开发测试中移动真实 Jolt 刚体，避免向生产适配器添加故障开关。
    private static void displaceSegment(RagdollCorpseEntity entity) {
        try {
            var method = RagdollPhysicsWorld.class.getDeclaredMethod("ownedDoll", RagdollCorpseEntity.class);
            method.setAccessible(true);
            var doll = method.invoke(null, entity);
            var field = doll.getClass().getDeclaredField("rig");
            field.setAccessible(true);
            var rig = (RagdollSolver.Rig) field.get(doll);
            rig.place(1, rig.position(1).add(0, 100, 0), rig.rotation(1));
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beforeUnload(LevelEvent.Unload event) {
        if (awaitingUnload == null || event.getLevel() != awaitingUnload.level()) return;
        if (!RagdollPhysicsWorld.ownsJoltRig(awaitingUnload)
                || RagdollPhysicsWorld.count((ServerLevel) event.getLevel()) != 1)
            throw new AssertionError("卸载前应有一具 Jolt 物理尸体。");
        DawnDuskTerminal.LOGGER.info(
                "JOLT_RANGER unloading={} world=true rigs=1 entityRemoval={}",
                awaitingUnload.currentPose().source(),
                awaitingUnload.getRemovalReason());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void afterUnload(LevelEvent.Unload event) {
        if (awaitingUnload == null || event.getLevel() != awaitingUnload.level()) return;
        ServerLevel level = (ServerLevel) event.getLevel();
        if (RagdollPhysicsWorld.hasWorld(level)
                || RagdollPhysicsWorld.ownsJoltRig(awaitingUnload)
                || !awaitingUnload.isRemoved()) throw new AssertionError("卸载后仍有物理资源或实体。");
        DawnDuskTerminal.LOGGER.info("JOLT_RANGER unloaded={} world=false removed=true", level.dimension());
        awaitingUnload = null;
    }

    private static void floor(GameTestHelper helper, Block block) {
        for (BlockPos pos : BlockPos.betweenClosed(3, 4, 3, 12, 4, 12)) helper.setBlock(pos, block);
    }

    private static UUID kill(GameTestHelper helper) {
        var ranger = helper.spawn(ForestRanger.FOREST_RANGER.get(), new Vec3(7.5, 7, 7.5));
        ranger.setNoAi(true);
        ranger.yBodyRot = ranger.yBodyRotO = 0;
        ranger.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
        observedDeath = ranger.getUUID();
        dropEvents = 0;
        var damage = helper.getLevel().damageSources().genericKill();
        ranger.hurt(damage, 1000);
        ranger.die(damage);
        helper.assertTrue(ranger.isDeadOrDying(), "森林游侠未死亡。");
        return ranger.getUUID();
    }

    private static RagdollCorpseEntity corpse(GameTestHelper helper, UUID source) {
        var area = AABB.ofSize(helper.absoluteVec(new Vec3(7, 7, 7)), 16, 16, 16);
        var matches = helper.getLevel()
                .getEntitiesOfClass(
                        RagdollCorpseEntity.class,
                        area,
                        c -> c.currentPose() != null
                                && source.equals(c.currentPose().source()));
        helper.assertTrue(matches.size() == 1, "每次死亡应恰好生成一具尸体：" + matches.size());
        var corpse = matches.getFirst();
        helper.assertTrue(!corpse.isRemoved() && RagdollPhysicsWorld.ownsJoltRig(corpse), "尸体未接入 Jolt。");
        return corpse;
    }
}
