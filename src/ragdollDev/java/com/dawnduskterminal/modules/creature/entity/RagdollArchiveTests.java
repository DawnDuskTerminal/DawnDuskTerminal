package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@GameTestHolder("dawnduskterminaljoltrigs")
@PrefixGameTestTemplate(false)
public final class RagdollArchiveTests {
    @GameTest(template = "ddt_empty", batch = "ragdoll_archive")
    public static void archiveValidatesSkeletonAndPose(GameTestHelper helper) {
        for (var kind : RagdollBackend.Kind.values()) {
            var base = kind.serverSkeleton();
            helper.assertTrue(base != null, "缺少服务端骨架：" + kind);
            int appearance = switch (kind) {
                case FOREST_RANGER -> 2;
                case VIRTUAL_IMAGE, STRING_SMALL, STRING_LARGE -> Float.floatToIntBits(1.1f);
                case GHAST_FRUITY -> 0x101;
                case ZOMBIE, LOYAL_ZOMBIE -> HumanoidAppearance.encode(kind, true);
                default -> 0;
            };
            var skeleton = base.forAppearance(appearance);
            var root = skeleton.bone(skeleton.root());
            var parts = new ArrayList<Part>();
            for (int i = 0; i < skeleton.size(); i++) {
                var bone = skeleton.bone(i);
                parts.add(new Part(bone.x() - root.x(), bone.y() - root.y(), bone.z() - root.z(), new Quaternionf()));
            }
            var frame =
                    new Frame(skeleton, new Vec3(23124567.25, 64, -0.25), parts, UUID.randomUUID(), appearance, true);
            var pose = frame.encode();
            String key = frame.source().toString();
            var restored = RagdollArchive.decode(key, pose, base);
            helper.assertTrue(restored != null && restored.encode().equals(pose), "存档姿态未能完整恢复：" + kind);
            reject(UUID.randomUUID().toString(), pose, base);
            var missing = pose.copy();
            missing.remove("x");
            reject(key, missing, base);
            var bad = pose.copy();
            bad.putDouble("y", Double.NaN);
            reject(key, bad, base);
            bad = pose.copy();
            bad.putBoolean("large", !pose.getBoolean("large"));
            reject(key, bad, base);
            bad = pose.copy();
            bad.putInt("appearance", -1);
            reject(key, bad, base);
            bad = pose.copy();
            int[] values = bad.getIntArray("parts");
            values[7] = Float.floatToIntBits(1 + Float.intBitsToFloat(values[7]));
            bad.putIntArray("parts", values);
            reject(key, bad, base);
        }
        System.out.println(
                "RAGDOLL_ARCHIVE eight skeletons: round trip, source, coordinates, size, appearance and anchors passed");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_archive")
    public static void archiveChecksJointAxesAndLimits(GameTestHelper helper) {
        var armor = RagdollSkeleton.LIVING_ARMOR;
        // 膝关节限位以父段相对子段的角度表示，此处旋转的是子段。
        checkRotation(
                armor, Segment.LEFT_SHIN, new Quaternionf().rotationX(-1.7f).mul(-1), true);
        checkRotation(armor, Segment.LEFT_SHIN, new Quaternionf().rotationX(0.08f), true);
        checkRotation(armor, Segment.LEFT_SHIN, new Quaternionf().rotationX(-1.7121f), false);
        checkRotation(armor, Segment.LEFT_SHIN, new Quaternionf().rotationX(0.0921f), false);
        checkRotation(armor, Segment.LEFT_SHIN, new Quaternionf().rotationY(0.0121f), false);
        checkRotation(armor, Segment.LEFT_SHIN, new Quaternionf().rotationY((float) Math.PI / 2), false);
        checkRotation(armor, Segment.LEFT_SHIN, new Quaternionf(0, 0, 1, 0), false);
        checkRotation(armor, Segment.HEAD, new Quaternionf().rotationX(0.85f).rotateY(-0.45f), true);
        checkRotation(armor, Segment.HEAD, new Quaternionf().rotationX(-0.8571f), false);
        checkRotation(armor, Segment.HEAD, new Quaternionf().rotationY(0.4571f), false);
        checkRotation(armor, Segment.HEAD, new Quaternionf().rotationZ(0.0181f), false);
        var elite = RagdollSkeleton.GHAST_ELITE;
        checkRotation(elite, Segment.LEFT_TENTACLE_3, new Quaternionf().rotationZ(-1.5f), true);
        checkRotation(elite, Segment.LEFT_TENTACLE_3, new Quaternionf().rotationX(0.1f), false);
        var fruity = RagdollSkeleton.GHAST_FRUITY;
        checkRotation(
                fruity, Segment.RIBBON_4, new Quaternionf().rotationX(-1.4f).rotateZ(1.4f), true);
        checkRotation(fruity, Segment.RIBBON_4, new Quaternionf().rotationY(0.1f), false);
        // 绕首段两端锚点的连线旋转，不改变弦环的闭合关系。
        var ring = RagdollSkeleton.STRING_SMALL;
        var segment = ring.bone(0).segment();
        var axis = new Vector3f(1, 0, 0).rotateZ((float) -Math.PI / 8);
        // 首段与相邻关节扭转轴的夹角为 π/8，据此反求产生指定扭转角的段旋转角。
        float limit = (float) (2 * Math.atan(Math.tan(0.4 / 2) / Math.cos(Math.PI / 8)));
        checkRotation(ring, segment, new Quaternionf().rotationAxis(limit, axis), true);
        checkRotation(ring, segment, new Quaternionf().rotationAxis(limit + 0.00002f, axis), false);
        helper.succeed();
    }

    private static void checkRotation(RagdollSkeleton skeleton, Segment child, Quaternionf rotation, boolean allowed) {
        var pose = rotated(skeleton, child, rotation, Vec3.ZERO);
        var decoded = RagdollArchive.decode(pose.source().toString(), pose.encode(), skeleton);
        if ((decoded != null) != allowed) throw new AssertionError(child.name() + ": " + rotation);
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_archive_restore", timeoutTicks = 240)
    public static void archiveRestoresSettledArmorAndPreservesRejectedPose(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int x = 1; x <= 14; x++) {
            for (int z = 1; z <= 14; z++) helper.setBlock(x, 1, z, Blocks.STONE);
        }
        var armor = RagdollSkeleton.LIVING_ARMOR;
        var origin = helper.absoluteVec(new Vec3(7.5, 5, 7.5));
        var decision = RagdollSettings.get(level.getServer()).direct(level.getServer(), armor);
        var result = RagdollPhysicsWorld.spawnDirect(level, decision, armor, origin, 37, List.of());
        helper.assertTrue(result == RagdollPhysicsWorld.SpawnOutcome.SPAWNED, "活体盔甲投放失败：" + result);
        var bodies = level.getEntitiesOfClass(RagdollCorpseEntity.class, AABB.ofSize(origin, 6, 6, 6));
        helper.assertTrue(bodies.size() == 1, "应仅有一具活体盔甲遗体。");
        var corpse = bodies.getFirst();
        helper.runAfterDelay(200, () -> {
            int ground = helper.absolutePos(new BlockPos(7, 2, 7)).getY();
            helper.assertTrue(
                    RagdollPhysicsWorld.isSleeping(corpse)
                            && corpse.currentPose().still(),
                    "活体盔甲未休眠。");
            helper.assertTrue(Math.abs(RagdollPhysicsWorld.physicsBounds(corpse).minY - ground) < 0.02, "遗体未接地。");
            var archive = new RagdollArchive(new CompoundTag());
            archive.select(corpse);
            var snapshot = archive.save(new CompoundTag(), level.registryAccess());
            var saved = corpse.currentPose();
            var goodKey = saved.source().toString();
            var badId = UUID.randomUUID();
            var bad = snapshot.getCompound(goodKey).copy();
            bad.putUUID("corpse", badId);
            var invalid = rotated(armor, Segment.LEFT_SHIN, new Quaternionf().rotationY((float) Math.PI / 2), origin);
            bad.put("pose", invalid.encode());
            var badKey = invalid.source().toString();
            snapshot.put(badKey, bad);
            corpse.discard();
            helper.runAfterDelay(2, () -> {
                var loaded = new RagdollArchive(snapshot.copy());
                loaded.restore(level);
                var restored = level.getEntity(corpse.getUUID());
                helper.assertTrue(
                        restored instanceof RagdollCorpseEntity body && RagdollPhysicsWorld.ownsJoltRig(body),
                        "接地休眠姿态未能恢复。");
                helper.assertTrue(level.getEntity(badId) == null, "膝部绕 Y 轴旋转九十度的遗体不应恢复。");
                loaded.update(new Frame(armor, origin, saved.parts(), invalid.source(), 0, true));
                loaded.update(new Frame(armor, origin, saved.parts(), saved.source(), 0, true));
                loaded.update(new Frame(armor, saved.root(), invalid.parts(), saved.source(), 0, false));
                var next = loaded.save(new CompoundTag(), level.registryAccess());
                helper.assertTrue(next.size() == 2 && bad.equals(next.getCompound(badKey)), "被拒绝的原始记录已改变。");
                helper.assertTrue(
                        next.getCompound(goodKey).getCompound("pose").getDouble("y") == origin.y, "合法记录未能继续更新。");
                restored.discard();
                helper.succeed();
            });
        });
    }

    private static Frame rotated(RagdollSkeleton skeleton, Segment child, Quaternionf rotation, Vec3 origin) {
        var root = skeleton.bone(skeleton.root());
        var joint = skeleton.joints().stream()
                .filter(j -> j.child().equals(child))
                .findFirst()
                .orElseThrow();
        var parts = new ArrayList<Part>();
        for (int i = 0; i < skeleton.size(); i++) {
            var bone = skeleton.bone(i);
            var q = bone.segment().equals(child) ? rotation : new Quaternionf();
            var offset = new Vector3f(bone.x() - root.x(), bone.y() - root.y(), bone.z() - root.z());
            // 弦环夹具绕首段自身的中心线旋转，根段偏移必须严格为零。
            if (!skeleton.ring() && bone.segment().equals(child)) {
                var arm = new Vector3f(bone.x() - joint.x(), bone.y() - joint.y(), bone.z() - joint.z());
                offset.add(new Vector3f(arm).rotate(q).sub(arm));
            }
            parts.add(new Part(offset.x, offset.y, offset.z, q));
        }
        return new Frame(skeleton, origin, parts, UUID.randomUUID(), 0, true);
    }

    private static void reject(String key, CompoundTag pose, RagdollSkeleton base) {
        if (RagdollArchive.decode(key, pose, base) != null) throw new IllegalStateException(base.id() + ": " + pose);
    }
}
