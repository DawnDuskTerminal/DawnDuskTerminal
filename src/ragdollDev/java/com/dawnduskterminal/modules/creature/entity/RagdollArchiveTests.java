package com.dawnduskterminal.modules.creature.entity;

import com.dawnduskterminal.DawnDuskTerminal;
import com.dawnduskterminal.modules.creature.content.GoblinKnight;
import com.dawnduskterminal.modules.creature.content.GoblinKnightCorpse;
import com.dawnduskterminal.modules.creature.content.TestGhast592;
import com.dawnduskterminal.modules.creature.content.TestGhast592Corpse;
import com.dawnduskterminal.modules.creature.content.TowerGhast;
import com.dawnduskterminal.modules.creature.content.TowerGhastCorpse;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Frame;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Part;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity.Segment;
import com.dawnduskterminal.modules.equipment.content.PhantomShield;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import twilightforest.init.TFItems;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@GameTestHolder("dawnduskterminalragdoll")
@PrefixGameTestTemplate(false)
public final class RagdollArchiveTests {
    @GameTest(template = "ddt_empty", batch = "ragdoll_archive")
    public static void archiveValidatesSkeletonAndPose(GameTestHelper helper) {
        for (var kind : RagdollBackend.Kind.values()) {
            var base = kind.serverSkeleton();
            helper.assertTrue(base != null, "缺少服务端骨架：" + kind);
            int appearance = switch (kind) {
                case FOREST_RANGER -> 2;
                case GOBLIN_KNIGHT -> 3;
                case VIRTUAL_IMAGE -> Float.floatToIntBits(1.1f);
                case GHAST_FRUITY -> 0x101;
                case GHASLIME -> 4;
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
            // 多段骨架破坏第二段的锚点，单段骨架破坏根段的零偏移。
            int index = skeleton.size() == 1 ? 0 : 7;
            values[index] = Float.floatToIntBits(1 + Float.intBitsToFloat(values[index]));
            bad.putIntArray("parts", values);
            reject(key, bad, base);
            if (kind == RagdollBackend.Kind.GHASLIME) {
                for (int size : new int[] {0, 1, 2, 24, 25, 127, 128}) {
                    helper.assertTrue(base.withinTerrainBudget(size) == (size >= 1 && size <= 24), "地形预算边界错误：" + size);
                    var resized = pose.copy();
                    resized.putInt("appearance", size);
                    if (size == 0 || size == 128) reject(key, resized, base);
                    else {
                        var frameAtSize = RagdollArchive.decode(key, resized, base);
                        helper.assertTrue(
                                frameAtSize != null && frameAtSize.encode().equals(resized), "史莱姆存档尺寸不符：" + size);
                    }
                }
            } else if (kind == RagdollBackend.Kind.GHASBIGAIL) {
                var held = pose.copy();
                held.putInt("appearance", GhastFruityEntity.HeldBlock.ENCASED_FIRE_JET.ordinal());
                reject(key, held, base);
            }
        }
        System.out.println("RAGDOLL_ARCHIVE round trip, source, coordinates, size, appearance and anchors passed");
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_archive")
    public static void archiveMigratesLegacyCarrierTrunkOnce(GameTestHelper helper) {
        var skeleton = RagdollSkeleton.GHAYELLIUPITER;
        var trunk = new Segment("trunk2");
        int index = skeleton.index(trunk);
        var root = skeleton.bone(skeleton.root());
        var tilt = new Quaternionf().rotationXYZ(.4f, .1f, -.3f);
        var parts = new ArrayList<Part>();
        // 躯干及其后续各段绕头部下方的关节整体倾斜，头部与四臂保持不动。
        for (int i = 0; i < skeleton.size(); i++) {
            var bone = skeleton.bone(i);
            var rotation = i < index ? new Quaternionf() : tilt;
            float y = i == index ? -1.625f : bone.y();
            var offset = new Vector3f(bone.x(), y, bone.z()).rotate(rotation).sub(root.x(), root.y(), root.z());
            parts.add(new Part(offset.x, offset.y, offset.z, rotation));
        }
        var legacy = new Frame(skeleton, new Vec3(1, 64, 2), parts, UUID.randomUUID(), 0, true);
        var pose = legacy.encode();
        String key = legacy.source().toString();
        var migrated = RagdollArchive.decode(key, pose, skeleton);
        helper.assertTrue(migrated != null && pose.equals(legacy.encode()), "旧母体姿态应能恢复且原始记录不得改变。");
        var expected = new Vector3f(0, -3.25f, 0).rotate(tilt).sub(root.x(), root.y(), root.z());
        var center = migrated.part(trunk);
        helper.assertTrue(expected.distance(center.x(), center.y(), center.z()) < 1e-5f, "主躯干未沿自身局部坐标轴迁移。");
        var current = RagdollArchive.decode(key, migrated.encode(), skeleton);
        helper.assertTrue(current != null && current.part(trunk).y() == center.y(), "当前母体姿态不得重复迁移。");

        reject(UUID.randomUUID().toString(), pose, skeleton);
        var bad = pose.copy();
        bad.putInt("appearance", 1);
        reject(key, bad, skeleton);
        bad = pose.copy();
        int[] values = bad.getIntArray("parts");
        values[index * 7] = Float.floatToIntBits(parts.get(index).x() + .2f);
        bad.putIntArray("parts", values);
        reject(key, bad, skeleton);
        values[index * 7] = Float.floatToIntBits(Float.NaN);
        bad.putIntArray("parts", values);
        reject(key, bad, skeleton);
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_archive")
    public static void archiveChecksJointAxesAndLimits(GameTestHelper helper) {
        var armor = RagdollSkeleton.LIVING_ARMOR;
        // 膝关节限位以父段相对子段的角度表示，此处旋转的是子段。
        checkRotation(
                armor, Segment.LEFT_SHIN, new Quaternionf().rotationX(-1.7f).mul(-1), true);
        checkRotation(armor, Segment.LEFT_SHIN, new Quaternionf().rotationX(0.08f), true);
        checkRotation(armor, Segment.LEFT_SHIN, new Quaternionf().rotationX(-1.731f), false);
        checkRotation(armor, Segment.LEFT_SHIN, new Quaternionf().rotationX(0.111f), false);
        checkRotation(armor, Segment.LEFT_SHIN, new Quaternionf().rotationY(0.031f), false);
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
        helper.succeed();
    }

    private static void checkRotation(RagdollSkeleton skeleton, Segment child, Quaternionf rotation, boolean allowed) {
        var pose = rotated(skeleton, child, rotation, Vec3.ZERO);
        var decoded = RagdollArchive.decode(pose.source().toString(), pose.encode(), skeleton);
        if ((decoded != null) != allowed) throw new AssertionError(child.name() + ": " + rotation);
    }

    @GameTest(template = "ddt_empty", batch = "tower_ghast_restore", timeoutTicks = 80)
    public static void goblinKnightKeepsAppearanceAndHandsAfterDeath(GameTestHelper helper) {
        var level = helper.getLevel();
        var sources = new ArrayList<UUID>();
        for (int i = 0; i < 4; i++) {
            var source = helper.spawn(GoblinKnight.ENTITY.get(), new Vec3(4.5 + 6 * (i % 2), 3, 4.5 + 6 * (i / 2)));
            var data = source.saveWithoutId(new CompoundTag());
            data.putByte("Appearance", (byte) i);
            source.load(data);
            source.setNoAi(true);
            source.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(TFItems.KNIGHTMETAL_SWORD.get()));
            source.setItemSlot(
                    EquipmentSlot.OFFHAND,
                    new ItemStack(i < 2 ? TFItems.KNIGHTMETAL_SHIELD.get() : PhantomShield.ITEM.get()));
            sources.add(source.getUUID());
            source.hurt(level.damageSources().genericKill(), 1000);
        }
        helper.runAfterDelay(40, () -> {
            var area = AABB.ofSize(helper.absoluteVec(new Vec3(7.5, 4, 7.5)), 16, 16, 16);
            var corpses = level.getEntitiesOfClass(RagdollCorpseEntity.class, area);
            helper.assertTrue(corpses.size() == 4, "四名测试哥布林593死亡后应各自保留一具遗体。");
            for (var corpse : corpses) {
                var pose = corpse.currentPose();
                helper.assertTrue(
                        corpse.getType() == GoblinKnightCorpse.TYPE.get()
                                && pose != null
                                && pose.skeleton() == RagdollSkeleton.GOBLIN_KNIGHT
                                && pose.parts().size() == 10,
                        "遗体应使用哥布林骑士的十段骨架。");
                int id = sources.indexOf(pose.source());
                helper.assertTrue(id >= 0 && pose.appearance() == id, "遗体必须保留对应来源的外观。");
                helper.assertTrue(
                        corpse.mainHandItem().is(TFItems.KNIGHTMETAL_SWORD.get())
                                && corpse.offhandItem()
                                        .is(id < 2 ? TFItems.KNIGHTMETAL_SHIELD.get() : PhantomShield.ITEM.get()),
                        "死亡后应保留与外观对应的双手持物。");
                sources.set(id, null);
                corpse.discard();
            }
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "tower_ghast_restore", timeoutTicks = 80)
    public static void testGhast592CorpseOutlivesDeathTicks(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = new Vec3(7.5, 10, 7.5);
        var source = helper.spawn(TestGhast592.ENTITY.get(), origin);
        source.setNoAi(true);
        source.hurt(level.damageSources().genericKill(), 1000);
        helper.runAfterDelay(40, () -> {
            var area = AABB.ofSize(helper.absoluteVec(origin), 14, 20, 14);
            var matches = level.getEntitiesOfClass(RagdollCorpseEntity.class, area);
            helper.assertTrue(matches.size() == 1, "原实体移除后应保留一具测试恶魂592遗体。");
            var corpse = matches.getFirst();
            var pose = corpse.currentPose();
            helper.assertTrue(
                    corpse.getType() == TestGhast592Corpse.TYPE.get()
                            && pose != null
                            && pose.source().equals(source.getUUID())
                            && pose.skeleton() == RagdollSkeleton.TEST_GHAST_592
                            && pose.skeleton().floating()
                            && pose.parts().size() == 10,
                    "测试恶魂592遗体应使用独立标识与悬浮人形骨架。");
            corpse.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "ddt_empty", batch = "tower_ghast_restore", timeoutTicks = 80)
    public static void towerGhastDeathRestoresUniqueCorpse(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = new Vec3(7.5, 10, 7.5);
        var area = AABB.ofSize(helper.absoluteVec(origin), 14, 18, 14);
        var source = helper.spawn(TowerGhast.TOWER_GHAST.get(), origin);
        source.setNoAi(true);
        source.yBodyRot = source.yBodyRotO = 37;
        var damage = level.damageSources().genericKill();
        source.hurt(damage, 1000);
        source.die(damage);
        helper.assertTrue(source.mainAnimation(true).equals("death"), "交接前应保留死亡动画。");
        helper.runAfterDelay(1, () -> {
            var matches = level.getEntitiesOfClass(RagdollCorpseEntity.class, area);
            helper.assertTrue(matches.size() == 1, "重复死亡应仅生成一具测试恶魂遗体。");
            var corpse = matches.getFirst();
            var pose = corpse.currentPose();
            helper.assertTrue(
                    corpse.getType() == TowerGhastCorpse.TYPE.get()
                            && RagdollPhysicsWorld.boundEngine(corpse) == RagdollBackend.FROSTFLEEE
                            && pose != null
                            && pose.source().equals(source.getUUID())
                            && pose.skeleton() == RagdollSkeleton.TOWER_GHAST
                            && pose.parts().size() == 10
                            && pose.part(Segment.HEAD).y()
                                    > pose.part(Segment.TORSO).y(),
                    "测试恶魂未发布同源的十段人形姿态。");
            var archive = new RagdollArchive(new CompoundTag());
            archive.select(corpse);
            var snapshot = archive.save(new CompoundTag(), level.registryAccess());
            helper.assertTrue(
                    snapshot.getCompound(source.getUUID().toString())
                            .getString("skeleton")
                            .equals(TowerGhast.ID),
                    "不得将测试恶魂保存为游侠。");
            helper.runAfterDelay(RagdollCorpseEntity.SNAPSHOT_INTERVAL, () -> {
                helper.assertTrue(corpse.currentPose().root().y < pose.root().y, "遗体未同步下落姿态。");
                corpse.discard();
                helper.runAfterDelay(2, () -> {
                    var legacy = snapshot.copy();
                    var record = legacy.getCompound(source.getUUID().toString());
                    record.putInt("version", 1);
                    double top = level.getMaxBuildHeight() + 64;
                    var boundary = copyAtHeight(legacy, record, top);
                    var outside = copyAtHeight(legacy, record, Math.nextUp(top));
                    double bottom = level.getMinBuildHeight() - 8;
                    var lowerBoundary = copyAtHeight(legacy, record, bottom);
                    var below = copyAtHeight(legacy, record, Math.nextDown(bottom));
                    var loaded = new RagdollArchive(legacy);
                    loaded.restore(level);
                    loaded.restore(level);
                    var restored = level.getEntity(corpse.getUUID());
                    helper.assertTrue(
                            restored instanceof RagdollCorpseEntity body
                                    && body.getType() == TowerGhastCorpse.TYPE.get()
                                    && RagdollPhysicsWorld.boundEngine(body) == RagdollBackend.FROSTFLEEE
                                    && body.currentPose().skeleton() == RagdollSkeleton.TOWER_GHAST
                                    && body.currentPose().source().equals(source.getUUID())
                                    && body.currentPose().root().distanceTo(pose.root()) < 0.001
                                    && level.getEntitiesOfClass(RagdollCorpseEntity.class, area)
                                                    .size()
                                            == 1,
                            "测试恶魂恢复后的身份、姿态或数量不符。");
                    var high = level.getEntity(boundary);
                    helper.assertTrue(
                            high instanceof RagdollCorpseEntity body
                                    && body.currentPose().root().y == top,
                            "发布高度上限处的旧记录未能恢复。");
                    helper.assertTrue(level.getEntity(outside) == null, "超出发布高度上限的遗体不应恢复。");
                    var low = level.getEntity(lowerBoundary);
                    helper.assertTrue(
                            low instanceof RagdollCorpseEntity body
                                    && body.currentPose().root().y == bottom,
                            "发布高度下限处的旧记录未能恢复。");
                    helper.assertTrue(level.getEntity(below) == null, "低于发布高度下限的遗体不应恢复。");
                    low.discard();
                    high.discard();
                    restored.discard();
                    DawnDuskTerminal.LOGGER.info("RAGDOLL_TOWER death=1 parts=10 falling=true restored=1 boundary=2");
                    helper.succeed();
                });
            });
        });
    }

    private static UUID copyAtHeight(CompoundTag records, CompoundTag original, double y) {
        var source = UUID.randomUUID();
        var corpse = UUID.randomUUID();
        var copy = original.copy();
        copy.putUUID("corpse", corpse);
        var pose = copy.getCompound("pose");
        pose.putUUID("source", source);
        pose.putDouble("y", y);
        records.put(source.toString(), copy);
        return corpse;
    }

    @GameTest(template = "ddt_empty", batch = "frostfleee_archive_restore", timeoutTicks = 100)
    public static void frostfleeeDeathAndEngineBoundRestore(GameTestHelper helper) {
        var level = helper.getLevel();
        var server = level.getServer();
        var settings = RagdollSettings.get(server);
        var mode = RagdollSettings.Mode.SERVER;
        var origin = new Vec3(7.5, 10, 7.5);
        var area = AABB.ofSize(helper.absoluteVec(origin), 12, 16, 12);
        settings.setMode(server, mode);
        var source = helper.spawn(EntityType.ZOMBIE, origin);
        source.setBaby(false);
        source.setNoAi(true);
        source.hurt(level.damageSources().genericKill(), 1000);
        helper.runAfterDelay(1, () -> {
            var bodies = level.getEntitiesOfClass(RagdollCorpseEntity.class, area);
            helper.assertTrue(bodies.size() == 1, "成年僵尸应仅生成一具遗体。");
            var corpse = bodies.getFirst();
            var pose = corpse.currentPose();
            helper.assertTrue(
                    RagdollPhysicsWorld.boundEngine(corpse) == RagdollBackend.FROSTFLEEE
                            && pose.source().equals(source.getUUID())
                            && pose.parts().size() == 10,
                    "死亡交接未绑定 Frostfleee。");
            settings.setMode(server, RagdollSettings.Mode.OFF);
            var archive = new RagdollArchive(new CompoundTag());
            archive.select(corpse);
            var snapshot = archive.save(new CompoundTag(), level.registryAccess());
            String key = source.getUUID().toString();
            var record = snapshot.getCompound(key);
            helper.assertTrue(
                    record.getString("engine").equals("frostfleee") && record.getInt("version") == 2,
                    "关闭后保存仍应写入当前后端标识。");
            helper.runAfterDelay(RagdollCorpseEntity.SNAPSHOT_INTERVAL, () -> {
                helper.assertTrue(corpse.currentPose().root().y < pose.root().y, "未同步下落姿态。");
                corpse.discard();
                helper.runAfterDelay(2, () -> {
                    var loaded = new RagdollArchive(snapshot.copy());
                    loaded.restore(level);
                    helper.assertTrue(
                            !RagdollPhysicsWorld.hasWorld(level)
                                    && level.getEntity(corpse.getUUID()) == null
                                    && loaded.save(new CompoundTag(), level.registryAccess())
                                            .equals(snapshot),
                            "关闭时不得建体或改写存档。");
                    settings.setMode(server, mode);
                    loaded.restore(level);
                    loaded.restore(level);
                    var restored = (RagdollCorpseEntity) level.getEntity(corpse.getUUID());
                    helper.assertTrue(
                            restored != null
                                    && RagdollPhysicsWorld.boundEngine(restored) == RagdollBackend.FROSTFLEEE
                                    && restored.currentPose().root().distanceTo(pose.root()) < .001
                                    && restored.currentPose().source().equals(source.getUUID())
                                    && level.getEntitiesOfClass(RagdollCorpseEntity.class, area)
                                                    .size()
                                            == 1,
                            "恢复后的身份、姿态或数量不符。");
                    // 单独调用卸载监听器，不向仍在运行的测试世界广播卸载事件。
                    RagdollPhysicsWorld.unload(new LevelEvent.Unload(level));
                    helper.runAfterDelay(2, () -> {
                        helper.assertTrue(
                                restored.isRemoved()
                                        && !RagdollPhysicsWorld.hasWorld(level)
                                        && RagdollPhysicsWorld.boundEngine(restored) == null,
                                "卸载处理未释放场景及遗体。");
                        DawnDuskTerminal.LOGGER.info(
                                "FROSTFLEEE_SERVER saved=1 mismatch=preserved restored=1 released=true");
                        helper.succeed();
                    });
                });
            });
        });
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
                        restored instanceof RagdollCorpseEntity body
                                && RagdollPhysicsWorld.boundEngine(body) == RagdollBackend.FROSTFLEEE,
                        "接地休眠姿态未能恢复。");
                helper.assertTrue(level.getEntity(badId) == null, "膝部绕 Y 轴旋转九十度的遗体不应恢复。");
                loaded.update(level, new Frame(armor, origin, saved.parts(), invalid.source(), 0, true));
                loaded.update(level, new Frame(armor, origin, saved.parts(), saved.source(), 0, true));
                loaded.update(level, new Frame(armor, saved.root(), invalid.parts(), saved.source(), 0, false));
                loaded.update(level, saved);
                var next = loaded.save(new CompoundTag(), level.registryAccess());
                helper.assertTrue(next.size() == 2 && bad.equals(next.getCompound(badKey)), "被拒绝的原始记录已改变。");
                helper.assertTrue(
                        next.getCompound(goodKey).getCompound("pose").getDouble("y") == saved.root().y, "合法记录未能继续更新。");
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
            if (bone.segment().equals(child)) {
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
