package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.content.Ghasbigail;
import com.dawnduskterminal.modules.creature.content.GhasbigailCorpse;
import com.dawnduskterminal.modules.creature.content.Ghaslime;
import com.dawnduskterminal.modules.creature.content.GhaslimeCorpse;
import com.dawnduskterminal.modules.creature.content.GhaslimeHatchlingCorpse;
import com.dawnduskterminal.modules.creature.content.Ghayelliupiter;
import com.dawnduskterminal.modules.creature.content.GhayelliupiterCorpse;
import com.dawnduskterminal.modules.creature.entity.GhastFruityEntity.HeldBlock;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("dawnduskterminalragdoll")
@PrefixGameTestTemplate(false)
public final class GhastFamilyCorpseTests {
    private static final Vec3 ORIGIN = new Vec3(16, 16, 16);

    @GameTest(template = "ddt_large", batch = "ghayelliupiter_restore", timeoutTicks = 80)
    public static void ghayelliupiterDeathRestoresCarrier(GameTestHelper helper) {
        // 中腿最低点比来源原点低 22.25 格，须在夹具的地面上方留出完整试放空间。
        var mother = helper.spawn(Ghayelliupiter.MOTHER.get(), new Vec3(16, 24, 16));
        death(helper, mother, GhayelliupiterCorpse.TYPE.get(), RagdollSkeleton.GHAYELLIUPITER, 35, 0);
    }

    @GameTest(template = "ddt_large", batch = "ghasbigail_restore", timeoutTicks = 80)
    public static void ghasbigailDeathNeverInheritsHeldBlock(GameTestHelper helper) {
        var drone = helper.spawn(Ghasbigail.DRONE.get(), ORIGIN);
        drone.setHeldBlock(HeldBlock.ENCASED_FIRE_JET);
        helper.assertTrue(drone.getHeldBlock() == HeldBlock.NONE, "子机不得持有方块。");
        death(helper, drone, GhasbigailCorpse.TYPE.get(), RagdollSkeleton.GHASBIGAIL, 19, 0);
    }

    @GameTest(template = "ddt_large", batch = "ghaslime_medium_restore", timeoutTicks = 80)
    public static void mediumGhaslimeSplitsIntoHatchlings(GameTestHelper helper) {
        var slime = helper.spawn(Ghaslime.ENTITY.get(), ORIGIN);
        slime.setSize(2, true);
        death(helper, slime, GhaslimeCorpse.TYPE.get(), RagdollSkeleton.GHASLIME, 1, 2);
    }

    @GameTest(template = "ddt_large", batch = "ghaslime_large_restore", timeoutTicks = 80)
    public static void largeGhaslimeSplitsIntoMediumSlimes(GameTestHelper helper) {
        var slime = helper.spawn(Ghaslime.ENTITY.get(), ORIGIN);
        slime.setSize(4, true);
        death(helper, slime, GhaslimeCorpse.TYPE.get(), RagdollSkeleton.GHASLIME, 1, 4);
    }

    @GameTest(template = "ddt_large", batch = "ghaslime_hatchling_restore", timeoutTicks = 80)
    public static void legacyConversionCreatesCorpseOnlyOnHatchlingDeath(GameTestHelper helper) {
        var legacy = helper.spawn(Ghaslime.ENTITY.get(), ORIGIN);
        legacy.setNoAi(true);
        legacy.setSize(1, true);
        legacy.setHealth(2);
        helper.runAfterDelay(3, () -> {
            var level = helper.getLevel();
            var area = AABB.ofSize(helper.absoluteVec(ORIGIN), 30, 30, 30);
            var children = level.getEntitiesOfClass(GhaslimeHatchling.class, area);
            helper.assertTrue(
                    legacy.isRemoved()
                            && children.size() == 1
                            && children.getFirst().getHealth() == 2,
                    "旧存档中的一号史莱姆应转换为一只保留生命值的幼体。");
            helper.assertTrue(
                    level.getEntitiesOfClass(RagdollCorpseEntity.class, area).isEmpty(), "活体转换不得产生遗体。");
            death(
                    helper,
                    children.getFirst(),
                    GhaslimeHatchlingCorpse.TYPE.get(),
                    RagdollSkeleton.GHASLIME_HATCHLING,
                    1,
                    0);
        });
    }

    private static void death(
            GameTestHelper helper,
            Mob source,
            EntityType<RagdollCorpseEntity> type,
            RagdollSkeleton base,
            int count,
            int appearance) {
        var level = helper.getLevel();
        var area = AABB.ofSize(helper.absoluteVec(ORIGIN), 32, 32, 32);
        source.setNoAi(true);
        source.setNoGravity(true);
        source.yBodyRot = source.yBodyRotO = 0;
        source.hurt(level.damageSources().genericKill(), 1000);
        source.setDeltaMovement(Vec3.ZERO);
        helper.assertTrue(source.isDeadOrDying(), "致命伤未生效：" + base.id());
        helper.runAfterDelay(1, () -> {
            var corpse = unique(helper, area, source, type, base, count, appearance);
            var first = corpse.currentPose();
            var archive = new RagdollArchive(new CompoundTag());
            archive.select(corpse);
            var saved = archive.save(new CompoundTag(), level.registryAccess());
            helper.assertTrue(
                    saved.getCompound(source.getUUID().toString())
                            .getString("skeleton")
                            .equals(base.id()),
                    "存档骨架标识不符：" + base.id());
            // 必须在来源移除时检查分裂，否则一号子代可在下一刻通过旧存档转换掩盖分裂错误。
            var sequence = helper.startSequence();
            sequence.thenWaitUntil(() -> helper.assertTrue(source.isRemoved(), "来源尚未移除：" + base.id()));
            sequence.thenExecute(() -> {
                if (source instanceof GhaslimeEntity slime) checkSplit(helper, area, slime);
                helper.assertTrue(
                        unique(helper, area, source, type, base, count, appearance) == corpse
                                && corpse.currentPose().root().y < first.root().y,
                        "来源移除后应保留同一具下落的遗体：" + base.id());
                corpse.discard();
                helper.runAfterDelay(2, () -> {
                    helper.assertTrue(RagdollPhysicsWorld.boundEngine(corpse) == null, "删除遗体后未释放刚体绑定。");
                    var loaded = new RagdollArchive(saved.copy());
                    loaded.restore(level);
                    loaded.restore(level);
                    var restored = unique(helper, area, source, type, base, count, appearance);
                    helper.assertTrue(
                            restored != corpse
                                    && level.getEntity(corpse.getUUID()) == restored
                                    && restored.currentPose().root().distanceTo(first.root()) < 0.001,
                            "重复恢复后遗体的标识或位置不符：" + base.id());
                    restored.discard();
                    DawnDuskTerminal.LOGGER.info(
                            "RAGDOLL_FAMILY {} appearance={} parts={} death=1 restored=1",
                            base.id(),
                            appearance,
                            count);
                    helper.succeed();
                });
            });
        });
    }

    private static RagdollCorpseEntity unique(
            GameTestHelper helper,
            AABB area,
            Mob source,
            EntityType<RagdollCorpseEntity> type,
            RagdollSkeleton base,
            int count,
            int appearance) {
        var matches = helper.getLevel().getEntitiesOfClass(RagdollCorpseEntity.class, area);
        helper.assertTrue(matches.size() == 1, "应仅有一具遗体：" + base.id() + " / " + matches.size());
        var body = matches.getFirst();
        var pose = body.currentPose();
        helper.assertTrue(
                body.getType() == type
                        && RagdollPhysicsWorld.boundEngine(body) == RagdollBackend.FROSTFLEEE
                        && pose != null
                        && pose.source().equals(source.getUUID())
                        && pose.skeleton().id().equals(base.id())
                        && pose.parts().size() == count
                        && pose.appearance() == appearance,
                "遗体类型、来源、骨架或外观不符：" + base.id());
        if (count == 1) {
            var head = pose.skeleton().bone(0);
            helper.assertTrue(
                    head.bone().equals("head")
                            && head.shape() instanceof RagdollSkeleton.Box box
                            && Math.abs(box.width() - source.getBbWidth()) < 1e-5,
                    "单段遗体应保留来源的头部宽度。");
        }
        return body;
    }

    private static void checkSplit(GameTestHelper helper, AABB area, GhaslimeEntity parent) {
        var children = helper.getLevel().getEntitiesOfClass(Mob.class, area, Mob::isAlive);
        helper.assertTrue(parent.isRemoved() && children.size() >= 2 && children.size() <= 4, "分裂数量不符。");
        for (var child : children) {
            if (parent.getSize() == 2) {
                helper.assertTrue(child instanceof GhaslimeHatchling && child.getHealth() == 3, "中型史莱姆应分裂为三点生命值的幼体。");
            } else {
                helper.assertTrue(child instanceof GhaslimeEntity slime && slime.getSize() == 2, "大型史莱姆应分裂为中型史莱姆。");
            }
            child.discard();
        }
    }
}
