package com.dawnduskterminal.modules.creature.network;

import com.dawnduskterminal.modules.creature.content.ForestRanger;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Decision;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Mode;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import twilightforest.init.TFEntities;

import java.util.UUID;

@GameTestHolder("dawnduskterminalragdoll")
@PrefixGameTestTemplate(false)
public final class DeathMotionPayloadTests {
    @GameTest(template = "ddt_empty", batch = "ragdoll_death_motion")
    public static void respawnKeepsOnlySameLevelSession(GameTestHelper helper) {
        var level = helper.getLevel();
        var profile = new GameProfile(UUID.randomUUID(), "respawn-test");
        var player = new FakePlayer(level, profile);
        var engine = RagdollBackend.FROSTFLEEE;
        try {
            RagdollClients.respawn(new PlayerEvent.PlayerRespawnEvent(player, false));
            var original = RagdollClients.session(player);
            helper.assertTrue(original != null, "重生时未补建缺失的会话。");
            var report = new RagdollClients.Report(original.id, RagdollClients.Result.AVAILABLE);
            original.accept(report);
            var ticket = original.reserve(engine, level.getServer().getTickCount(), false);
            var same = new FakePlayer(level, profile);
            same.connection = player.connection;
            RagdollClients.respawn(new PlayerEvent.PlayerRespawnEvent(same, false));
            helper.assertTrue(RagdollClients.session(same) == original, "同维重生不应更换会话。");
            try {
                original.requireCompatible(engine, Mode.SERVER);
                helper.fail("同维重生丢失了未结算票据。");
            } catch (IllegalStateException expected) {
                original.finish(new RagdollClients.Finished(original.id, ticket, false));
                original.requireCompatible(engine, Mode.SERVER);
            }
            var pending = original.reserve(engine, level.getServer().getTickCount(), false);
            var other = new FakePlayer(level.getServer().getLevel(Level.NETHER), profile);
            other.connection = player.connection;
            RagdollClients.respawn(new PlayerEvent.PlayerRespawnEvent(other, false));
            var current = RagdollClients.session(other);
            helper.assertTrue(current != null && current != original, "跨维重生未重新发起握手。");
            current.accept(report);
            try {
                current.require(engine);
                helper.fail("跨维重生后不得接受旧会话的能力报告。");
            } catch (IllegalStateException expected) {
                current.accept(new RagdollClients.Report(current.id, RagdollClients.Result.AVAILABLE));
                current.require(engine);
            }
            current.requireCompatible(engine, Mode.SERVER);
            current.finish(new RagdollClients.Finished(original.id, pending, true));
            current.require(engine);
            current.requireCompatible(engine, Mode.SERVER);
        } finally {
            RagdollClients.logout(new PlayerEvent.PlayerLoggedOutEvent(player));
        }
        helper.succeed();
    }

    @GameTest(template = "ddt_empty", batch = "ragdoll_death_motion")
    public static void clientVelocityMatchesServerMotion(GameTestHelper helper) {
        for (var head : new Item[] {Items.IRON_HELMET, Items.CARVED_PUMPKIN}) {
            checkGear(helper, EntityType.ZOMBIE.create(helper.getLevel()), false, head);
            checkGear(helper, TFEntities.LOYAL_ZOMBIE.get().create(helper.getLevel()), true, head);
        }
        checkMotion(helper, 4, true, 0.25, 0);
        checkMotion(helper, 8, false, 0.25, 0);
        checkMotion(helper, 12, false, 0, 0.25);
        helper.runAfterDelay(2 + RagdollCorpseEntity.SNAPSHOT_INTERVAL, helper::succeed);
    }

    private static void checkGear(GameTestHelper helper, Mob zombie, boolean left, Item head) {
        zombie.setLeftHanded(left);
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(head));
        zombie.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        zombie.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.CHAINMAIL_LEGGINGS));
        zombie.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
        zombie.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        zombie.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        var gear = ZombieGear.capture(zombie);
        helper.assertTrue(gear.slots().size() == 6, "装备快照缺少槽位。");
        for (var slot : gear.slots().keySet()) zombie.getItemBySlot(slot).shrink(1);
        var level = helper.getLevel();
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
        try {
            for (var backend : RagdollBackend.values()) {
                var packet = new DeathMotionPayload(
                        zombie.getId(),
                        zombie.getUUID(),
                        Vec3.ZERO,
                        Vec3.ZERO,
                        level.dimension().location(),
                        Mode.CLIENT,
                        backend,
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        gear);
                DeathMotionPayload.CODEC.encode(buffer, packet);
                var received = DeathMotionPayload.CODEC.decode(buffer);
                helper.assertTrue(
                        received.gear().leftHanded() == left && received.backend() == backend && !buffer.isReadable(),
                        "僵尸死亡交接错误。");
                gear.slots()
                        .forEach((slot, item) -> helper.assertTrue(
                                !item.isEmpty()
                                        && ItemStack.matches(
                                                item, received.gear().slots().get(slot)),
                                "装备快照不符：" + slot));
            }
        } finally {
            buffer.release();
        }
    }

    private static void checkMotion(GameTestHelper helper, int z, boolean noAi, double speed, double knockback) {
        var source = helper.spawn(ForestRanger.FOREST_RANGER.get(), new Vec3(6, 8, z));
        source.setNoAi(noAi);
        source.setNoGravity(true);
        if (noAi) source.push(speed, 0, 0);
        else source.setDeltaMovement(speed, 0, 0);
        source.hurt(helper.getLevel().damageSources().genericKill(), 1000);
        helper.assertTrue(source.isDeadOrDying(), "致命伤未生效。");
        if (knockback > 0) source.knockback(knockback, -1, 0);
        helper.assertTrue(source.getDeltaMovement().equals(new Vec3(0.25, 0, 0)), "来源速度与夹具不符。");

        var client = new Decision(Mode.CLIENT, RagdollBackend.FROSTFLEEE);
        var payload = DeathMotionPayload.from(source, client, UUID.randomUUID(), UUID.randomUUID());
        var expected = noAi ? Vec3.ZERO : source.getDeltaMovement();
        helper.assertTrue(payload.velocity().equals(expected), "客户端死亡速度异常：" + payload.velocity());
        helper.runAfterDelay(1, () -> {
            var area = AABB.ofSize(payload.position(), 6, 6, 6);
            var matches = helper.getLevel()
                    .getEntitiesOfClass(
                            RagdollCorpseEntity.class,
                            area,
                            body -> body.currentPose() != null
                                    && payload.uuid().equals(body.currentPose().source()));
            helper.assertTrue(matches.size() == 1, "每个来源应生成唯一的遗体。");
            var body = matches.getFirst();
            helper.assertTrue(
                    RagdollPhysicsWorld.boundEngine(body) == RagdollBackend.FROSTFLEEE, "遗体未由 Frostfleee 接管。");
            double start = body.currentPose().root().x;
            int interval = RagdollCorpseEntity.SNAPSHOT_INTERVAL;
            helper.runAfterDelay(interval, () -> {
                double dx = (body.currentPose().root().x - start) / interval;
                helper.assertTrue(
                        Math.abs(dx - payload.velocity().x) < 0.05, "两端死亡速度不符：" + dx + " 与 " + payload.velocity());
                body.discard();
            });
        });
    }
}
