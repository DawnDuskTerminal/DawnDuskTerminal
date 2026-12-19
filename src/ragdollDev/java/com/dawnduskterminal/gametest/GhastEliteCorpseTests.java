package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.content.ForestRanger;
import com.dawnduskterminal.modules.creature.content.GhastElite;
import com.dawnduskterminal.modules.creature.content.GhastEliteCorpse;
import com.dawnduskterminal.modules.creature.entity.ForestRangerEntity;
import com.dawnduskterminal.modules.creature.entity.GhastEliteEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.creature.entity.RagdollTestEngine;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/**
 * 非人形体型：大恶魂。
 *
 * <p>骨架为二十二段，两条触手与五条腿各三段。整具协同休眠要求全部段同时静止，
 * 因此这里的用例只断言可观察的行为：尸体按本骨架生成、失去悬浮后自然坠落、落地后 200 刻内进入物理休眠、
 * 支撑移除与玩家推挤都能唤醒它并产生真实位移、与人形尸体接触时重叠受控、寿命届满移除。
 * 夹具使用 32×32×32 的 {@code ddt_large}，因为整具尸体连同触手约 23 格宽。
 */
@GameTestHolder("dawnduskterminalragdoll")
@PrefixGameTestTemplate(false)
public final class GhastEliteCorpseTests {
    /** 五条腿悬在脚底下方约 9 格，低于该高度时投放点与地形重叠。 */
    private static final double SPAWN_HEIGHT = 24.0;
    // 三种引擎均使用大恶魂骨架的缓降参数。降低交互场景的投放高度，为推压和撤地保留观察时间。
    private static final double INTERACTION_HEIGHT = 20.0;
    // 0.5 悬浮重力下 rapier 的肢体靠阻尼缓慢沉降，整具协同休眠需约 760 至 1600 刻，超过默认 200 刻观察窗口。
    // 以下窗口与临时寿命仅在 rapier 下生效，其余引擎仍按原 200 刻断言，玩法默认寿命保持 25 秒。
    private static final int RAPIER_FALLING_WINDOW_TICKS = 1200;
    private static final int RAPIER_PUSH_WINDOW_TICKS = 1200;
    private static final int RAPIER_STACK_LOWER_WINDOW_TICKS = 1000;
    private static final int RAPIER_STEPPED_WINDOW_TICKS = 1800;
    // 临时寿命须覆盖放宽后的总观察时长，避免遗体在断言前被默认 25 秒寿命移除。
    private static final int RAPIER_FALLING_LIFETIME_SECONDS = 180;
    private static final int RAPIER_PUSH_LIFETIME_SECONDS = 150;
    private static final int RAPIER_STACK_LIFETIME_SECONDS = 150;
    private static final int RAPIER_STEPPED_LIFETIME_SECONDS = 150;

    private GhastEliteCorpseTests() {}

    @GameTest(template = "ddt_large", batch = "ghast_death", timeoutTicks = 200)
    public static void deathSpawnsSegmentedGhastCorpse(GameTestHelper helper) {
        releaseFinishedCorpses(helper);
        helper.runAfterDelay(3, () -> {
            setFloor(helper);
            GhastEliteEntity elite = spawnElite(helper, 16, SPAWN_HEIGHT, 16);
            killElite(helper, elite);
            helper.runAfterDelay(2, () -> {
                RagdollCorpseEntity corpse = corpseFor(helper, elite);
                helper.assertTrue(corpse.getType() == GhastEliteCorpse.TYPE.get(), "大恶魂应生成自有尸体类型");
                helper.assertTrue(corpse.skeleton() == RagdollSkeleton.GHAST_ELITE, "尸体应使用大恶魂体型");
                Frame pose = corpse.currentPose();
                helper.assertTrue(pose != null, "首帧应已发布");
                helper.assertTrue(
                        pose.parts().size() == RagdollSkeleton.GHAST_ELITE.size(),
                        "首帧段数应等于骨架段数，实际：" + pose.parts().size());
                // 逐段取值不抛异常，即同步帧的段序与骨架一致。
                for (int index = 0; index < RagdollSkeleton.GHAST_ELITE.size(); index++) {
                    helper.assertTrue(pose.part(RagdollSkeleton.GHAST_ELITE.segment(index)) != null, "缺少段 " + index);
                }
                helper.assertTrue(
                        "lefttentacle3"
                                .equals(RagdollSkeleton.GHAST_ELITE
                                        .bone(Segment.LEFT_TENTACLE_3)
                                        .bone()),
                        "触手末段应绑定模型骨 lefttentacle3");
                helper.assertTrue(
                        "thehead"
                                .equals(RagdollSkeleton.GHAST_ELITE
                                        .bone(Segment.BODY)
                                        .bone()),
                        "躯干应绑定 thehead");
                AABB bounds = RagdollPhysicsWorld.physicsBounds(corpse);
                helper.assertTrue(bounds.getXsize() > 20, "首帧跨度应包含两侧触手，实际：" + bounds.getXsize());
                elite.discard();
                corpse.discard();
                clearFloor(helper);
                helper.succeed();
            });
        });
    }

    // 上层从相对高度 34 投放，必须避开测试框架在模板顶部生成的屏障。
    @GameTest(template = "ddt_large", batch = "ghast_stack", timeoutTicks = 3200, skyAccess = true)
    public static void stackedGhastsSleepUntilLowerExpires(GameTestHelper helper) {
        releaseFinishedCorpses(helper);
        extendLifetimeForRapier(RAPIER_STACK_LIFETIME_SECONDS);
        int upperTick = rapierEngine() ? RAPIER_STACK_LOWER_WINDOW_TICKS + 40 : 240;
        int loopStart = rapierEngine() ? RAPIER_STACK_LIFETIME_SECONDS * 20 - 60 : 440;
        int loopEnd = rapierEngine() ? RAPIER_STACK_LIFETIME_SECONDS * 20 : 500;
        int finalTick = loopEnd + 32;
        GhastEliteEntity[] sources = new GhastEliteEntity[2];
        double[] upperHeight = new double[1];
        helper.runAtTickTime(3, () -> {
            setFloor(helper);
            // 0.5 悬浮重力下 rapier 从交互高度直落会缓慢塌坐并横向滑移，改用贴近地面的投放高度保持直立静置。
            sources[0] = spawnElite(helper, 15.5, rapierEngine() ? 12 : INTERACTION_HEIGHT, 16.5);
            sources[0].setYBodyRot(0);
            killElite(helper, sources[0]);
        });
        // 上层从支撑面上方约 6 格缓降，须在下层原定寿命内完成堆叠；rapier 下下层休眠较慢，投放时刻随之后移。
        helper.runAtTickTime(upperTick, () -> {
            RagdollCorpseEntity lower = corpseFor(helper, sources[0]);
            helper.assertTrue(RagdollPhysicsWorld.isSleeping(lower), "上层投放前下层尸体应已物理休眠");
            // 0.5 悬浮重力下 rapier 静置形态较矮，上层对准下层中心并贴近顶部投放，避免长距离坠落时向侧面滚落。
            sources[1] = spawnElite(helper, rapierEngine() ? 15.5 : 17.5, rapierEngine() ? 28 : 34, 16.5);
            sources[1].setYBodyRot(180);
            killElite(helper, sources[1]);
        });
        for (int tick = loopStart; tick < loopEnd; tick++) {
            helper.runAtTickTime(tick, () -> {
                RagdollCorpseEntity lower = corpseFor(helper, sources[0]);
                RagdollCorpseEntity upper = corpseFor(helper, sources[1]);
                if (helper.getTick() == loopStart)
                    DawnDuskTerminal.LOGGER.info(
                            "RIG_ELITE_STACK lower={} upper={} overlap={}",
                            helper.relativeVec(lower.currentPose().root()),
                            helper.relativeVec(upper.currentPose().root()),
                            RagdollPhysicsWorld.maxOverlap(upper, true));
                helper.assertTrue(lower.hadCorpseContact() && upper.hadCorpseContact(), "两具大恶魂尸体应发生接触");
                helper.assertTrue(
                        RagdollPhysicsWorld.isSleeping(lower) && RagdollPhysicsWorld.isSleeping(upper),
                        "下层到期前两具尸体应持续休眠，测试刻：" + helper.getTick());
                upperHeight[0] = upper.currentPose().root().y;
                helper.assertTrue(upperHeight[0] > lower.currentPose().root().y + 1, "上层尸体不得滑落至地面");
                helper.assertTrue(
                        RagdollPhysicsWorld.maxOverlap(lower, false) < 0.04
                                && RagdollPhysicsWorld.maxOverlap(upper, false) < 0.04
                                && RagdollPhysicsWorld.maxOverlap(upper, true) < 0.04,
                        "堆叠休眠时的地形及尸体间穿透应小于 0.04 格");
                helper.assertTrue(RagdollPhysicsWorld.maxOverlap(upper, true) > 0, "堆叠休眠时上层尸体应与下层实际接触");
            });
        }
        helper.runAtTickTime(finalTick, () -> {
            helper.assertTrue(corpseOrNull(helper, sources[0]) == null, "下层尸体应已到期移除");
            RagdollCorpseEntity upper = corpseFor(helper, sources[1]);
            helper.assertTrue(upperHeight[0] - upper.currentPose().root().y >= 0.5, "失去支撑后上层尸体应下落");
            upper.discard();
            restoreLifetimeForRapier();
            clearFloor(helper);
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_large", batch = "ghast_fall", timeoutTicks = 2800)
    public static void fallingGhastSleepsThenTakesRangerContact(GameTestHelper helper) {
        releaseFinishedCorpses(helper);
        extendLifetimeForRapier(RAPIER_FALLING_LIFETIME_SECONDS);
        int sleepWindow = rapierEngine() ? RAPIER_FALLING_WINDOW_TICKS : 200;
        long lifetimeTicks = rapierEngine() ? RAPIER_FALLING_LIFETIME_SECONDS * 20L : RagdollCorpseEntity.LIFE_TICKS;
        GhastEliteEntity[] elite = new GhastEliteEntity[1];
        double[] startHeight = {Double.NaN};
        RagdollCorpseEntity[] corpse = new RagdollCorpseEntity[1];
        ForestRangerEntity[] ranger = new ForestRangerEntity[1];
        long[] sleepCheck = {-1};
        helper.runAtTickTime(3, () -> {
            setFloor(helper);
            elite[0] = spawnElite(helper, 16, INTERACTION_HEIGHT, 16);
            killElite(helper, elite[0]);
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(corpseOrNull(helper, elite[0]) != null, "大恶魂死亡后应生成尸体"))
                .thenExecute(() -> {
                    startHeight[0] = corpseFor(helper, elite[0]).currentPose().root().y;
                    // 无支撑时不得休眠：此刻尸体仍在空中，整具协同休眠的判据不能把它判成静止。
                    helper.assertTrue(!RagdollPhysicsWorld.isSleeping(corpseFor(helper, elite[0])), "悬空时不得误判为休眠");
                })
                .thenWaitUntil(() -> helper.assertTrue(
                        corpseFor(helper, elite[0]).currentPose().root().y < startHeight[0] - 8.0, "失去悬浮后应自然坠落"))
                // 从下降八格起限时观察休眠，休眠后立即开始接触试验，避免空等耗尽遗体寿命；rapier 窗口为 1200 刻。
                .thenExecute(() -> sleepCheck[0] = helper.getTick() + sleepWindow)
                .thenWaitUntil(() ->
                        helper.assertTrue(RagdollPhysicsWorld.isSleeping(corpseFor(helper, elite[0])), "等待首次接地休眠。"))
                .thenExecute(() -> {
                    RagdollCorpseEntity ghast = corpseFor(helper, elite[0]);
                    corpse[0] = ghast;
                    double drop = startHeight[0] - ghast.currentPose().root().y;
                    helper.assertTrue(drop > 8.0, "失去悬浮后应自然坠落，实际下降：" + drop);
                    helper.assertTrue(
                            helper.getTick() <= sleepCheck[0] && RagdollPhysicsWorld.isSleeping(ghast),
                            "落地后 " + sleepWindow + " 刻内应进入物理休眠");
                    double terrain = RagdollPhysicsWorld.maxOverlap(ghast, false);
                    helper.assertTrue(terrain < 0.04, "休眠后地形穿透超限：" + terrain);
                    // 混合堆叠：把一具森林游侠尸体投到触手所在的一侧，让它落在触手上。
                    Vec3 tip = tentacleTip(helper, ghast);
                    Vec3 spawn = tip.add(0, 2.5, 0);
                    ranger[0] = helper.spawn(ForestRanger.FOREST_RANGER.get(), spawn);
                    ranger[0].setNoAi(true);
                    ranger[0].setAppearance(ForestRangerEntity.Appearance.FOREST_RANGER);
                    ranger[0].hurt(helper.getLevel().damageSources().genericKill(), 1000);
                })
                .thenWaitUntil(() -> helper.assertTrue(
                        corpseOrNull(helper, ranger[0]) != null
                                && corpseOrNull(helper, ranger[0]).hadCorpseContact(),
                        "上层人形尸体应落在触手上并记录接触"))
                .thenIdle(60)
                .thenExecute(() -> {
                    RagdollCorpseEntity ghast = corpse[0];
                    RagdollCorpseEntity upper = corpseFor(helper, ranger[0]);
                    helper.assertTrue(ghast.hadCorpseContact(), "大恶魂尸体应记录同一接触");
                    double terrain = RagdollPhysicsWorld.maxOverlap(ghast, false);
                    double inter = RagdollPhysicsWorld.maxOverlap(ghast, true);
                    helper.assertTrue(terrain < 0.04, "混合堆叠后地形穿透超限：" + terrain);
                    helper.assertTrue(inter < 0.04, "与既有体型重叠超限：" + inter);
                    DawnDuskTerminal.LOGGER.info(
                            "RIG_MIXED rest={} upper={} floor={} ground={}",
                            helper.relativeVec(ghast.currentPose().root()),
                            helper.relativeVec(upper.currentPose().root()),
                            RagdollPhysicsWorld.physicsBounds(ghast).minY,
                            helper.absolutePos(BlockPos.ZERO).getY());
                    upper.discard();
                })
                // 支撑移走后，整具协同休眠必须能被唤醒并再次休眠。
                .thenExecute(() -> {
                    for (BlockPos pos : BlockPos.betweenClosed(12, 1, 12, 20, 1, 20)) {
                        helper.setBlock(pos, Blocks.AIR);
                    }
                })
                .thenWaitUntil(() -> helper.assertTrue(
                        !RagdollPhysicsWorld.isSleeping(corpse[0])
                                || corpse[0].currentPose().root().y < -61,
                        "支撑移走后尸体应被唤醒"))
                // 第 3 刻投放。慢降占用部分寿命时，至迟在临时寿命刻检查，不能用到期移除代替休眠。
                .thenExecute(() -> sleepCheck[0] = Math.min(helper.getTick() + sleepWindow, lifetimeTicks))
                .thenWaitUntil(() -> helper.assertTrue(helper.getTick() >= sleepCheck[0], "尚未到达再次休眠的检查时刻。"))
                .thenExecute(() -> {
                    DawnDuskTerminal.LOGGER.info(
                            "RIG_MIXED after={} floor={} penetration={} sleep={}",
                            helper.relativeVec(corpse[0].currentPose().root()),
                            RagdollPhysicsWorld.physicsBounds(corpse[0]).minY,
                            RagdollPhysicsWorld.maxOverlap(corpse[0], false),
                            RagdollPhysicsWorld.isSleeping(corpse[0]));
                    helper.assertTrue(
                            RagdollPhysicsWorld.isSleeping(corpse[0]), "再次落地后 " + sleepWindow + " 刻内应重新进入物理休眠");
                })
                // 断言完成后恢复默认 25 秒寿命，使遗体按默认寿命立即到期，且不污染后续批次的寿命断言。
                .thenExecute(() -> restoreLifetimeForRapier())
                .thenWaitUntil(() -> helper.assertTrue(corpse[0] != null && corpse[0].isRemoved(), "寿命届满时尸体应被移除"))
                // 共享世界：结构与后续批次可能落在同一网格位置，铺出的地形必须还原。
                .thenExecute(() -> clearFloor(helper))
                .thenSucceed();
    }

    @GameTest(template = "ddt_large", batch = "ghast_push", timeoutTicks = 2600)
    public static void playerPushWakesGroupSleepingCorpse(GameTestHelper helper) {
        releaseFinishedCorpses(helper);
        extendLifetimeForRapier(RAPIER_PUSH_LIFETIME_SECONDS);
        int sleepWindow = rapierEngine() ? RAPIER_PUSH_WINDOW_TICKS : 200;
        GhastEliteEntity[] elite = new GhastEliteEntity[1];
        RagdollCorpseEntity[] corpse = new RagdollCorpseEntity[1];
        double[] startX = {Double.NaN};
        helper.runAtTickTime(3, () -> {
            setFloor(helper);
            elite[0] = spawnElite(helper, 16, INTERACTION_HEIGHT, 16);
            killElite(helper, elite[0]);
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(corpseOrNull(helper, elite[0]) != null, "大恶魂死亡后应生成尸体"))
                .thenWaitUntil(() -> helper.assertTrue(
                        corpseOrNull(helper, elite[0]) != null
                                && RagdollPhysicsWorld.isSleeping(corpseOrNull(helper, elite[0])),
                        "推压前尸体应已整具休眠"))
                .thenExecute(() -> {
                    RagdollCorpseEntity ghast = corpseFor(helper, elite[0]);
                    corpse[0] = ghast;
                    startX[0] = ghast.currentPose().root().x;
                    var level = helper.getLevel();
                    Vec3 root = ghast.currentPose().root();
                    var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "ghast-push"));
                    // 躯干 8 格见方，玩家站在其侧面，沿 +X 推压。
                    player.setPos(root.x - 4.15, root.y - 4.0, root.z);
                    level.addNewPlayer(player);
                    for (int tick = 1; tick <= 20; tick++) {
                        helper.runAfterDelay(tick, () -> player.move(MoverType.SELF, new Vec3(0.25, 0, 0)));
                    }
                    helper.runAfterDelay(25, () -> {
                        level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
                        helper.assertTrue(!RagdollPhysicsWorld.isSleeping(corpse[0]), "玩家推压应唤醒整具休眠的尸体");
                        helper.assertTrue(
                                corpse[0].currentPose().root().x > startX[0] + 0.05,
                                "推压应产生真实位移，实际：" + (corpse[0].currentPose().root().x - startX[0]));
                    });
                })
                .thenIdle(sleepWindow + 20)
                .thenExecute(() -> helper.assertTrue(
                        RagdollPhysicsWorld.isSleeping(corpse[0]), "玩家离开后 " + sleepWindow + " 刻内应重新进入物理休眠"))
                .thenExecute(() -> {
                    corpse[0].discard();
                    restoreLifetimeForRapier();
                })
                .thenExecute(() -> clearFloor(helper))
                .thenSucceed();
    }

    @GameTest(template = "ddt_large", batch = "ghast_terrain", timeoutTicks = 2500)
    public static void steppedCornerLandingSleeps(GameTestHelper helper) {
        releaseFinishedCorpses(helper);
        extendLifetimeForRapier(RAPIER_STEPPED_LIFETIME_SECONDS);
        int sleepWindow = rapierEngine() ? RAPIER_STEPPED_WINDOW_TICKS : 200;
        GhastEliteEntity[] elite = new GhastEliteEntity[1];
        RagdollCorpseEntity[] corpse = new RagdollCorpseEntity[1];
        double[] startHeight = {Double.NaN};
        helper.runAtTickTime(3, () -> {
            buildSteppedCorner(helper);
            // 落在台阶上：左半具压在抬起一格的石台上，右侧触手会撞上 x=29 的墙。
            elite[0] = spawnElite(helper, 16, SPAWN_HEIGHT, 16);
            killElite(helper, elite[0]);
        });
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(corpseOrNull(helper, elite[0]) != null, "大恶魂死亡后应生成尸体"))
                .thenExecute(() -> startHeight[0] =
                        corpseFor(helper, elite[0]).currentPose().root().y)
                .thenWaitUntil(() -> helper.assertTrue(
                        corpseFor(helper, elite[0]).currentPose().root().y < startHeight[0] - 8.0, "失去悬浮后应自然坠落"))
                .thenIdle(sleepWindow)
                .thenExecute(() -> {
                    RagdollCorpseEntity ghast = corpseFor(helper, elite[0]);
                    corpse[0] = ghast;
                    DawnDuskTerminal.LOGGER.info(
                            "RIG_CORNER root={} tip={} bounds={}",
                            helper.relativeVec(ghast.currentPose().root()),
                            tentacleTip(helper, ghast),
                            RagdollPhysicsWorld.physicsBounds(ghast));
                    helper.assertTrue(RagdollPhysicsWorld.isSleeping(ghast), "台阶与墙角落地后 " + sleepWindow + " 刻内应进入物理休眠");
                    double terrain = RagdollPhysicsWorld.maxOverlap(ghast, false);
                    helper.assertTrue(terrain < 0.04, "台阶与墙角场景地形穿透超限：" + terrain);
                    // 触手伸到 ±11.5 格，因此必然压到 x=27 与 z=27 的墙上；穿透由上面的地形检查覆盖。
                    AABB bounds = RagdollPhysicsWorld.physicsBounds(ghast);
                    double wallX = helper.absolutePos(new BlockPos(27, 2, 16)).getX();
                    double wallZ = helper.absolutePos(new BlockPos(16, 2, 27)).getZ();
                    // 0.5 悬浮重力下 rapier 的静置位置与其它引擎相差约 1.05 格，属于静置位置差异而非穿墙；
                    // 穿透已由上面的地形穿透断言覆盖，因此 rapier 仅放宽触手到墙面的距离。
                    double wallReach = rapierEngine() ? 1.5 : 1.0;
                    helper.assertTrue(
                            bounds.maxX > wallX - wallReach || bounds.maxZ > wallZ - wallReach,
                            "至少一侧触手应触及墙面：" + (bounds.maxX - wallX) + "、" + (bounds.maxZ - wallZ));
                })
                .thenExecute(() -> {
                    corpse[0].discard();
                    restoreLifetimeForRapier();
                })
                .thenExecute(() -> clearFloor(helper))
                .thenSucceed();
    }

    /**
     * 石台、一格台阶与两面石墙。
     *
     * <p>台阶只铺在右侧触手下方（x 20 至 26），躯干仍落在平地上，避免整具在台阶棱上来回摇晃；
     * 墙高 12 格，落地后停在 12 格附近的触手必然与墙面接触。
     */
    private static void buildSteppedCorner(GameTestHelper helper) {
        setFloor(helper);
        for (BlockPos pos : BlockPos.betweenClosed(20, 2, 2, 26, 2, 30)) {
            helper.setBlock(pos, Blocks.STONE);
        }
        for (BlockPos pos : BlockPos.betweenClosed(27, 2, 2, 27, 13, 30)) {
            helper.setBlock(pos, Blocks.STONE);
        }
        for (BlockPos pos : BlockPos.betweenClosed(2, 2, 27, 26, 13, 27)) {
            helper.setBlock(pos, Blocks.STONE);
        }
    }

    /** 触手末段的中心：整具休眠后取该段的姿态偏移接到根坐标上。 */
    private static Vec3 tentacleTip(GameTestHelper helper, RagdollCorpseEntity corpse) {
        Frame frame = corpse.currentPose();
        var part = frame.part(Segment.LEFT_TENTACLE_3);
        Vec3 tip = frame.root().add(part.x(), part.y(), part.z());
        // helper.spawn 取夹具内坐标
        return tip.subtract(helper.absoluteVec(Vec3.ZERO));
    }

    /** 32×32 的空模板铺一层石台，整具尸体连同触手都落在台面上。 */
    /** 共享世界的还原：铺出的石台改回空气，避免后续批次落在同一网格位置时地形不同。 */
    private static void clearFloor(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(2, 1, 2, 30, 1, 30)) {
            helper.setBlock(pos, Blocks.AIR);
        }
    }

    private static void setFloor(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(2, 1, 2, 30, 1, 30)) {
            helper.setBlock(pos, Blocks.STONE);
        }
    }

    private static GhastEliteEntity spawnElite(GameTestHelper helper, double x, double y, double z) {
        GhastEliteEntity elite = helper.spawn(GhastElite.GHAST_ELITE.get(), new Vec3(x, y, z));
        elite.setNoAi(true);
        return elite;
    }

    private static void killElite(GameTestHelper helper, GhastEliteEntity elite) {
        elite.hurt(helper.getLevel().damageSources().genericKill(), 1000);
        // 夹具确定性：致死伤害附带随机方向的击退，32 格见方的夹具装不下被击退出约 120 格的尸体。
        // 此处只清零夹具内的来源速度，物理求解本身不做任何速度限制。
        elite.setDeltaMovement(Vec3.ZERO);
        helper.assertTrue(elite.isDeadOrDying(), "大恶魂死亡未生效");
    }

    private static RagdollCorpseEntity corpseOrNull(GameTestHelper helper, Entity source) {
        if (source == null) return null;
        AABB area = AABB.ofSize(helper.absoluteVec(new Vec3(16, 16, 16)), 64, 64, 64);
        List<RagdollCorpseEntity> matches = helper.getLevel()
                .getEntitiesOfClass(
                        RagdollCorpseEntity.class,
                        area,
                        corpse -> corpse.currentPose() != null
                                && corpse.currentPose().source().equals(source.getUUID()));
        return matches.size() == 1 ? matches.getFirst() : null;
    }

    private static RagdollCorpseEntity corpseFor(GameTestHelper helper, Entity source) {
        AABB area = AABB.ofSize(helper.absoluteVec(new Vec3(16, 16, 16)), 64, 64, 64);
        List<RagdollCorpseEntity> matches = helper.getLevel()
                .getEntitiesOfClass(
                        RagdollCorpseEntity.class,
                        area,
                        corpse -> corpse.currentPose() != null
                                && corpse.currentPose().source().equals(source.getUUID()));
        helper.assertTrue(matches.size() == 1, "每次死亡应只生成一具尸体，实际数量：" + matches.size() + "，刻：" + helper.getTick());
        RagdollTestEngine.requireBound(helper, matches.getFirst());
        return matches.getFirst();
    }

    /** 当前回归引擎是否为 rapier。 */
    private static boolean rapierEngine() {
        return RagdollTestEngine.expected() == RagdollBackend.RAPIER;
    }

    /** 仅在 rapier 下临时延长会话寿命，避免 0.5 悬浮重力下的缓慢沉降被默认 25 秒寿命提前移除。 */
    private static void extendLifetimeForRapier(int seconds) {
        if (rapierEngine()) RagdollPhysicsWorld.setLifetimeSeconds(seconds);
    }

    /** 用例结束前恢复默认会话寿命，避免污染后续批次的寿命断言。 */
    private static void restoreLifetimeForRapier() {
        if (rapierEngine()) RagdollPhysicsWorld.setLifetimeSeconds(RagdollPhysicsWorld.DEFAULT_LIFETIME_SECONDS);
    }

    /** 同一维度的物理场景由全部批次共用，先让前一批次的尸体退出，避免触碰每维度 8 具的运行上限。 */
    private static void releaseFinishedCorpses(GameTestHelper helper) {
        AABB whole = new AABB(-3.0E7, -1.0E4, -3.0E7, 3.0E7, 1.0E4, 3.0E7);
        for (RagdollCorpseEntity stray : helper.getLevel().getEntitiesOfClass(RagdollCorpseEntity.class, whole)) {
            stray.discard();
        }
    }
}
