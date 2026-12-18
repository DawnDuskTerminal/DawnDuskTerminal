package com.dawnduskterminal.modules.creature.network;

import com.dawnduskterminal.modules.creature.content.ForestRanger;
import com.dawnduskterminal.modules.creature.entity.RagdollBackend;
import com.dawnduskterminal.modules.creature.entity.RagdollCorpseEntity;
import com.dawnduskterminal.modules.creature.entity.RagdollPhysicsWorld;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Decision;
import com.dawnduskterminal.modules.creature.entity.RagdollSettings.Mode;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder("dawnduskterminaljoltrigs")
@PrefixGameTestTemplate(false)
public final class DeathMotionPayloadTests {
    @GameTest(template = "ddt_empty", batch = "jolt_death_motion")
    public static void clientVelocityMatchesServerMotion(GameTestHelper helper) {
        checkMotion(helper, 4, true, 0.25, 0);
        checkMotion(helper, 8, false, 0.25, 0);
        checkMotion(helper, 12, false, 0, 0.25);
        helper.runAfterDelay(2 + RagdollCorpseEntity.SNAPSHOT_INTERVAL, helper::succeed);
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

        var client = new Decision(Mode.CLIENT, RagdollBackend.RAPIER);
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
            helper.assertTrue(RagdollPhysicsWorld.ownsJoltRig(body), "遗体未由 Jolt 接管。");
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
