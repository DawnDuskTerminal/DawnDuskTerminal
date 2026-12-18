package com.dawnduskterminal.gametest;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.content.GhastFruity;
import com.dawnduskterminal.modules.creature.content.GhastFruityCorpse;
import com.dawnduskterminal.modules.creature.entity.GhastFruityEntity;
import com.dawnduskterminal.modules.creature.entity.GhastFruityEntity.HeldBlock;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import com.dawnduskterminal.modules.creature.entity.RagdollSkeleton;
import com.dawnduskterminal.modules.creature.entity.RagdollTestEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * 恶果的服务端布娃娃接入：十九段骨架（主体与六组三节飘带）、持块变体外观、
 * 分别从根段下降 0.5 格和首次接地起计时，检查 200 刻后的整具休眠与地形穿透。
 */
@GameTestHolder("dawnduskterminalragdoll")
@PrefixGameTestTemplate(false)
public final class GhastFruityCorpseTests {
    private GhastFruityCorpseTests() {}

    @GameTest(template = "ddt_empty", batch = "fruity_death", timeoutTicks = 200)
    public static void deathSpawnsGhastFruityCorpse(GameTestHelper helper) {
        releaseFinishedCorpses(helper);
        helper.runAfterDelay(3, () -> {
            setFloor(helper);
            GhastFruityEntity fruity = spawnFruity(helper, 7.5, 8.0, 7.5);
            killFruity(helper, fruity);
            helper.runAfterDelay(2, () -> {
                RagdollCorpseEntity corpse = corpseFor(helper, fruity);
                helper.assertTrue(corpse.getType() == GhastFruityCorpse.TYPE.get(), "恶果应生成自有尸体类型");
                helper.assertTrue(corpse.skeleton() == RagdollSkeleton.GHAST_FRUITY, "尸体应使用恶果体型");
                Frame pose = corpse.currentPose();
                helper.assertTrue(pose != null, "首帧应已发布");
                helper.assertTrue(
                        pose.parts().size() == RagdollSkeleton.GHAST_FRUITY.size(),
                        "首帧段数应等于骨架段数，实际：" + pose.parts().size());
                helper.assertTrue(RagdollSkeleton.GHAST_FRUITY.size() == 19, "恶果骨架应为十九段");
                for (int index = 0; index < RagdollSkeleton.GHAST_FRUITY.size(); index++) {
                    helper.assertTrue(pose.part(RagdollSkeleton.GHAST_FRUITY.segment(index)) != null, "缺少段 " + index);
                }
                helper.assertTrue(
                        "Root_spin_M"
                                .equals(RagdollSkeleton.GHAST_FRUITY
                                        .bone(RagdollCorpseEntity.Segment.BODY)
                                        .bone()),
                        "主体应绑定模型骨 Root_spin_M");
                helper.assertTrue(
                        "ribbon_24"
                                .equals(RagdollSkeleton.GHAST_FRUITY
                                        .bone(RagdollCorpseEntity.Segment.RIBBON_24)
                                        .bone()),
                        "末条飘带应绑定模型骨 ribbon_24");
                helper.assertTrue(pose.appearance() == 0, "普通恶果的 appearance 应为 0，实际：" + pose.appearance());
                fruity.discard();
                corpse.discard();
                clearFloor(helper);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "fruity_variant", timeoutTicks = 260)
    public static void heldBlockAndIgnitedAppearancePreserved(GameTestHelper helper) {
        releaseFinishedCorpses(helper);
        helper.runAfterDelay(3, () -> {
            setFloor(helper);
            GhastFruityEntity held = spawnFruity(helper, 7.5, 8.0, 7.5);
            held.setHeldBlock(HeldBlock.ENCASED_FIRE_JET);
            killFruity(helper, held);
            helper.runAfterDelay(2, () -> {
                RagdollCorpseEntity corpse = corpseFor(helper, held);
                helper.assertTrue(
                        corpse.currentPose().appearance() == HeldBlock.ENCASED_FIRE_JET.ordinal(),
                        "持块变体的 appearance 应保留方块序号，实际：" + corpse.currentPose().appearance());
                held.discard();
                corpse.discard();
                helper.runAfterDelay(2, () -> {
                    GhastFruityEntity ignited = spawnFruity(helper, 7.5, 8.0, 7.5);
                    ignited.setHeldBlock(HeldBlock.EXPERIMENT_052);
                    ignited.igniteExperiment052();
                    killFruity(helper, ignited);
                    helper.runAfterDelay(2, () -> {
                        RagdollCorpseEntity second = corpseFor(helper, ignited);
                        int appearance = second.currentPose().appearance();
                        helper.assertTrue(
                                GhastFruityEntity.heldBlockFromAppearance(appearance) == HeldBlock.EXPERIMENT_052,
                                "appearance 低字节应为实验 052 的序号，实际：" + appearance);
                        helper.assertTrue(
                                GhastFruityEntity.isIgnitedAppearance(appearance),
                                "实验 052 点燃标志应保留在 appearance 高位，实际：" + appearance);
                        helper.assertTrue(
                                appearance == GhastFruityEntity.encodeAppearance(HeldBlock.EXPERIMENT_052, true),
                                "点燃外观编码应为 0x104，实际：" + appearance);
                        ignited.discard();
                        second.discard();
                        clearFloor(helper);
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template = "ddt_empty", batch = "fruity_sleep", timeoutTicks = 420)
    public static void fallingCorpseSettlesWithin200Ticks(GameTestHelper helper) {
        releaseFinishedCorpses(helper);
        GhastFruityEntity[] source = new GhastFruityEntity[1];
        double[] start = {Double.NaN};
        helper.runAtTickTime(3, () -> {
            setFloor(helper);
            source[0] = spawnFruity(helper, 7.5, 8.0, 7.5);
            killFruity(helper, source[0]);
        });
        helper.startSequence()
                .thenWaitUntil(() ->
                        helper.assertTrue(corpseOrNull(helper, source[0]) != null, "恶果死亡后应生成尸体，刻：" + helper.getTick()))
                .thenExecute(() ->
                        start[0] = corpseFor(helper, source[0]).currentPose().root().y)
                .thenWaitUntil(() -> helper.assertTrue(
                        corpseOrNull(helper, source[0]) != null
                                && corpseFor(helper, source[0]).currentPose().root().y < start[0] - 0.5,
                        "根段应下降超过 0.5 格，刻：" + helper.getTick()))
                .thenExecute(() -> {
                    long drop = helper.getTick();
                    helper.runAfterDelay(200, () -> checkSleep(helper, corpseFor(helper, source[0]), "根段下降", drop));
                })
                .thenWaitUntil(() -> {
                    var corpse = corpseFor(helper, source[0]);
                    double floor = helper.absolutePos(new BlockPos(7, 2, 7)).getY();
                    helper.assertTrue(
                            RagdollPhysicsWorld.physicsBounds(corpse).minY <= floor + 0.003,
                            "飘带尚未接触地面，刻：" + helper.getTick());
                })
                .thenExecute(() -> {
                    long contact = helper.getTick();
                    helper.runAfterDelay(200, () -> {
                        RagdollCorpseEntity corpse = corpseFor(helper, source[0]);
                        checkSleep(helper, corpse, "首次接地", contact);
                        corpse.discard();
                        clearFloor(helper);
                        helper.succeed();
                    });
                });
    }

    private static void checkSleep(GameTestHelper helper, RagdollCorpseEntity corpse, String event, long start) {
        boolean sleeping = RagdollPhysicsWorld.isSleeping(corpse);
        double terrain = RagdollPhysicsWorld.maxOverlap(corpse, false);
        DawnDuskTerminal.LOGGER.info(
                "FRUITY_SLEEP event={} start={} tick={} sleeping={} overlap={}",
                event,
                start,
                helper.getTick(),
                sleeping,
                terrain);
        helper.assertTrue(helper.getTick() == start + 200, "休眠检查时刻错误：" + event);
        helper.assertTrue(sleeping, event + "后 200 刻内应进入物理休眠");
        helper.assertTrue(terrain < 0.04, "休眠后地形穿透超限：" + terrain);
    }

    private static void setFloor(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(3, 1, 3, 12, 1, 12)) {
            helper.setBlock(pos, Blocks.STONE);
        }
    }

    private static void clearFloor(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(3, 1, 3, 12, 1, 12)) {
            helper.setBlock(pos, Blocks.AIR);
        }
    }

    private static GhastFruityEntity spawnFruity(GameTestHelper helper, double x, double y, double z) {
        GhastFruityEntity fruity = helper.spawn(GhastFruity.GHASTFRUITY.get(), new Vec3(x, y, z));
        fruity.setNoAi(true);
        return fruity;
    }

    private static void killFruity(GameTestHelper helper, GhastFruityEntity fruity) {
        fruity.hurt(helper.getLevel().damageSources().genericKill(), 1000);
        // 夹具确定性：致死伤害附带随机方向的击退，清零来源速度，物理求解本身不做限制。
        fruity.setDeltaMovement(Vec3.ZERO);
        helper.assertTrue(fruity.isDeadOrDying(), "恶果死亡未生效");
    }

    private static RagdollCorpseEntity corpseOrNull(GameTestHelper helper, Entity source) {
        if (source == null) return null;
        AABB area = AABB.ofSize(helper.absoluteVec(new Vec3(7.5, 5, 7.5)), 24, 20, 24);
        List<RagdollCorpseEntity> matches = helper.getLevel()
                .getEntitiesOfClass(
                        RagdollCorpseEntity.class,
                        area,
                        corpse -> corpse.currentPose() != null
                                && corpse.currentPose().source().equals(source.getUUID()));
        return matches.size() == 1 ? matches.getFirst() : null;
    }

    private static RagdollCorpseEntity corpseFor(GameTestHelper helper, Entity source) {
        RagdollCorpseEntity corpse = corpseOrNull(helper, source);
        helper.assertTrue(corpse != null, "每次死亡应只生成一具尸体，刻：" + helper.getTick());
        RagdollTestEngine.requireBound(helper, corpse);
        return corpse;
    }

    private static void releaseFinishedCorpses(GameTestHelper helper) {
        AABB whole = new AABB(-3.0E7, -1.0E4, -3.0E7, 3.0E7, 1.0E4, 3.0E7);
        for (RagdollCorpseEntity stray : helper.getLevel().getEntitiesOfClass(RagdollCorpseEntity.class, whole)) {
            stray.discard();
        }
    }
}
