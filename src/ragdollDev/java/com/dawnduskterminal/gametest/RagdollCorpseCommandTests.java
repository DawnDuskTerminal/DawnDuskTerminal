package com.dawnduskterminal.gametest;

import com.dawnduskterminal.modules.creature.content.GhastFruityCorpse;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.creature.entity.RagdollTestEngine;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/** `/ddt ragdoll` 指令与寿命的最小回归：队列、清空、寿命与会话状态。 */
@GameTestHolder("dawnduskterminalragdoll")
@PrefixGameTestTemplate(false)
public final class RagdollCorpseCommandTests {
    private RagdollCorpseCommandTests() {}

    private static String engine() {
        return RagdollTestEngine.expected().id();
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_command", timeoutTicks = 120)
    public static void spawnQueuesDistributedAndReportsActualCount(GameTestHelper helper) {
        helper.runAtTickTime(1, () -> {
            setFloor(helper);
            FakePlayer player = commandPlayer(helper);
            run(player, "ddt ragdoll clear");
            run(player, "ddt ragdoll lifetime 25");
            int result = run(player, "ddt ragdoll spawn dawnduskterminal:forest_ranger 5 " + engine());
            helper.assertTrue(result == 1, "spawn 指令应接受已支持的生物");
            helper.assertTrue(RagdollPhysicsWorld.countAll() == 0, "指令应把投放排入队列，而不是同刻全部创建");
            helper.runAfterDelay(2, () -> {
                int partial = RagdollPhysicsWorld.countAll();
                helper.assertTrue(partial > 0 && partial < 5, "投放应分刻进行，实际数量：" + partial);
                helper.runAfterDelay(8, () -> {
                    helper.assertTrue(RagdollPhysicsWorld.countAll() == 5, "队列应在足够刻后生成全部尸体");
                    AABB area = area(helper);
                    List<RagdollCorpseEntity> corpses =
                            helper.getLevel().getEntitiesOfClass(RagdollCorpseEntity.class, area);
                    helper.assertTrue(corpses.size() == 5, "附近应生成 5 具尸体，实际：" + corpses.size());
                    for (RagdollCorpseEntity corpse : corpses) {
                        RagdollTestEngine.requireBound(helper, corpse);
                        helper.assertTrue(corpse.skeleton() == RagdollSkeleton.FOREST_RANGER, "尸体应使用森林游侠骨架");
                    }
                    helper.assertTrue(
                            helper.getLevel()
                                    .getEntitiesOfClass(
                                            com.dawnduskterminal.modules.creature.entity.ForestRangerEntity.class, area)
                                    .isEmpty(),
                            "指令不得生成真实生物");
                    helper.assertTrue(
                            helper.getLevel()
                                    .getEntitiesOfClass(ItemEntity.class, area)
                                    .isEmpty(),
                            "指令不得产生掉落物");
                    run(player, "ddt ragdoll clear");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_clear", timeoutTicks = 80)
    public static void clearCancelsQueueAndRemovesCorpsesAcrossDimensions(GameTestHelper helper) {
        helper.runAtTickTime(1, () -> {
            setFloor(helper);
            FakePlayer player = commandPlayer(helper);
            run(player, "ddt ragdoll clear");
            run(player, "ddt ragdoll spawn dawnduskterminal:forest_ranger 5 " + engine());
            helper.runAfterDelay(2, () -> {
                helper.assertTrue(RagdollPhysicsWorld.countAll() > 0, "清空前队列应已生成部分尸体");
                run(player, "ddt ragdoll clear");
                helper.assertTrue(RagdollPhysicsWorld.countAll() == 0, "clear 后所有维度不应保留尸体");
                helper.runAfterDelay(10, () -> {
                    helper.assertTrue(RagdollPhysicsWorld.countAll() == 0, "clear 应取消尚未处理的投放队列");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_lifetime", timeoutTicks = 160)
    public static void lifetimeChangeAffectsExistingCorpsesAndMinusOneNeverExpires(GameTestHelper helper) {
        helper.runAtTickTime(1, () -> {
            setFloor(helper);
            FakePlayer player = commandPlayer(helper);
            run(player, "ddt ragdoll clear");
            run(player, "ddt ragdoll lifetime 1");
            run(player, "ddt ragdoll spawn dawnduskterminal:forest_ranger 1 " + engine());
            helper.runAfterDelay(2, () -> {
                List<RagdollCorpseEntity> spawned =
                        helper.getLevel().getEntitiesOfClass(RagdollCorpseEntity.class, area(helper));
                helper.assertTrue(spawned.size() == 1, "寿命测试应只生成一具尸体");
                RagdollCorpseEntity corpse = spawned.getFirst();
                RagdollTestEngine.requireBound(helper, corpse);
                helper.runAfterDelay(5, () -> {
                    helper.assertTrue(!corpse.isRemoved(), "1 秒寿命未满时尸体应保留");
                    run(player, "ddt ragdoll lifetime -1");
                    helper.runAfterDelay(25, () -> {
                        helper.assertTrue(!corpse.isRemoved(), "-1 应关闭自然到期，包括修改前已有的尸体");
                        run(player, "ddt ragdoll lifetime 1");
                        helper.runAfterDelay(22, () -> {
                            helper.assertTrue(corpse.isRemoved(), "改回 1 秒后，已存在的尸体应随即到期");
                            helper.assertTrue(RagdollPhysicsWorld.countAll() == 0, "到期后应清理物理资源与计数");
                            run(player, "ddt ragdoll lifetime 25");
                            run(player, "ddt ragdoll clear");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    @GameTest(template = "ddt_large", batch = "ragdoll_command_creatures", timeoutTicks = 100)
    public static void spawnSupportsAllRegisteredRagdollCreatures(GameTestHelper helper) {
        helper.runAtTickTime(1, () -> {
            for (BlockPos pos : BlockPos.betweenClosed(2, 1, 2, 30, 1, 30)) {
                helper.setBlock(pos, Blocks.STONE);
            }
            FakePlayer player = commandPlayerAt(helper, new Vec3(4, 3, 4));
            run(player, "ddt ragdoll clear");
            run(player, "ddt ragdoll lifetime 25");
            player.setPos(helper.absoluteVec(new Vec3(4, 3, 4)));
            run(player, "ddt ragdoll spawn dawnduskterminal:forest_ranger 1 " + engine());
            player.setPos(helper.absoluteVec(new Vec3(28, 3, 28)));
            run(player, "ddt ragdoll spawn dawnduskterminal:living_armor 1 " + engine());
            player.setPos(helper.absoluteVec(new Vec3(16, 14, 16)));
            run(player, "ddt ragdoll spawn dawnduskterminal:ghast_elite 1 " + engine());
            helper.runAfterDelay(6, () -> {
                List<RagdollCorpseEntity> corpses = helper.getLevel()
                        .getEntitiesOfClass(
                                RagdollCorpseEntity.class,
                                AABB.ofSize(helper.absoluteVec(new Vec3(16, 16, 16)), 64, 64, 64));
                helper.assertTrue(corpses.size() == 3, "三种受支持生物都应各生成一具尸体，实际：" + corpses.size());
                boolean ranger = false;
                boolean armor = false;
                boolean ghast = false;
                for (RagdollCorpseEntity corpse : corpses) {
                    RagdollTestEngine.requireBound(helper, corpse);
                    if (corpse.skeleton() == RagdollSkeleton.FOREST_RANGER) ranger = true;
                    if (corpse.skeleton() == RagdollSkeleton.LIVING_ARMOR) {
                        armor = true;
                        helper.assertTrue(!corpse.armor(EquipmentSlot.CHEST).isEmpty(), "指令生成的活体盔甲尸体应带可见护甲");
                    }
                    if (corpse.skeleton() == RagdollSkeleton.GHAST_ELITE) ghast = true;
                }
                helper.assertTrue(ranger && armor && ghast, "三种骨架都应被 spawn 指令支持");
                run(player, "ddt ragdoll clear");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_command_fruity", timeoutTicks = 120)
    public static void spawnSupportsGhastFruityCorpse(GameTestHelper helper) {
        helper.runAtTickTime(1, () -> {
            setFloor(helper);
            FakePlayer player = commandPlayerAt(helper, new Vec3(7.5, 6, 7.5));
            run(player, "ddt ragdoll clear");
            run(player, "ddt ragdoll lifetime 25");
            int result = run(player, "ddt ragdoll spawn dawnduskterminal:ghastfruity 1 " + engine());
            helper.assertTrue(result == 1, "spawn 指令应接受恶果");
            helper.runAfterDelay(6, () -> {
                List<RagdollCorpseEntity> corpses = helper.getLevel()
                        .getEntitiesOfClass(
                                RagdollCorpseEntity.class,
                                AABB.ofSize(helper.absoluteVec(new Vec3(7.5, 6, 7.5)), 24, 20, 24));
                helper.assertTrue(corpses.size() == 1, "恶果应生成一具尸体，实际：" + corpses.size());
                RagdollCorpseEntity corpse = corpses.getFirst();
                RagdollTestEngine.requireBound(helper, corpse);
                helper.assertTrue(corpse.getType() == GhastFruityCorpse.TYPE.get(), "应生成恶果尸体类型");
                helper.assertTrue(corpse.skeleton() == RagdollSkeleton.GHAST_FRUITY, "应使用恶果骨架");
                run(player, "ddt ragdoll clear");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_command_errors", timeoutTicks = 80)
    public static void invalidArgumentsAndPermissionAreRejected(GameTestHelper helper) {
        helper.runAtTickTime(1, () -> {
            setFloor(helper);
            FakePlayer player = commandPlayer(helper);
            run(player, "ddt ragdoll clear");
            helper.assertTrue(run(player, "ddt ragdoll lifetime 0") == 0, "0 秒不是合法寿命");
            helper.assertTrue(
                    RagdollPhysicsWorld.lifetimeSeconds() == RagdollPhysicsWorld.DEFAULT_LIFETIME_SECONDS,
                    "非法寿命不得修改会话寿命");
            helper.assertTrue(run(player, "ddt ragdoll spawn minecraft:pig 1 " + engine()) == 0, "不支持的生物应被拒绝");
            helper.assertTrue(run(player, "ddt ragdoll spawn dawnduskterminal:missing 1 " + engine()) == 0, "未知生物应被拒绝");
            helper.assertTrue(
                    run(player, "ddt ragdoll spawn dawnduskterminal:forest_ranger 1 unknown") == 0, "未知引擎应被拒绝");
            helper.assertTrue(RagdollPhysicsWorld.countAll() == 0, "被拒绝的指令不得生成尸体");
            helper.assertTrue(
                    rejectedBySyntax(player, "ddt ragdoll spawn dawnduskterminal:forest_ranger 0 " + engine()),
                    "数量 0 应被参数范围拒绝");
            helper.assertTrue(
                    rejectedBySyntax(player, "ddt ragdoll spawn dawnduskterminal:forest_ranger 65 " + engine()),
                    "数量 65 应被参数范围拒绝");
            helper.assertTrue(rejectedBySyntax(player, "ddt ragdoll lifetime -2"), "小于 -1 的寿命应被拒绝");
            helper.assertTrue(rejectedByPermission(player, "ddt ragdoll count"), "普通权限不得执行管理指令");
            helper.assertTrue(run(player, "ddt ragdoll lifetime 25") == 1, "寿命应可恢复为默认值");
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_command_engines", timeoutTicks = 120)
    public static void threeEnginesCoexistInSameDimension(GameTestHelper helper) {
        helper.runAtTickTime(1, () -> {
            setFloor(helper);
            FakePlayer player = commandPlayer(helper);
            run(player, "ddt ragdoll clear");
            run(player, "ddt ragdoll lifetime 25");
            player.setPos(helper.absoluteVec(new Vec3(4, 3, 4)));
            helper.assertTrue(
                    run(player, "ddt ragdoll spawn dawnduskterminal:forest_ranger 1 jolt") == 1, "jolt 投放应入队");
            helper.runAfterDelay(2, () -> {
                player.setPos(helper.absoluteVec(new Vec3(7, 3, 7)));
                helper.assertTrue(
                        run(player, "ddt ragdoll spawn dawnduskterminal:forest_ranger 1 rapier") == 1, "rapier 投放应入队");
                helper.runAfterDelay(2, () -> {
                    player.setPos(helper.absoluteVec(new Vec3(10, 3, 10)));
                    helper.assertTrue(
                            run(player, "ddt ragdoll spawn dawnduskterminal:forest_ranger 1 frostfleee") == 1,
                            "frostfleee 投放应入队");
                    helper.runAfterDelay(4, () -> {
                        List<RagdollCorpseEntity> corpses =
                                helper.getLevel().getEntitiesOfClass(RagdollCorpseEntity.class, area(helper));
                        helper.assertTrue(corpses.size() == 3, "三个引擎的尸体应同时存在，实际：" + corpses.size());
                        for (RagdollBackend backend : RagdollBackend.values()) {
                            helper.assertTrue(
                                    RagdollPhysicsWorld.count(backend) == 1,
                                    backend + " 应有一具遗体，实际：" + RagdollPhysicsWorld.count(backend));
                        }
                        run(player, "ddt ragdoll clear");
                        helper.assertTrue(RagdollPhysicsWorld.countAll() == 0, "clear 后不应保留任何引擎的遗体");
                        for (RagdollBackend backend : RagdollBackend.values()) {
                            helper.assertTrue(
                                    RagdollPhysicsWorld.count(backend) == 0, "clear 后 " + backend + " 的遗体数应为零");
                        }
                        helper.succeed();
                    });
                });
            });
        });
    }

    private static FakePlayer commandPlayer(GameTestHelper helper) {
        return commandPlayerAt(helper, new Vec3(7.5, 2.05, 7.5));
    }

    private static FakePlayer commandPlayerAt(GameTestHelper helper, Vec3 position) {
        FakePlayer player =
                new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "corpse-command-test"));
        player.setPos(helper.absoluteVec(position));
        return player;
    }

    private static AABB area(GameTestHelper helper) {
        return AABB.ofSize(helper.absoluteVec(new Vec3(8, 5, 8)), 24, 16, 24);
    }

    private static void setFloor(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(2, 1, 2, 14, 1, 14)) {
            helper.setBlock(pos, Blocks.STONE);
        }
    }

    private static int run(FakePlayer player, String command) {
        try {
            return level(player).getServer().getCommands().getDispatcher().execute(command, source(player, 2));
        } catch (CommandSyntaxException e) {
            throw new AssertionError("指令应可执行：" + command, e);
        }
    }

    private static boolean rejectedBySyntax(FakePlayer player, String command) {
        try {
            level(player).getServer().getCommands().getDispatcher().execute(command, source(player, 2));
            return false;
        } catch (CommandSyntaxException e) {
            return true;
        }
    }

    private static boolean rejectedByPermission(FakePlayer player, String command) {
        try {
            level(player).getServer().getCommands().getDispatcher().execute(command, source(player, 0));
            return false;
        } catch (CommandSyntaxException e) {
            return true;
        }
    }

    private static CommandSourceStack source(FakePlayer player, int permission) {
        return player.createCommandSourceStack().withPermission(permission);
    }

    private static ServerLevel level(FakePlayer player) {
        return (ServerLevel) player.level();
    }
}
